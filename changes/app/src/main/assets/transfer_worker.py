"""Private yt-dlp process. A local postprocessing retry never calls an extractor."""
import ctypes
import errno
import json
import os
import re
from pathlib import Path
import shutil
import signal
import sys
import tempfile


def retain_file(source, target):
    """Link private media, or atomically copy it on filesystems that disallow hard links."""
    try:
        if hasattr(os, "link"):
            os.link(source, target)
        else:
            # Some Android Python builds omit os.link even though bionic exports link(2).
            link = ctypes.CDLL(None, use_errno=True).link
            link.argtypes = [ctypes.c_char_p, ctypes.c_char_p]
            link.restype = ctypes.c_int
            if link(os.fsencode(source), os.fsencode(target)) != 0:
                code = ctypes.get_errno()
                raise OSError(code, os.strerror(code))
        return
    except OSError as error:
        if error.errno not in (errno.EACCES, errno.EPERM, errno.EXDEV, errno.ENOSYS, errno.EOPNOTSUPP):
            raise
    with tempfile.NamedTemporaryFile(dir=target.parent, prefix=".retain-", delete=False) as tmp:
        scratch = Path(tmp.name)
        try:
            with source.open("rb") as data:
                shutil.copyfileobj(data, tmp, length=256 * 1024)
            tmp.flush()
            os.fsync(tmp.fileno())
            os.replace(scratch, target)
        finally:
            scratch.unlink(missing_ok=True)


def write_state(path, state):
    temp = path.with_suffix(".new")
    with temp.open("w", encoding="utf-8") as handle:
        json.dump(state, handle)
        handle.flush()
        os.fsync(handle.fileno())
    os.replace(temp, path)
    fd = os.open(path.parent, os.O_RDONLY)
    try:
        os.fsync(fd)
    finally:
        os.close(fd)


def clean(info):
    # Retain metadata needed by the local processors; discard credentials and remote transport details.
    if isinstance(info, dict):
        return {k: clean(v) for k, v in info.items()
                if k not in {"http_headers", "cookies", "fragments", "formats", "__postprocessors", "manifest_url", "url"}
                and isinstance(v, (str, list, tuple, dict, int, float, bool, type(None)))}
    if isinstance(info, (list, tuple)):
        return [clean(v) for v in info]
    return info


def clip_chapters(info):
    """Move chapter and SponsorBlock intervals into the selected clip's time base."""
    start, end = info.get("section_start"), info.get("section_end")
    if start is None or end is None or start >= end:
        return
    for key in ("chapters", "sponsorblock_chapters"):
        result = []
        for chapter in info.get(key) or ():
            begin = max(start, chapter["start_time"])
            finish = min(end, chapter.get("end_time") or end)
            if begin >= finish:
                continue
            item = dict(chapter, start_time=begin - start, end_time=finish - start)
            if "_categories" in item:
                item["_categories"] = [
                    (kind, max(left, start) - start, min(right, end) - start, title)
                    for kind, left, right, title in item["_categories"]
                    if left < end and right > start
                ]
            result.append(item)
        info[key] = result
    info["duration"] = end - start


_STAMP = r"(?:\d+:)?\d{2}:\d{2}[.,]\d{3}"
_CUE = re.compile(rf"^({_STAMP})[ \t]+-->[ \t]+({_STAMP})([^\n]*)$", re.MULTILINE)


def clip_subtitles(text, start, end):
    def millis(stamp):
        whole, frac = re.split(r"[.,]", stamp)
        value = 0
        for field in whole.split(":"):
            value = value * 60 + int(field)
        return value * 1000 + int(frac)

    def stamp(value, sep):
        seconds, ms = divmod(value, 1000)
        minutes, seconds = divmod(seconds, 60)
        hours, minutes = divmod(minutes, 60)
        return f"{hours:02}:{minutes:02}:{seconds:02}{sep}{ms:03}"

    output = []
    for block in re.split(r"\n[ \t]*\n", text.replace("\r\n", "\n")):
        cue = _CUE.search(block)
        if cue:
            left, right = max(millis(cue[1]), start), min(millis(cue[2]), end)
            if left >= right:
                continue
            sep = "," if "," in cue[1] else "."
            line = stamp(left - start, sep) + " --> " + stamp(right - start, sep) + cue[3]
            block = block[:cue.start()] + line + block[cue.end():]
        output.append(block)
    return "\n\n".join(output)


def align_clip_captions(info, root, snapshot):
    start, end = info.get("section_start"), info.get("section_end")
    if start is None or end is None:
        return
    for subtitle in (info.get("requested_subtitles") or {}).values():
        if not subtitle.get("filepath"):
            continue
        path = Path(subtitle["filepath"]).resolve()
        backup = snapshot / "original-captions" / path.relative_to(root)
        if path.suffix.lower() not in (".vtt", ".srt"):
            raise ValueError("Selected clip requires a WebVTT or SRT subtitle track")
        backup.parent.mkdir(parents=True, exist_ok=True)
        if not backup.exists():
            retain_file(path, backup)
        text = backup.read_text(encoding="utf-8-sig")
        adjusted = clip_subtitles(text, round(start * 1000), round(end * 1000))
        with tempfile.NamedTemporaryFile(mode="w", dir=path.parent, encoding="utf-8", delete=False) as tmp:
            tmp.write(adjusted)
        os.replace(tmp.name, path)


def postprocess_worker(engine, directory, args):
    sys.path.insert(0, engine)
    import yt_dlp
    from yt_dlp import YoutubeDL
    from yt_dlp.postprocessor import get_postprocessor

    if not directory:
        return yt_dlp.main(args)
    root = Path(directory).resolve()
    snapshot = root.parent / "postprocess"
    snapshot.mkdir(mode=0o700, exist_ok=True)
    journal = snapshot / "state.json"
    original = YoutubeDL.post_process

    def preserve(state):
        for name in state["files"]:
            src = root / name
            retained = snapshot / "inputs" / name
            retained.parent.mkdir(parents=True, exist_ok=True)
            if not retained.exists():
                retain_file(src, retained)

    def local_post(ydl, filename, info, files_to_move=None):
        if "--download-sections" in args:
            clip_chapters(info)
            align_clip_captions(info, root, snapshot)
        files = [str(p.relative_to(root)) for p in root.rglob("*") if p.is_file() and not p.is_symlink()]
        state = {"filename": filename, "info": clean(info), "move": files_to_move or {},
                 "processors": [type(pp).__name__[:-2] for pp in info.get("__postprocessors", [])],
                 "files": files, "done": False}
        write_state(journal, state)
        print("SC_STAGE|MERGING", flush=True)
        preserve(state)
        result = original(ydl, filename, info, files_to_move)
        write_state(journal, {"done": True})
        return result

    if journal.exists():
        state = json.loads(journal.read_text())
        if state["done"]:
            return
        def offline(event, unused):
            if event in ("socket.connect", "socket.getaddrinfo", "socket.sendto"):
                raise OSError("Local merge cannot access the network")
        sys.addaudithook(offline)
        print("SC_STAGE|MERGING", flush=True)
        preserve(state)
        for name in state["files"]:
            target = root / name
            retained = snapshot / "inputs" / name
            target.parent.mkdir(parents=True, exist_ok=True)
            if target.exists() and target.samefile(retained):
                continue
            tmp = target.with_name(target.name + ".recover")
            tmp.unlink(missing_ok=True)
            retain_file(retained, tmp)
            os.replace(tmp, target)
        _, _, _, options = yt_dlp.parse_options(args)
        options.setdefault("postprocessor_args", {})  # restrict FFmpeg to local input protocols
        pp_args = options.get("postprocessor_args") or {}
        pp_args["ffmpeg_i"] = ["-protocol_whitelist", "file,pipe,crypto,data"]
        options["postprocessor_args"] = pp_args
        with YoutubeDL(options) as ydl:
            info = state["info"]
            # yt-dlp formats a diagnostic URL column even in quiet mode.
            for stream in info.get("requested_formats") or []:
                stream["url"] = "file:///dev/null"
            info["__postprocessors"] = [get_postprocessor(name)(ydl) for name in state["processors"]]
            original(ydl, state["filename"], info, state["move"])
        write_state(journal, {"done": True})
        return
    YoutubeDL.post_process = local_post
    return yt_dlp.main(args)


def main():
    parent, handle, engine, directory, *args = sys.argv[1:]
    os.setsid()
    libc = ctypes.CDLL(None)
    libc.prctl(1, signal.SIGKILL, 0, 0, 0)
    if os.getppid() != int(parent):
        return 1
    # Python and its FFmpeg/aria2 children keep using the selected network, even on a default-route handover.
    if int(handle):
        lib = ctypes.CDLL("libandroid.so")
        if lib.android_setprocnetwork(ctypes.c_uint64(int(handle))) != 0:
            raise OSError("The permitted connection is unavailable")
    print(os.getpid(), flush=True)
    return postprocess_worker(engine, directory, args)


if __name__ == "__main__":
    sys.exit(main())

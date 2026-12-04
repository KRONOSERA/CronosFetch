"""Export a stopped, debuggable Scarecrow preview with the owner's authorized ADB connection."""
import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import sqlite3
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

PACKAGES = {"0.4": "app.kronosera.scarecrow.debug", "0.2": "app.kronosera.scarecrow.preview", "0.3": "app.kronosera.scarecrow.preview03"}


def history(database):
    if not database.exists():
        return []
    with sqlite3.connect(database) as connection:
        connection.row_factory = sqlite3.Row
        rows = connection.execute("SELECT videoTitle, videoAuthor, videoUrl, thumbnailUrl, videoPath, extractor FROM DownloadedVideoInfo ORDER BY id")
        return [dict(row, id=0) for row in rows]


def pack(package, get, exists, output):
    with tempfile.TemporaryDirectory() as temp:
        files = {}
        for name in ("mmkv.default", "mmkv.default.crc"):
            files[name] = get("files/mmkv/" + name)
        for suffix in ("", "-wal", "-shm"):
            path = "databases/app_database" + suffix
            if exists(path):
                Path(temp, "app_database" + suffix).write_bytes(get(path))
        settings = {}
        for store, keys in {"transfer_queue": ["limit"], "component_updates": ["automatic", "unmetered"]}.items():
            path = "shared_prefs/" + store + ".xml"
            if exists(path):
                for entry in ET.fromstring(get(path)):
                    if entry.get("name") in keys:
                        value = entry.get("value")
                        settings[entry.get("name")] = int(value) if entry.tag == "int" else value == "true"
        manifest = {"format": 1, "package": package, "settings": settings, "history": history(Path(temp, "app_database")),
                    "hashes": {k: hashlib.sha256(v).hexdigest() for k, v in files.items()}}
        files["migration.json"] = json.dumps(manifest, ensure_ascii=False).encode()
        # An interrupted export must never overwrite the user's only backup.
        result = io.BytesIO()
        with zipfile.ZipFile(result, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            for name, data in files.items():
                archive.writestr(name, data)
        with os.fdopen(os.open(output, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "wb") as out:
            out.write(result.getvalue())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("preview", choices=PACKAGES)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    pkg = PACKAGES[args.preview]
    def adb(*cmd, check=True):
        return subprocess.run(["adb", *cmd], stdout=subprocess.PIPE, check=check)
    def exists(path):
        return adb("shell", "run-as", pkg, "test", "-f", path, check=False).returncode == 0
    adb("shell", "run-as", pkg, "id")
    adb("shell", "am", "force-stop", pkg)
    pack(pkg, lambda path: adb("exec-out", "run-as", pkg, "cat", path).stdout, exists, args.output)
    print("Saved", args.output, "· Keep this backup private. The preview remains installed.")


if __name__ == "__main__":
    main()

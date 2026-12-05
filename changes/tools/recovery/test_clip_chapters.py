import importlib.util
import unittest
from pathlib import Path

source = Path(__file__).resolve().parents[2] / "app/src/main/assets/transfer_worker.py"
spec = importlib.util.spec_from_file_location("worker", source)
worker = importlib.util.module_from_spec(spec)
spec.loader.exec_module(worker)


class ClipChapters(unittest.TestCase):
    def test_clip_rebases_both_sources(self):
        info = dict(section_start=600, section_end=750, duration=900,
                    chapters=[dict(start_time=0, end_time=610, title="Intro"),
                              dict(start_time=610, end_time=750, title="Benchmarks"),
                              dict(start_time=750, end_time=900, title="Results")],
                    sponsorblock_chapters=[dict(start_time=590, end_time=615,
                                                _categories=[("sponsor", 590, 615, "Sponsor")])])
        worker.clip_chapters(info)
        self.assertEqual(info["duration"], 150)
        self.assertEqual([(x["start_time"], x["end_time"]) for x in info["chapters"]], [(0, 10), (10, 150)])
        self.assertEqual(info["sponsorblock_chapters"][0]["_categories"], [("sponsor", 0, 15, "Sponsor")])

    def test_subtitles_crossing_clip_edges(self):
        text = "WEBVTT\n\n00:00:01.000 --> 00:00:03.500 align:start\nFirst\n\n00:00:06.000 --> 00:00:08.000\nOutside"
        result = worker.clip_subtitles(text, 2000, 5000)
        self.assertIn("00:00:00.000 --> 00:00:01.500 align:start", result)
        self.assertNotIn("Outside", result)
        self.assertTrue(result.startswith("WEBVTT"))
        srt = "1\n00:12:34,100 --> 00:12:36,500\nExample"
        self.assertIn("00:00:00,000 --> 00:00:01,500", worker.clip_subtitles(srt, 755000, 759000))

    def test_full_video_is_untouched(self):
        info = {"chapters": [], "duration": 60}
        worker.clip_chapters(info)
        self.assertEqual(info, {"chapters": [], "duration": 60})


if __name__ == "__main__":
    unittest.main()

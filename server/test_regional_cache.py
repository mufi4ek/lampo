import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from regional_cache import RegionalCache


class RegionalCacheTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.cache = RegionalCache(self.root)
        self.sample = {"regionId":"a","fact":{"update":"17.12.2026 10:00","data":{}},
                       "lastUpdateStatus":{"ok":True},"checkedAt":100}

    def write(self, region="a", data=None):
        tmp = self.root / "tmp"
        tmp.write_text(json.dumps(self.sample if data is None else data), encoding="utf-8")
        os.replace(tmp, self.root / (region + ".json"))

    def test_parse_once_and_reuse_serialized_bytes(self):
        self.write()
        with patch("regional_cache.json.load", wraps=json.load) as load:
            first = self.cache.wire("a")
            second = self.cache.wire("a")
            self.assertIs(first[0], second[0])
            self.assertEqual(self.cache.read("a"), self.sample)
            self.assertEqual(load.call_count, 1)

    def test_reader_mutation_does_not_leak(self):
        self.write()
        data = self.cache.read("a")
        data["fact"]["data"]["bad"] = True
        self.assertEqual(self.cache.read("a"), self.sample)
        self.assertNotIn("bad", json.loads(self.cache.wire("a")[0])["fact"]["data"])

    def test_replacement_updates_checked_time_without_changing_etag(self):
        self.write()
        old = self.cache.wire("a")
        self.write(data={**self.sample, "checkedAt":200})
        new = self.cache.wire("a")
        self.assertEqual(old[:2], new[:2])
        self.assertEqual(new[2], 200)
        self.write(data={**self.sample, "lastUpdateStatus":{"ok":False}})
        self.assertNotEqual(self.cache.wire("a")[1], old[1])

    def test_missing_corrupt_and_recovery(self):
        self.write()
        self.assertIsNotNone(self.cache.read("a"))
        path = self.root / "a.json"
        path.unlink()
        self.assertIsNone(self.cache.wire("a"))
        path.write_text("{broken", encoding="utf-8")
        self.assertIsNone(self.cache.read("a"))
        self.write(data={"fact":None})
        self.assertIsNone(self.cache.wire("a"))
        self.write()
        self.assertEqual(self.cache.read("a"), self.sample)

    def test_lru_and_weight_limits(self):
        cache = RegionalCache(self.root, max_entries=2)
        for name in ("a","b","c"):
            self.write(name)
        cache.read("a")
        cache.read("b")
        cache.read("a")
        cache.read("c")
        self.assertEqual(list(cache.entries), ["a","c"])
        tiny = RegionalCache(self.root, max_weight=1)
        self.assertEqual(tiny.read("a"), self.sample)
        self.assertEqual(len(tiny.entries), 0)
        self.assertEqual(tiny.weight, 0)

    def test_oversize_rejected_and_recovery(self):
        cache = RegionalCache(self.root, max_file_bytes=512)
        self.write()
        self.assertIsNotNone(cache.read("a"))
        (self.root / "a.json").write_bytes(b"x" * 513)
        self.assertIsNone(cache.read("a"))
        self.assertNotIn("a", cache.entries)
        self.write()
        self.assertEqual(cache.read("a"), self.sample)

    def test_invalid_region_rejected(self):
        for region in ("../a", "/tmp/a", "a/b", "", None):
            self.assertIsNone(self.cache.read(region))

    def test_invalid_utf8_rejected(self):
        (self.root / "a.json").write_bytes(b"\xff")
        self.assertIsNone(self.cache.read("a"))

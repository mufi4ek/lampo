import unittest
from audit_android_dependencies import audit

C = {"group": "example", "name": "library", "version": "1.0"}

class AuditTest(unittest.TestCase):
    def test_clear_and_deduplicate(self):
        def query(items):
            self.assertEqual(items, [{"package": {"name": "example:library", "ecosystem": "Maven"}, "version": "1.0"}])
            return {"results": [{}]}
        self.assertEqual(audit([C, C], query), {"status": "clear", "components": 1, "findings": []})

    def test_paginated_advisories(self):
        def query(items):
            if "page_token" not in items[0]:
                return {"results": [{"vulns": [{"id": "TEST-1"}], "next_page_token": "next"}]}
            self.assertEqual(items[0]["page_token"], "next")
            return {"results": [{"vulns": [{"id": "TEST-2"}, {"id": "TEST-1"}]}]}
        self.assertEqual(audit([C], query)["findings"], [
            {"package": "example:library", "version": "1.0", "ids": ["TEST-1", "TEST-2"]}])

    def test_incomplete_is_not_clear(self):
        with self.assertRaises(ValueError):
            audit([C], lambda _: {"results": []})
        with self.assertRaises(ValueError):
            audit([], lambda _: {"results": []})

if __name__ == "__main__":
    unittest.main()

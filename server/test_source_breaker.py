import unittest
from source_breaker import SourceBreaker

class SourceBreakerTest(unittest.TestCase):
    def test_cooldown(self):
        now = [100]
        b = SourceBreaker(clock=lambda: now[0])
        for _ in range(2):
            b.failure("kyiv", "mirror")
            self.assertTrue(b.allowed("kyiv", "mirror"))
        b.failure("kyiv", "mirror")
        self.assertFalse(b.allowed("kyiv", "mirror"))
        self.assertTrue(b.allowed("kyiv", "operator:0"))
        self.assertTrue(b.allowed("odesa", "mirror"))
        now[0] += 900
        self.assertTrue(b.allowed("kyiv", "mirror"))
        b.success("kyiv", "mirror")
        b.failure("kyiv", "mirror")
        self.assertTrue(b.allowed("kyiv", "mirror"))

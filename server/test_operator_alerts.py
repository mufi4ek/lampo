import unittest
from operator_alerts import OperatorAlerts

class AlertTest(unittest.TestCase):
    def test_transitions(self):
        a = OperatorAlerts(":memory:")
        self.addCleanup(a.close)
        def pending(health, failures=2):
            return list(a.pending({"operators":[{"region":"kyiv","health":health,"status":"error","consecutiveFailures":failures}]}))
        self.assertEqual(pending("healthy"), [])
        self.assertEqual(pending("unavailable", 1), [])
        self.assertEqual(pending("unavailable"), [("kyiv","unavailable")])
        a.delivered("kyiv","unavailable")
        self.assertEqual(pending("unavailable"), [])
        self.assertEqual(pending("healthy"), [("kyiv","healthy")])
        a.delivered("kyiv","healthy")
        self.assertEqual(pending("healthy"), [])

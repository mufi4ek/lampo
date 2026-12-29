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

class DeliveryTest(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        import tempfile
        from unittest.mock import patch
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.path = self.directory.name + "/alerts.sqlite"
        settings = patch.dict("os.environ", {
            "LAMPO_TELEGRAM_BOT_TOKEN": "test-token",
            "LAMPO_TELEGRAM_CHAT_ID": "test-chat",
        })
        settings.start()
        self.addCleanup(settings.stop)
        self.alerts = OperatorAlerts(self.path)
        self.addCleanup(self.alerts.close)

    def snapshot(self, health="unavailable"):
        return {"operators": [{"region": "kyiv", "health": health,
                               "status": "error", "consecutiveFailures": 2}]}

    def session(self, status=200, ok=True):
        from unittest.mock import AsyncMock, MagicMock
        session = MagicMock()
        response = session.post.return_value.__aenter__.return_value
        response.status = status
        response.json = AsyncMock(return_value={"ok": ok})
        return session

    async def test_success_is_persisted_across_restart_and_recovery(self):
        session = self.session()
        await self.alerts.poll(session, self.snapshot())
        session.post.assert_called_once()
        self.assertEqual(session.post.call_args.kwargs["json"],
                         {"chat_id": "test-chat", "text": "Lampo operator kyiv: unavailable"})
        reopened = OperatorAlerts(self.path)
        self.addCleanup(reopened.close)
        await reopened.poll(session, self.snapshot())
        self.assertEqual(session.post.call_count, 1)
        await reopened.poll(session, self.snapshot("healthy"))
        self.assertEqual(session.post.call_count, 2)
        self.assertEqual(list(reopened.pending(self.snapshot("healthy"))), [])

    async def test_rejected_or_failed_delivery_remains_pending(self):
        for status, ok in [(429, False), (200, False)]:
            with self.subTest(status=status, ok=ok):
                session = self.session(status, ok)
                await self.alerts.poll(session, self.snapshot())
                self.assertEqual(list(self.alerts.pending(self.snapshot())),
                                 [("kyiv", "unavailable")])
        session = self.session()
        session.post.side_effect = TimeoutError("test timeout")
        await self.alerts.poll(session, self.snapshot())
        self.assertEqual(list(self.alerts.pending(self.snapshot())),
                         [("kyiv", "unavailable")])
        await self.alerts.poll(self.session(), self.snapshot())
        self.assertEqual(list(self.alerts.pending(self.snapshot())), [])

    async def test_no_credentials_means_no_network_request(self):
        self.alerts.token = ""
        session = self.session()
        await self.alerts.poll(session, self.snapshot())
        session.post.assert_not_called()
        self.assertEqual(list(self.alerts.pending(self.snapshot())),
                         [("kyiv", "unavailable")])

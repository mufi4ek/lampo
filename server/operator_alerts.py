"""Operator alert transitions; persist only delivery state, never credentials."""
import asyncio
import logging
import os
import sqlite3

LOG = logging.getLogger("lampa.alerts")

class OperatorAlerts:
    def __init__(self, path):
        self.token = os.environ.get("LAMPO_TELEGRAM_BOT_TOKEN", "")
        self.chat = os.environ.get("LAMPO_TELEGRAM_CHAT_ID", "")
        self.db = sqlite3.connect(path)
        with self.db:
            self.db.execute("CREATE TABLE IF NOT EXISTS alerts (region TEXT PRIMARY KEY, health TEXT NOT NULL)")
    @property
    def configured(self):
        return bool(self.token and self.chat)
    def pending(self, snapshot):
        for row in snapshot["operators"]:
            region, health = row["region"], row["health"]
            previous = self.db.execute("SELECT health FROM alerts WHERE region=?", (region,)).fetchone()
            old = previous[0] if previous else "healthy"
            if health not in ("healthy", "degraded", "unavailable") or health == old:
                continue
            if health == "unavailable" and row["status"] == "error" and row["consecutiveFailures"] < 2:
                continue
            yield region, health
    def delivered(self, region, health):
        with self.db:
            self.db.execute("INSERT INTO alerts VALUES (?,?) ON CONFLICT(region) DO UPDATE SET health=excluded.health", (region, health))
    async def poll(self, session, snapshot):
        if not self.configured:
            return
        for region, health in self.pending(snapshot):
            try:
                async with session.post("https://api.telegram.org/bot"+self.token+"/sendMessage",
                    json={"chat_id":self.chat,"text":"Lampo operator "+region+": "+health}, timeout=15) as response:
                    if response.status != 200 or not (await response.json()).get("ok"):
                        LOG.warning("Telegram alert rejected")
                        return
                self.delivered(region, health)
            except Exception:
                LOG.warning("Telegram alert delivery failed")
                return
    async def loop(self, session, monitor, config):
        while True:
            try:
                await self.poll(session, monitor.snapshot(config))
            except Exception:
                LOG.warning("Operator alert cycle failed")
            await asyncio.sleep(300)
    def close(self):
        self.db.close()

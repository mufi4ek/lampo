"""Per-source cooldown for repeated transport failures."""
import time

class SourceBreaker:
    def __init__(self, threshold=3, cooldown=900, clock=time.monotonic):
        self.threshold = threshold
        self.cooldown = cooldown
        self.clock = clock
        self.states = {}
    def allowed(self, region, source):
        return self.clock() >= self.states.get((region, source), (0, 0))[1]
    def success(self, region, source):
        self.states.pop((region, source), None)
    def record_result(self, region, source, reason):
        """Ordinary publication gaps should not open the transport circuit."""
        if reason in {"","incomplete_coverage","missing_today","missing_timestamp",
                      "older_than_cache","official_emergency_active","schedule_not_published","before_operational_transition","stale_svitlobot_publication","incomplete_svitlobot_today",
                      "mirror_operational_uncertain","svitlobot_snapshot_changed","official_scope_uncertain","mirror_source_conflict","no_usable_mirror","timestamp_out_of_range"}:
            self.success(region,source)
        else:
            self.failure(region,source)
    def failure(self, region, source):
        key = (region, source)
        count = min(self.threshold, self.states.get(key, (0, 0))[0] + 1)
        self.states[key] = (count, self.clock() + self.cooldown if count >= self.threshold else 0)


"""Bounded refresh allocation for the two priority Kyiv operators."""
import asyncio

PRIORITY=frozenset(("kyiv","kyiv-region"))

def official_budget(region,remaining,priority_limit):
    # Preserve 45 seconds for the Kyiv fallback, even after multiple adapters.
    if region in PRIORITY:
        return max(0,min(priority_limit,remaining-45))
    return max(0,min(45,remaining))

class CollectorLanes:
    def __init__(self):
        self.priority=asyncio.Semaphore(1)
        self.normal=asyncio.Semaphore(2)

    def gate_for(self,region):
        return self.priority if region in PRIORITY else self.normal

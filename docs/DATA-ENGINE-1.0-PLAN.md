# Lampo Data Engine 1.0
Continue 0.2 in this branch; no production deployment or main merge.
## Milestones
1. Kyiv city and Kyiv oblast: independently verify official DTEK URLs, robots policy, group catalog and real payload fixtures; run read-only probes from deployment network.
2. Separate schedule and operational notice adapters. Accept only verified operator notices with explicit territory, publication timestamp, mode and effective period. Never infer emergency from missing schedules. Preserve last-good schedule; do not present it as active during confirmed suspension. Require explicit verified resumption; expired evidence becomes unknown.
3. Independent mode (planned/emergency/incident/none/unknown), availability (available/partial/unpublished/error), freshness (fresh/stale/unknown). Preserve provenance and observation versus publication timestamps. Keep Beta9 wire contract; add optional fields.
4. Registry of operators, service zones, group aliases and capabilities. Separate Kyiv city from oblast and overlapping operators including railway where verified. Expand by tested operator, not oblast assumptions.
5. Bounded asynchronous fetching, per-host limits, timeouts, jitter/backoff, circuit breakers, conditional HTTP, atomic last-good cache, validation, deduplication, monitoring and alert transitions. Respect access policies.
6. Test recorded official fixtures, malformed payloads, missing groups, stale/future timestamps, emergency/resumption, conflicting evidence, midnight and DST, outages of upstream services. No fabricated live coverage.
7. Integrate Android/PWA/iOS/Telegram through versioned API. Publish regional Telegram summaries only on meaningful changes. Website remains promotional, no public schedules.
## Future map contract
Stable operator_id, zone_id, settlement_id, address_id and group_id; versioned many-to-many address/group assignments with effective dates and source provenance. Optional geocoding coordinates, precision, licensing and attribution stored separately. Never expose saved user addresses or infer actual power at a building from planned slots. Map states distinguish scheduled, confirmed incident, unknown and stale. Future bounding-box queries, pagination, spatial indexes and vector tiles; no map implementation required now.
## Release gates
Verified real source payloads for both Kyiv zones, passing tests and CI, measured refresh latency, safe fallback, no false emergency status, compatibility checks and explicit deployment approval.

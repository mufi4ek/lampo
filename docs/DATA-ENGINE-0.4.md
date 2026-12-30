# Lampo Data Engine 0.4

Scope: the existing engine, not a second backend. Kyiv city (kyiv) and Kyiv oblast (kyiv-region) remain separate operator domains. No VPS or Firebase changes.

## Client contract (additive)
- Schedule and catalog include dataStatus: mode (emergency / scheduled / unknown), freshness (current / stale / unavailable), today/tomorrow (complete / partial / unavailable), knownHoursToday, knownHoursTomorrow, expectedHoursPerDay.
- "scheduled" means the regional plan has usable published intervals, not measured physical power. Partial days must not be rendered as fully known. Missing data, stale data, and transport failures never imply an emergency.
- Emergency mode requires explicit cancellation language, official provenance and recent publication. A direct adapter may accept a JSON attention object only with text and update fields; the six-hour notice age and 30-minute verification window are conservative engineering defaults, not operator SLA. The notice-only response has empty schedule data and publicationKind notice; clients must inspect dataStatus before intervals. Legacy operator notes use the schedule publication timestamp as a conservative fallback, not locally observed timestamps.
- sourceOrigin retains actual provenance even where Beta9 needs the dtek-mirror enum. Third-party schedule notice text is not forwarded. Official notices can block mirror replacement while valid.
- Cached schedule response ETag changes at the freshness/mode transition even when the file is unchanged. checkedAt remains in X-Lampo-Checked-At.
- The catalog exposes zoneKeys mapping GPV groups to stable, operator-scoped keys such as kyiv-region:GPV5.2. Future geometry/address-zone tables can join on these keys. A group is not an inferred geographic polygon: require verified operator/address data or licensed geometry before mapping. Never publish a user's home address or precise location.

## Verification
Run in server: python -m unittest test_engine04 test_data_engine test_reliability test_source_policy200
These are synthetic fixtures; official DTEK HTML and the attention JSON shape require live integration verification before claiming emergency coverage. Do not attempt to bypass robots or access restrictions. No nationwide accuracy claim. App and bot need to consume the added fields for new user-facing wording.

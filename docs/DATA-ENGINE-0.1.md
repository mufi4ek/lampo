# Lampo Data Engine 0.1 (Beta9 compatible)

Superseded by [0.2](DATA-ENGINE-0.2.md): do not deploy 0.1.

New official-first collection policy. First-party DTEK page JSON parser (Kyiv, Kyiv oblast, Odesa, Dnipro, CEK) and public YASNO planned-outages adapter (Kyiv, Dnipro, CEK). The parser is independent of third-party mirror data. Requests use an identifying agent, respect robots exclusion and refuse redirects, HTTP errors, invalid content and traffic challenges. No attempt to bypass access restrictions. Public endpoints still require a live check from deployment network; no guarantee schedules are published or available. Other regions keep the existing official adapter library, third-party JSON feeds only as fallback. No claim that all regional parsers have been rewritten.

Dates use Europe/Kyiv, only today and tomorrow, missing slots remain unknown. Explicit full-region emergency disables the displayed schedule. Existing cache, per-source cooldown, atomic writes, monitor and alert infrastructure reused. Stale results cannot replace newer data; incomplete results cannot erase known current/tomorrow slots. API 1.6.4 and Beta9 clients remain wire-compatible: for DTEK an official `sourceKind: operator` on disk is serialized as legacy `dtek-mirror` solely for compatibility; `sourceOrigin: official` and source label identify real provenance.

## Deployment (manual, after green CI and probe)
Download `Lampo-Data-Engine-server` from GitHub Actions, extract outside /opt/lampo/server and run the existing reviewed `update.sh` as root. It tests the package, backs up code/catalog and rolls back on health failure. It keeps service environment and existing cache, rebuilds settlement catalog (requires GeoNames access). No Firebase settings are changed.
Before deployment: run `/opt/lampo/.venv-service/bin/python probe_data_engine.py` in extracted server directory; inspect official sources, dates and group coverage. A lack of data or robots disallow is a legitimate unavailable result. Do not deploy just to bypass operator restrictions.

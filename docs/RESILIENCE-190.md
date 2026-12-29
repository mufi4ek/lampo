# 1.9.12 / build 190 — resilience

- Existing atomic regional cache retains the last schedule on collector failure; the failure status is exposed rather than claiming fresh data.
- Existing same-region mirror and operator fallback remains active; older or invalid schedules are rejected.
- Transport failures trigger a process-local per-source circuit breaker after three consecutive failures, with a 900-second cooldown. Restart clears breaker state. No new independent upstream provider or offsite backup is included.
- `/health` includes aggregate operator health counts, without credentials or raw errors.
- Telegram delivery is deferred: leave `LAMPO_TELEGRAM_BOT_TOKEN` and `LAMPO_TELEGRAM_CHAT_ID` unset. Optional alert state is persisted in SQLite; live delivery has not been tested.
- Acceptance: server unit tests, Android tests, signed APK/AAB, SBOM, secret scanning, and manual outage/recovery verification before production deployment.
- No VPS changes or main merge are authorized by this release preparation.

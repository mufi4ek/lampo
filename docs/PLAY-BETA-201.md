# ЛампоСвіт Android 2.0.0-beta6 (201) — closed testing candidate
This build is for closed testing, not stable/production release. Do not merge or deploy VPS.

## Scope
- Recent changes use an explicit expand/collapse button with a separate count; preserves detailed intervals and net change.
- Community buttons use readable labels and Ukrainian count plurals. Missing votes are not represented as zero.
- Confirmed own vote shows chosen status, expiration and a Change action. Card stays at same position. Vote cancellation is visible only when an active vote exists; history and private house status remain accessible.
- Previous beta5 improvements retained. No new permissions or server/API changes in this build.

## Before uploading
- Require green Android workflow including unit/coverage, server and PWA tests, signing, bundletool, target/version, native-library alignment, SBOM, dependency audit and secret scanning.
- Upload signed AAB to the closed testing track, not production. Verify the Play Console accepts version 201 and existing signing key. Add release notes:
  - Покращено головний екран, графіки, голосування та сповіщення.
  - Виправлено перемикання дат і відкриття довгих вікон.
  - Додано короткий тур і зрозумілі повідомлення про обмеження оновлення.
- Run real-device test: upgrade from 1.9.10/188, first install tour, address selection, calendar, recent change expand/collapse, vote/read/change/clear/expiration, network failure, large fonts, dark/light modes and expanded sheets, notifications and reboot. No device tests claimed by CI.
- Server-side beta5 features remain undeployed; source migration, own parsers, nearest-address background selection not complete. Do not present them as released.

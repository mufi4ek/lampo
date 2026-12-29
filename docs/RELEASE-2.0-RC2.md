# 2.0.0 RC2 / build 195 — release acceptance

This is a candidate, not the stable 2.0.0 release. No production deployment is authorized.

## Automated baseline
- Android #356, Development #230 and Secret scan #236 passed at `de98697c38806c5570e96b2820b1abd5b07ed878`: https://github.com/mufi4ek/lampo/actions/runs/52413127130
- APK/AAB certificate matches build 188, SHA256SUMS for both, target SDK 36, mapping and runtime SBOM. Native debug symbol archive was not generated; do not fabricate it.
- LINE coverage on that revision: Schedule 87.50%, PushSync 75%, Alerts 37.23%. Additional tests require fresh CI; these numbers are not claimed for newer commits.
- Main history is incorporated into the candidate, preserving the more recent roadmap statuses and original license.

## Must verify on the final commit
- [ ] All three workflows green and final APK/AAB, checksums, mapping and SBOM present.
- [ ] Dependency vulnerability audit with findings reviewed; SBOM alone is not an audit.
- [ ] Install and upgrade from Play 1.9.10 without data loss on Android 8+ and modern Android; verify address search, offline cache, midnight transitions, widgets, scheduled and push notifications, and permission denial.
- [ ] Firebase API restrictions, App Check and real FCM; validate Play Console AAB and native-symbol warning (if present).
- [ ] Production iOS/PWA parity and API compatibility; reconcile local production bridge before any server deployment.
- [ ] Backup/restore rehearsal and live Telegram delivery/recovery in a safe staging environment; credentials must stay out of source and logs.
- [ ] Review release PR and obtain approval before merging or deploying.
- [ ] Once these gates are complete, bump version to 2.0.0 with a new versionCode, rebuild and repeat final verification.

The PWA and server CI packages are prototypes/source snapshots, not production deployment archives.

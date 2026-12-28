# 2.0.0 RC1 (194)

Integration branch based on dev/testing-194 with security changes from dev/security-195. Main and VPS remain unchanged.

## Release gates
- Green Android build, development tests and secret scanning on final commit.
- Verify APK/AAB version, certificate, checksums, SBOM and R8 mapping.
- Test upgrade from published 1.9.10, cold start, address search, offline schedule, midnight and timezone transitions, widgets, notifications and real FCM delivery.
- Verify Firebase console restrictions and dependency vulnerability audit separately.
- Verify iOS/PWA parity and server compatibility before stable release; prototype artifacts are not deployment packages.
- Do not publish or merge main before approval. RC2 addresses regression findings.

Coverage targets and physical-device results must be reported from actual evidence, not assumed.

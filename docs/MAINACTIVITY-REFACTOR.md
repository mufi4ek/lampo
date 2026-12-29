# MainActivity refactor — 1.9.11 / build 189

Base: dev/play-189. Draft PR #38. No main merge or VPS deployment.

- [x] Extract presentation formatters.
- [x] Extract address HTTP client.
- [x] Extract settings, places and address entry screens.
- [x] Extract multi-address overview rendering.
- [x] Extract address ordering as pure Java; cover with JUnit.
- [x] Enable Android CI on refactor branch.
- [x] Extract detail home rendering into DetailHomeScreen.
- [x] Extract schedule panel and render navigation state, with JUnit tests.
- [ ] Reduce remaining screen-to-activity dependencies.
- [x] Move connectivity state, callbacks and reconnect timer into persistent NetworkLifecycle.
- [x] Verify Gradle tests and coverage at build 280 baseline.
- [x] Build 280 produced APK, AAB, SBOM, R8 mapping and unit-test reports.
- [ ] Recheck final revision and device behavior.
- [ ] Review PR and real-device regression checklist before merge.

## Verification
Build 263 compiled Android sources but failed two PlacesState tests due to Robolectric SDK download IOException. Replaced the Android-dependent ordering test with plain JUnit while preserving the ordering policy. Build 267 passed Android workflow, Development tests and Secret scanning. DetailHomeScreen extraction was committed afterward; fresh CI required.

## Next releases
1.9.12: redundant data sources and Telegram monitoring. 1.9.13: optimization. 1.9.14: extended tests. 1.9.15: security and Google Play. 2.0.0 RC1 integration, RC2 regression, stable release.

Build 280 (9069ea6) passed all three workflows. Artifacts: https://github.com/mufi4ek/lampo/actions/runs/51291114443. Removed obsolete schedule fields afterward; final CI pending. Screen helpers still depend on MainActivity; no claim of complete decoupling.

Architecture follow-up: build 284 passed all workflows. NetworkLifecycle and HomeScreen no longer require MainActivity; PlacesScreen, OverviewScreen, SettingsScreen, DetailHomeScreen and AddressFlow receive explicit data/actions where practical. Remaining UI helpers retain Activity coupling intentionally; final CI and physical-device regression are pending.

## Final automated verification
Build 298 (https://github.com/mufi4ek/lampo/actions/runs/51519380990), code commit `2d1fad83e6b6d3eaed40f81e7c4790d73d91e75b`: Android build, development tests and secret scanning all passed. Signed APK artifact 17741501186; AAB artifact 17740777435; SBOM 17741630503; test reports 17741335619; R8 mapping 17741246168. MainActivity decreased from 250951 to 222791 characters. Physical-device regression remains unverified: check address switching, settings, offline/reconnect, midnight transitions, notification permissions and countdowns on actual devices. Do not merge or deploy automatically.

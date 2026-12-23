# MainActivity refactor — 1.9.11 / build 189

Base: dev/play-189. Draft PR #38. No main merge or VPS deployment.

- [x] Extract presentation formatters.
- [x] Extract address HTTP client.
- [x] Extract settings, places and address entry screens.
- [x] Extract multi-address overview rendering.
- [x] Extract address ordering as pure Java; cover with JUnit.
- [x] Enable Android CI on refactor branch.
- [x] Extract detail home rendering into DetailHomeScreen.
- [ ] Finish state ownership and reduce direct host dependencies.
- [ ] Finish lifecycle and network ownership; reduce host coupling.
- [ ] Verify all Gradle tests and coverage after latest changes.
- [ ] Verify SBOM, signed APK/AAB, manifest and checksums.
- [ ] Review PR and real-device regression checklist before merge.

## Verification
Build 263 compiled Android sources but failed two PlacesState tests due to Robolectric SDK download IOException. Replaced the Android-dependent ordering test with plain JUnit while preserving the ordering policy. Build 267 passed Android workflow, Development tests and Secret scanning. DetailHomeScreen extraction was committed afterward; fresh CI required.

## Next releases
1.9.12: redundant data sources and Telegram monitoring. 1.9.13: optimization. 1.9.14: extended tests. 1.9.15: security and Google Play. 2.0.0 RC1 integration, RC2 regression, stable release.

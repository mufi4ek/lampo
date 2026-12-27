# 1.9.13 (191) optimization

- Resource shrinking and staged R8 shrinking/optimization enabled; app package keep rules retained.
- Removed five unreferenced private UI helpers; avoided redundant preference edits, progress updates and history serialization; invalidated stale weather search responses.
- CI build 311, commit fbb5b6c: Android build, Development tests and secret scanning passed. CI archive sizes: APK 668957 bytes, AAB 1282571 bytes; build 190 baseline 2558224 and 4393051 bytes respectively. These are compressed CI artifacts, not installed sizes.
- Before publication: install signed release on physical devices, verify upgrade, cold start, schedule, address search, widget, notifications, offline mode and Firebase push. Measure startup and memory separately. No device performance or runtime compatibility claim is made.
- No main merge or VPS deployment. Server/PWA prototype artifacts are not for deployment.

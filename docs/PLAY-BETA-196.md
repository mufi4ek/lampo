# Google Play beta 2.0.0-beta1 / 196

Candidate for a Play testing track, not a stable production release.

- Previous RC2 final commit 926458c passed CI #360; Alerts 54.74%, PushSync 75%, Schedule 87.50%.
- Beta uses the same application ID and verified signing identity as build 188; versionCode 196, target SDK 36, min SDK 26. Never upload a build with a versionCode already used in Play.
- CI now audits exact resolved Maven coordinates via OSV, fails on findings or errors, and produces an audit report. OSV does not guarantee absence of all vulnerabilities.
- CI validates the AAB with SHA-256-pinned bundletool, checks the actual base manifest, APK ZIP alignment and native library inventory; if native 64-bit libraries are present, verifies ELF load alignment. Native symbols are only requested if native code is packaged.
- Do not create fake symbol files. If Play still reports a symbols notice, inspect its findings for the uploaded AAB.
- Download the AAB only from the successful final beta workflow, compare its SHA256SUMS, and upload to an internal or closed testing track. Do not promote to production.
- Test actual Play install and upgrade from 1.9.10, permissions, addresses, schedule and offline behavior, notifications, push, widgets and midnight changes. Confirm Firebase and Play Console reports.
- Production VPS, existing iOS bridge/PWA and Telegram configuration remain unchanged; backup/restore and live server alerts need separate staging verification.

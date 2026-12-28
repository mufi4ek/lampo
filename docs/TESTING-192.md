# 1.9.14 / build 192

Verified baseline: e35506cd39b0141d5c22031f62bfdef601bc98a0. Android build 317, development tests 186 and secret scanning 175 succeeded. APK and AAB artifacts are available in run 52197661350.

Added boundary tests for refresh policy, planner midnight/DST behavior, reminders, address search and push subscriptions. Robolectric is not a substitute for physical-device or real FCM delivery tests.

Coverage reporting added in 4d5084c8b04417e434015ef598cac031270631cb; build 318 pending at documentation time. The 80% target is not yet verified.

Release blockers: review actual class coverage; verify signing certificate against the known upload certificate (jarsigner reported an untrusted certificate chain); execute physical-device checklist in TESTING.md including upgrade, offline, midnight, widgets and notification delivery. No production deployment or main merge authorized.

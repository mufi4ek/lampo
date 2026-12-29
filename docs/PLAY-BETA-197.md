# Google Play beta 2.0.0-beta2 / 197

Based on verified beta1 (196), Android CI #362. Same application ID, signing identity and SDK levels.
- Today/Tomorrow on the Android home schedule updates only the schedule card content, not the full page.
- Directional 260 ms fade/slide for the incoming list; active tab and date update synchronously.
- No animation in battery saver, simple home or when Android animations are disabled. Repeated taps do not redraw; fast alternating taps cancel previous animations.
- Test actual device behavior: both directions, missing tomorrow data, repeated taps, date changes, offline cache and scroll position (shorter content may clamp scrolling).
- Retain all beta1 security and Play validation gates. Native symbols from third-party AndroidX DataStore remain unavailable if the build does not produce them.
- Testing track only; no production promotion or VPS deployment.

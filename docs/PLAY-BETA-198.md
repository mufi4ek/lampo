# Google Play beta3 / 198

Incremental Android redesign based on the approved references (existing palette and functionality).
- Pinned/selected address opens directly on cold start; address overview remains accessible from the address card.
- Primary status shows the status, next confirmed transition time, explicitly scheduled/cached countdown and next interval. Unknown and suspended data never receives a fabricated time.
- Schedule first, voting and other optional blocks below; compact period rows retain each duration and full interval, highlight current period and include a 24 h color scale.
- Segmented day selection, animated refresh icon, floating bottom navigation with padding for the last scroll item, consistent wordmark.
- Winter effects remain user-selectable, default off for new settings; prior preference retained.
- Automatic tests and signing/audit/bundle gates required. Visual verification on a physical device still required, including small screens, font scaling, both themes, long/unknown schedules, quick taps, scroll and safe insets.
- Experimental source monitoring and redesigned notifications are planned separately, not implemented in this build. No VPS or main change.

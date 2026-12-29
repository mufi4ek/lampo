# 2.0.0-beta10 (205) — emergency outages
Based on Beta 9, not on the paused Data Engine branch. Maintains the existing API and sources.
- Explicit region-wide emergency suspension is valid even if the current day's intervals are absent; do not infer emergency from network errors, missing dates, local notices or hypothetical text.
- Accept a dated, successful feed; preserve the notice and omit all plan intervals during suspension. A newer valid schedule restores regular operation. Failed checks or old timestamps make the notice unconfirmed, not a new claim of emergency.
- Android: dedicated amber status card, no countdown, planning block or current-day totals during suspension; community voting remains independent, reminders suppressed, notice/recovery alerts respect user preferences. Calendar history is kept for past days.
- Repository PWA prototype: same suspension semantics; this is not the separately deployed iOS website/PWA.
- Live upstream behavior is not guaranteed: an upstream must actually publish a qualifying notice. Missing data alone remains unavailable. No VPS deployment, main merge or Firebase changes.

If upstream lacks the notice, a server administrator may record a **verified** operator announcement locally with `python emergency_notice.py --region kyiv-region --hours 3 --text 'Екстрені відключення. Стабілізаційні графіки не діють.'` using the service cache directory. Do not publish without checking the operator first. The notice is geographically scoped, automatically becomes unconfirmed after the check freshness window and expires as an unconfirmed warning; a newer dated usable operator publication supersedes it. No fake schedule or invented verification timestamp is generated.

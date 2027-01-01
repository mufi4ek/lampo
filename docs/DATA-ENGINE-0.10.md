# Lampo Data Engine 0.10 — publication integrity

Development branch only. No VPS deployment or main merge. Existing Beta 9 response format remains compatible.

## Changes

- Mykolaiv, Lviv, Chernivtsi, Poltava and legacy operator normalizers retain independent day publication timestamps. The main publication timestamp represents today's plan, not the maximum of today's and tomorrow's clocks.
- A newer tomorrow publication cannot refresh an unchanged, observed (undated) today plan. Observed timestamps remain explicitly marked; a local observation cannot clear a persisted emergency/uncertainty transition.
- Reject regressions in independently published days, including a tomorrow regression hidden inside an otherwise newer package. Compare exact publication versions per day instead of comparing a package-wide maximum; avoid treating different legitimate tomorrow versions as equal-version conflicts.
- Validate date metadata and prune metadata for groups/days removed by the region registry. Live probe uses the same structural validator as the collector.
- Preserve the existing official source preference, cached known slots, response compatibility, bounded transport and regional coverage keys.

## Source checks (1 Jan 2027, Kyiv time)

| Region | Official probe |
|---|---|
| Kyiv city | robots_http_403 |
| Kyiv region | robots_http_403 |
| Zaporizhzhia | 576/576 today, published 16:44, 4.429 s |
| Poltava | 576/576 today, published 17:38, 4.414 s |

No tomorrow schedule was available in those two successful probes. Additional exploration: Cherkasy and Prykarpattia API robots requests were denied; Kharkiv returned a maintenance page; Sumy news page contains image-based publications rather than a validated machine-readable schedule; Khmelnytskyi's available news did not establish a current plan. Volyn/Zakarpattia image/API endpoints were not confirmed. None of these exploratory sources is activated, and no access controls were bypassed. Existing Kyiv mirrors also returned no usable current plan.

## Local verification

181 server tests (11 additional regressions), Python compilation, 11 PWA contract tests. Live results describe plans, not actual household power. Next: validate a permitted independent Kyiv feed and verify image-based sources against explicit dates, grid layout and legend before enabling any adapter.

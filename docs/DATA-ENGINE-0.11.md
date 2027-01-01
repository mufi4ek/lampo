# Lampo Data Engine 0.11 — official Sumy image adapter

Development branch only. No production deployment or Android release.

## Verified new source

Official operator news: https://www.soe.com.ua/press-service/news. Lampo reads the public Next Flight JSON data without executing scripts. It selects the latest current/future GPV article by creation timestamp (not views or 'updatedAt'), verifies the article date and category, and reads exactly one PNG from an exact official host/path allowlist. The latest invalid/unrecognized GPV notice blocks fallback to an older post. Next Flight UTF-8 length-prefixed article content is supported.

The local OCR module accepts only the two reviewed PNG dimensions (1324×1862 and 1596×1862) with 12 expected subgroup labels and 4/5 interval columns. It separates the date, group, times, and independently printed durations; all interval clocks must be recognized confidently, sorted, half-hour aligned, and consistent with their durations. No default for unrecognized/empty subgroup rows, no OCR correction of interval times, and no use of stale or mismatched dates. A standalone OCR letter O in the printed zero-hour duration is accepted as zero only if the separately recognized interval duration agrees. Image bytes, dimensions, formats and subprocess duration are bounded; no shell command, executable JS, external OCR service or user address information.

Lampo now has 12 owned regional operator adapters. Sumy is registered for the normal collector/probe/catalog, with no website schedule publication.

## Live check, 1 January 2027

The exact official latest news item published at 11:18 Kyiv time was fetched and decoded end-to-end: 12/12 subgroups, 576/576 half-hours today, 11.109 seconds including network and OCR. All 576 states were cross-checked with a manual reading of the actual official image. Two additional actual operator images (the initial January 1 schedule and December 31 revision) decoded successfully, including the 5-column template and a 30-minute interval. No tomorrow publication was available in this probe. Raw operator images are not committed.

## Deployment dependencies

Python: Pillow >=11,<14 (added to requirements). Linux: Tesseract with English data. For Debian/Ubuntu, at the future authorized deployment:

    sudo apt-get install -y tesseract-ocr tesseract-ocr-eng
    python -m pip install -r server/requirements.txt

Use the project's existing virtual environment. The new adapter fails closed if required software is unavailable. CI installs the same dependencies. Production VPS was not modified. The broader dependency's installed runtime registry was not exercised locally because ua_outages is not installed in this sandbox; the adapter and normal collector routing are unit-tested, and end-to-end source probe is verified.

## Tests

195 local server tests (14 new tests), Python compilation, 11 PWA contract tests. Tests cover date, group, layout, interval/duration consistency, unknown newest publication, UTF-8 Flight reference, path restriction and wiring. Kyiv and Kyiv Oblast still require a permitted current source; no bypass of DTEK protections. OCR formats other than the measured profiles, explicit no-outage rows and emergency notices need separately validated support.

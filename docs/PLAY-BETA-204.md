# 2.0.0-beta9 (204)

Diagnostic build for App Check failures on Google Play. The API access sheet and `LampoAppCheck` log tag report allowlisted SDK failure codes and app signing SHA-256 (sheet only). The token, raw SDK response, API keys and user data are not logged. A generic Firebase 403 is classified as denial, not evidence of failed attestation. Existing API enforcement stays enabled; no VPS changes. Verify on Play-installed build, then compare certificate to Play app signing SHA-256 and record the reason. This build does not assert that attestation has been fixed.

# Firebase Android client configuration

Gitleaks detected the Google API key in app/google-services.json line 18. This client configuration is distributed with the APK and is not a service-account private key. The exact finding is excluded, not the entire file or rule. Cloud configuration has not been verified.

Owner checklist: inspect key usage and allowed APIs in Google Cloud; restrict to the required Firebase APIs and Android package ua.lampa.app with the appropriate signing SHA-1 where supported. Test push, App Check and installation/update on a real device before enforcing changes. Do not commit service-account JSON or signing credentials. Review any new findings independently. If misuse or unintended API access is discovered, restrict or rotate the key with a staged client migration.

# Google Play build 189

Play-only branch: exclude website Updates.java, replace with store navigation, remove install permission and update FileProvider, remove automatic update UI and resume checks. Website distribution remains on prior branch; do not publish this APK as website update. Same application ID and signing configuration, minSdk 26, targetSdk 36. CI checks APK permission absence and AAB signature; AAB manifest and physical device verification still required. No VPS changes.

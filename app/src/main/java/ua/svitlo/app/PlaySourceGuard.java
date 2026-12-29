package ua.svitlo.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

/**
 * A user-facing distribution check, not a cryptographic integrity check.
 * For strong attestation, verify Play Integrity tokens on the backend.
 */
final class PlaySourceGuard {
    private static final String PLAY_INSTALLER = "com.android.vending";
    private static final String PLAY_URL = "https://play.google.com/store/apps/details?id=ua.lampa.app";
    private static final String BETA_URL = "https://lampo-svit.pp.ua/beta";

    private PlaySourceGuard() {}

    static boolean shouldRequestPlayInstall(Activity activity) {
        try {
            String installer;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                installer = activity.getPackageManager()
                        .getInstallSourceInfo(activity.getPackageName())
                        .getInstallingPackageName();
            } else {
                installer = activity.getPackageManager()
                        .getInstallerPackageName(activity.getPackageName());
            }
            return !PLAY_INSTALLER.equals(installer);
        } catch (Exception e) {
            // An unknown source is not evidence of a Play installation.
            return true;
        }
    }

    static boolean showPlayInstallPromptIfNeeded(Activity activity) {
        if (!shouldRequestPlayInstall(activity)) return false;
        new AlertDialog.Builder(activity)
                .setTitle("Встанови ЛампоСвіт із Google Play")
                .setMessage("Цю копію застосунку встановлено не через Google Play або джерело встановлення невідоме. "
                        + "Для отримання оновлень встанови офіційну версію через Google Play. "
                        + "Інструкція для бета-тестувальників є на lampo-svit.pp.ua/beta та в Telegram @lamposvit. "
                        + "Якщо Google Play не дозволяє встановити версію поверх старої, спочатку збережи важливі локальні дані: "
                        + "видалення застосунку може очистити адреси та налаштування.")
                .setCancelable(false)
                .setPositiveButton("Відкрити Google Play", (dialog, which) -> {
                    try {
                        Intent play = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=ua.lampa.app"));
                        play.setPackage(PLAY_INSTALLER);
                        activity.startActivity(play);
                    } catch (Exception e) {
                        activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_URL)));
                    }
                    activity.finish();
                })
                .setNeutralButton("Інструкція", (dialog, which) -> {
                    activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(BETA_URL)));
                    activity.finish();
                })
                .setNegativeButton("Закрити", (dialog, which) -> activity.finish())
                .show();
        return true;
    }
}

import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile
from verify_beta_bundle import check

class BundleTest(unittest.TestCase):
    def test_manifest_and_absence_of_native_libraries(self):
        with tempfile.TemporaryDirectory() as folder:
            folder = Path(folder)
            manifest = folder / "manifest.xml"
            text = ('<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
                    'package="ua.lampa.app" android:versionCode="203" android:versionName="2.0.0-beta8">'
                    '<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="36"/>'
                    '<application android:usesCleartextTraffic="false"/></manifest>')
            manifest.write_text(text)
            config = folder / "config.txt"
            config.write_text("")
            bundle, apk = folder / "app.aab", folder / "app.apk"
            for archive in (bundle, apk):
                with ZipFile(archive, "w") as z:
                    z.writestr("base/dex/classes.dex", "test")
            report = check(manifest, config, bundle, apk, 203, "2.0.0-beta8")
            self.assertEqual(report["aab_native_libraries"], [])
            self.assertEqual(report["apk_native_libraries"], [])
            self.assertEqual(report["versionCode"], 203)
            self.assertEqual(report["versionName"], "2.0.0-beta8")
            with self.assertRaises(ValueError):
                check(manifest, config, bundle, apk, 203, "2.0.0-beta7")
            manifest.write_text(text.replace('versionCode="203"', 'versionCode="202"'))
            with self.assertRaises(ValueError):
                check(manifest, config, bundle, apk, 203, "2.0.0-beta8")
            manifest.write_text(text)
            with ZipFile(bundle, "a") as z:
                z.writestr("base/lib/arm64-v8a/libexample.so", "test")
            with self.assertRaisesRegex(ValueError, "16 KiB"):
                check(manifest, config, bundle, apk, 203, "2.0.0-beta8")

if __name__ == "__main__":
    unittest.main()

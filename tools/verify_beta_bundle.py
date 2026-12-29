"""Verify bundle manifest and packaged native libraries for the Play beta."""
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

ANDROID = "{http://schemas.android.com/apk/res/android}"
NATIVE = re.compile(r"(?:^|/)lib/([^/]+)/[^/]+\.so$")

def check(manifest, config, aab, apk, version_code, version_name):
    root = ET.parse(manifest).getroot()
    expected = {"package": "ua.lampa.app", ANDROID + "versionCode": str(version_code),
                ANDROID + "versionName": version_name}
    for key, value in expected.items():
        if root.get(key) != value:
            raise ValueError("Unexpected AAB manifest field: " + key)
    sdk = root.find("uses-sdk")
    if sdk is None or sdk.get(ANDROID + "minSdkVersion") != "26" or sdk.get(ANDROID + "targetSdkVersion") != "36":
        raise ValueError("Unexpected AAB SDK range")
    for item in root.findall("uses-permission"):
        if item.get(ANDROID + "name") == "android.permission.REQUEST_INSTALL_PACKAGES":
            raise ValueError("Unexpected installation permission")
    app = root.find("application")
    if app is None or app.get(ANDROID + "usesCleartextTraffic") != "false":
        raise ValueError("Cleartext policy missing")
    report = {"package": expected["package"], "versionCode": int(version_code),
              "versionName": version_name, "minSdk": 26, "targetSdk": 36}
    with zipfile.ZipFile(aab) as bundle, zipfile.ZipFile(apk) as package:
        if bundle.testzip() or package.testzip():
            raise ValueError("Corrupt ZIP entry")
        libs = [n for n in bundle.namelist() if NATIVE.search(n)]
        apk_libs = [n for n in package.namelist() if NATIVE.search(n)]
        report["aab_native_libraries"] = libs
        report["apk_native_libraries"] = apk_libs
        if libs or apk_libs:
            if "PAGE_ALIGNMENT_16K" not in Path(config).read_text():
                raise ValueError("AAB native-library 16 KiB alignment not requested")
            with tempfile.TemporaryDirectory() as temp:
                for archive, names in [(bundle, libs), (package, apk_libs)]:
                    for name in names:
                        if NATIVE.search(name).group(1) not in ("arm64-v8a", "x86_64"):
                            continue
                        path = Path(temp) / "lib.so"
                        path.write_bytes(archive.read(name))
                        headers = subprocess.check_output(["readelf", "-lW", str(path)], text=True)
                        loads = [int(line.split()[-1], 16) for line in headers.splitlines()
                                 if line.strip().startswith("LOAD ")]
                        if not loads or min(loads) < 16384:
                            raise ValueError("Native ELF is not 16 KiB aligned: " + name)
            report["native_alignment"] = "checked"
        else:
            report["native_alignment"] = "not applicable: no packaged native libraries"
    return report

if __name__ == "__main__":
    output = check(*sys.argv[1:5], int(sys.argv[6]), sys.argv[7])
    Path(sys.argv[5]).write_text(json.dumps(output, indent=2) + "\n")
    print(json.dumps(output, indent=2))

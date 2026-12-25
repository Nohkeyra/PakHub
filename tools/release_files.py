"""Makes the files of a release: the APK, version.json for the app, and the notes for people.

Usage: python3 tools/release_files.py <apk> <folder>
"""
import hashlib
import json
import pathlib
import re
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent


def main():
    apk, folder = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    gradle = (ROOT / "app/build.gradle.kts").read_text()
    about = json.loads((ROOT / "release.json").read_text())
    version = {
        "versionCode": int(re.search(r"versionCode = (\d+)", gradle)[1]),
        "versionName": re.search(r'versionName = "([\d.]+)"', gradle)[1],
        "minVersionCode": about["minVersionCode"],
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "size": apk.stat().st_size,
        "notes": about["notes"],
    }
    if version["minVersionCode"] > version["versionCode"]:
        sys.exit("minVersionCode is newer than this version: nobody could use the app")
    folder.mkdir(parents=True, exist_ok=True)
    shutil.copy(apk, folder / "Wawasan-Order.apk")
    (folder / "version.json").write_text(json.dumps(version, ensure_ascii=False, indent=2) + "\n")
    lines = [f"- {line}" for line in about["notes"]["ms"]] + [""] + [f"- {line}" for line in about["notes"]["en"]]
    (folder / "notes.md").write_text("\n".join(lines) + "\n")


main()

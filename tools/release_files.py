"""Makes the files of a release: the APK, version.json for the app, and the notes for people.

Usage: python3 tools/release_files.py <apk> <folder> <versionCode> <versionName>
"""
import hashlib
import json
import pathlib
import re
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent


def main():
    if len(sys.argv) != 5:
        sys.exit("Usage: python3 tools/release_files.py <apk> <folder> <versionCode> <versionName>")
    apk, folder = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    try:
        version_code = int(sys.argv[3])
    except ValueError:
        sys.exit("versionCode must be a positive integer")
    version_name = sys.argv[4]
    if version_code <= 0 or not re.fullmatch(r"\d+\.\d+\.\d+", version_name):
        sys.exit("Invalid Android versionCode or versionName")
    about = json.loads((ROOT / "release.json").read_text())
    version = {
        "versionCode": version_code,
        "versionName": version_name,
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

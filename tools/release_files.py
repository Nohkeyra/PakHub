"""Makes the files of a release: the APK, version.json for the app, and the notes for people.

Usage: python3 tools/release_files.py <apk> <folder> <versionCode> <versionName> [version.json of the last release]

Notes are told once. Where release.json still says what it said for the last release, this one has none.
"""
import hashlib
import json
import pathlib
import re
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent


def main():
    if len(sys.argv) not in (5, 6):
        sys.exit("Usage: python3 tools/release_files.py <apk> <folder> <versionCode> <versionName> [last version.json]")
    apk, folder = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    try:
        version_code = int(sys.argv[3])
    except ValueError:
        sys.exit("versionCode must be a positive integer")
    version_name = sys.argv[4]
    if version_code <= 0 or not re.fullmatch(r"\d+\.\d+\.\d+", version_name):
        sys.exit("Invalid Android versionCode or versionName")
    about = json.loads((ROOT / "release.json").read_text())
    last = json.loads(pathlib.Path(sys.argv[5]).read_text()) if len(sys.argv) == 6 else {}
    told = last.get("written", last.get("notes"))
    notes = {language: [] for language in about["notes"]} if about["notes"] == told else about["notes"]
    version = {
        "versionCode": version_code,
        "versionName": version_name,
        "minVersionCode": about["minVersionCode"],
        "sha256": hashlib.sha256(apk.read_bytes()).hexdigest(),
        "size": apk.stat().st_size,
        "notes": notes,
        # What release.json said, for the next release to compare with. The app does not read it.
        "written": about["notes"],
    }
    if version["minVersionCode"] > version["versionCode"]:
        sys.exit("minVersionCode is newer than this version: nobody could use the app")
    folder.mkdir(parents=True, exist_ok=True)
    shutil.copy(apk, folder / "Wawasan-Order.apk")
    (folder / "version.json").write_text(json.dumps(version, ensure_ascii=False, indent=2) + "\n")
    lines = [f"- {line}" for line in notes["ms"]] + [""] + [f"- {line}" for line in notes["en"]]
    (folder / "notes.md").write_text("\n".join(lines) + "\n")


main()

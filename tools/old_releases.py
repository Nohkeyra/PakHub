"""Prints the APK releases to remove, one "id<TAB>tag" a line: all but the newest ten.

Usage: old_releases.py <pages of `gh api --paginate --slurp .../releases`> <id of the latest release>
Nothing is printed when the latest release is not among the newest ten, so it can never be removed.
"""
import json
import re
import sys

KEPT = 10
APK = "Wawasan-Order.apk"


def old_releases(pages, latest):
    apks = [
        release
        for page in pages
        for release in page
        if not release["draft"]
        and not release["prerelease"]
        and re.fullmatch(r"v\d+\.\d+\.\d+", release["tag_name"])
        and any(asset["name"] == APK for asset in release["assets"])
    ]
    apks.sort(key=lambda release: (release["published_at"], release["id"]), reverse=True)
    if latest not in [release["id"] for release in apks[:KEPT]]:
        return []
    return [release for release in apks[KEPT:] if not release.get("immutable")]


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as file:
        pages = json.load(file)
    for release in old_releases(pages, int(sys.argv[2])):
        print(f"{release['id']}\t{release['tag_name']}")

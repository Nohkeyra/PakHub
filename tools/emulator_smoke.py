"""Installs the APK on the running emulator, uses it as a guest and fails on any crash.

With --quick it only proves that the APK people install opens and reaches booking and sign-in without a crash
or a class that R8 left out. That is the gate of every release, so it keeps to steps a slow emulator does not miss.
The full run adds the dishes, the maps and the turned phone.

It never signs in and never sends an order: the app talks to the real server.
"""
import base64
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ElementTree

PACKAGE = "com.wawasan.hub"
PICTURES = "emulator-pictures"

# Without a graphics chip the emulator needs this long to draw a map.
SCENE_SECONDS = 25

def adb(*args, binary=False):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=120)
    return result.stdout if binary else result.stdout.decode(errors="replace")


def why():
    """What the phone says when a page cannot be read: the window in front and the newest errors."""
    print("FOCUS", " | ".join(line.strip() for line in adb("shell", "dumpsys", "window").splitlines() if "mCurrentFocus" in line))
    tree = nodes()
    kinds = {}
    for node in tree:
        kind = f'{node.get("package")} {node.get("class")} {node.get("resource-id")} {node.get("bounds")}'
        kinds[kind] = kinds.get(kind, 0) + 1
    print("TREE", len(tree), *list(kinds)[:30], sep="\n  ")
    print("BUSY", adb("shell", "top", "-b", "-n", "1", "-H", "-m", "12"))
    lines = adb("logcat", "-d").splitlines()
    wanted = re.compile(r"Scene3D|Filament|Choreographer|Skipped .* frames|Accessibility|UiAutomat|wawasan|FATAL| ANR|OutOfMemory", re.I)
    print("LOG", *[line for line in lines if wanted.search(line)][-60:], sep="\n  ", flush=True)


def nodes():
    for _ in range(5):
        dumped = subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], capture_output=True, timeout=120)
        message = (dumped.stdout + dumped.stderr).decode(errors="replace")
        text = adb("shell", "cat", "/sdcard/ui.xml") if "dumped" in message else ""
        if text.startswith("<?xml"):
            return list(ElementTree.fromstring(text).iter("node"))
        print("No screen tree:", message.strip()[:200], flush=True)
        time.sleep(1)
    return []


def middle(node):
    left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
    return (left + right) // 2, (top + bottom) // 2


def close_other_app(screen):
    """The emulator's own apps sometimes hang and their message covers ours. If ours hangs, that is a failure."""
    message = next((label for label in screen if label.endswith("isn't responding")), None)
    if message and "Close app" in screen:
        check_crash()
        print("CLOSED", message, flush=True)
        x, y = middle(screen["Close app"])
        adb("shell", "input", "tap", str(x), str(y))


def close_update_offer(screen):
    """A test build is older than the published one, so the app offers an update over its first page."""
    later = next((screen[label] for label in ("Nanti", "Later") if label in screen), None)
    if later is not None and any(label.startswith(("Version ", "Versi ")) for label in screen):
        x, y = middle(later)
        adb("shell", "input", "tap", str(x), str(y))


def find(pattern, wait=90):
    end = time.time() + wait
    while time.time() < end:
        screen = [(node.get("text") or node.get("content-desc") or "", node) for node in nodes()]
        for label, node in screen:
            if re.fullmatch(pattern, label):
                return middle(node)
        close_other_app(dict(screen))
        close_update_offer(dict(screen))
        time.sleep(1)
    picture("not-found")
    print("SEEN", [n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")])
    why()
    check_crash()
    sys.exit(f"Not on screen: {pattern}")


def tap(pattern):
    x, y = find(pattern)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)


def scroll_to(pattern, wait=90):
    """Swipes up until the label is on the screen. A test build is older than the published one, so the offer
    to update can lie over the page, also just after a turn; it has to go, or the swipes move the offer."""
    end = time.time() + wait
    while time.time() < end:
        screen = {node.get("text") or node.get("content-desc") or "": node for node in nodes()}
        if any(re.fullmatch(pattern, label) for label in screen):
            return
        close_other_app(screen)
        close_update_offer(screen)
        adb("shell", "input", "swipe", "1200", "900", "1200", "200", "300")
        time.sleep(1)
    find(pattern, wait=1)


def search(hint, word):
    """Types in a search field. A busy emulator can lose keys on their way to the app, so this looks at what arrived.
    That the app itself loses none is for `FastTypingTest`."""
    tap(hint)
    for _ in range(3):
        adb("shell", "input", "text", word)
        for _ in range(5):
            shown = [node.get("text") or "" for node in nodes() if node.get("class") == "android.widget.EditText"]
            if word in shown:
                # Without a keyboard on the screen, Back would leave the page.
                if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
                    adb("shell", "input", "keyevent", "BACK")
                time.sleep(1)
                return
            time.sleep(1)
        print("KEYS LOST", shown, flush=True)
        adb("shell", "input", "keyevent", "KEYCODE_MOVE_END")
        adb("shell", "input", "keyevent", *["KEYCODE_DEL"] * 20)
    picture("not-found")
    sys.exit(f"Could not type: {word}")


def picture(name):
    os.makedirs(PICTURES, exist_ok=True)
    data = adb("exec-out", "screencap", "-p", binary=True)
    with open(f"{PICTURES}/{name}.png", "wb") as file:
        file.write(data)
    print("PICTURE", name, len(data), flush=True)


def yellow_line(data, begin, width, height):
    """How yellow the line of steps at the top of the menu is. It stands higher on an image without a status bar."""
    column = (begin + (y * width + int(width * 0.12)) * 4 for y in range(int(height * 0.01), int(height * 0.095), 2))
    return max(data[at] - data[at + 2] for at in column)


def wait_for_parts(name, wait=90):
    """Food floats high above the card, and nothing of the menu is left: its yellow line at the top is gone."""
    start = time.time()
    while time.time() < start + wait:
        data = adb("exec-out", "screencap", binary=True)
        width, height = int.from_bytes(data[:4], "little"), int.from_bytes(data[4:8], "little")
        begin = len(data) - width * height * 4
        dots = [
            data[at:at + 3]
            for y in range(int(height * 0.08), int(height * 0.24), 12)
            for at in range(begin + (y * width + int(width * 0.3)) * 4, begin + (y * width + int(width * 0.7)) * 4, 12 * 4)
        ]
        if begin < 0 or not dots:  # A busy emulator sometimes hands over no picture at all.
            print("NO PICTURE", len(data), flush=True)
            time.sleep(1)
            continue
        strong = sum(max(dot) > 110 and max(dot) - min(dot) > 70 for dot in dots) / len(dots)
        if strong > 0.04 and yellow_line(data, begin, width, height) < 25:
            print("PARTS", name, round(time.time() - start), "s", round(strong, 2), flush=True)
            return
        time.sleep(1)
    picture("dish-not-apart")
    print(adb("logcat", "-d", "-s", "Scene3D"))
    sys.exit(f"The dish did not come apart: {name}")


def dropped_keys():
    """What Android itself says it threw away: it drops input that waited over ten seconds for a busy phone."""
    return [line for line in adb("logcat", "-d", "-s", "InputDispatcher").splitlines() if "Dropp" in line or "dropp" in line]


def close_dish(name, wait=25):
    """Back closes the card: the yellow line of the menu shows again.

    Once the card stayed. Back is pressed again only when Android says that it dropped the first; otherwise the app is at fault.
    """
    for _ in range(3):
        before = len(dropped_keys())
        adb("shell", "input", "keyevent", "BACK")
        start = time.time()
        while time.time() < start + wait:
            data = adb("exec-out", "screencap", binary=True)
            width, height = int.from_bytes(data[:4], "little"), int.from_bytes(data[4:8], "little")
            begin = len(data) - width * height * 4
            if yellow_line(data, begin, width, height) > 110:
                return
            time.sleep(1)
        dropped = dropped_keys()[before:]
        print("BACK DID NOT CLOSE", name, dropped, flush=True)
        if not dropped:
            break
    picture("dish-not-closed")
    print(adb("logcat", "-d", "-t", "300"))
    sys.exit(f"Back did not close the card: {name}")


def check_crash():
    log = adb("logcat", "-d", "-b", "crash")
    if PACKAGE in log:
        print(log[-6000:])
        sys.exit("The app crashed")
    if f"ANR in {PACKAGE}" in adb("logcat", "-d"):
        sys.exit("The app stopped responding")


def google_button():
    """Without an account nobody can sign in here, but Google's part of the app must at least start."""
    if "com.google.android.gms" not in adb("shell", "pm", "list", "packages"):
        print("NOT TESTED: Google sign-in, this image has no Google services", flush=True)
        return
    tap("Log masuk|Sign in")
    tap("Continue with Google|Teruskan dengan Google")
    time.sleep(6)
    picture("11-google")
    if "no provider dependencies found" in adb("logcat", "-d"):
        sys.exit("Google sign-in is missing from the APK")


def check_nothing_left_out():
    """R8 leaves unused code out of the APK. Code that it left out by mistake fails like this."""
    log = adb("logcat", "-d", f"--uid={app_uid()}")
    missing = re.findall(r".*(?:ClassNotFoundException|NoClassDefFoundError|NoSuchMethodE|NoSuchFieldE|AbstractMethodError).*", log)
    if missing:
        sys.exit("Left out of the APK by mistake:\n" + "\n".join(missing[:10]))


def app_uid():
    return re.search(r"uid:(\d+)", adb("shell", "pm", "list", "packages", "-U", PACKAGE)).group(1)


def order_preview():
    """The parts of a dish need a real graphics system, so they can only be seen here."""
    for _ in range(4):
        if any((n.get("text") or "") in ("Tengah hari", "Lunch") for n in nodes()):
            break
        adb("shell", "input", "swipe", "540", "1500", "540", "900", "400")
        time.sleep(1)
    tap("Tengah hari|Lunch")
    tap("Seterusnya: menu|Next: menu")
    search("Cari hidangan.*|Find a dish.*", "merah")
    # The picture of the dish grows into its card.
    x, y = find("Ayam Masak Merah")
    adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "900")
    find("Tambah dalam tempahan|Add to order")
    time.sleep(1)
    picture("12-dish")
    tap("Tutup|Close")
    dish_apart()
    for word, name in (("campur", "Nasi Campur"), ("asam", "Asam Pedas")):
        search("Cari hidangan.*|Find a dish.*", word)
        tap(name)
        tap("Padam carian|Clear search")
    # It opens on the newest dish, apart by itself; the small plate below leads to the other.
    tap("Pratonton tempahan|Order preview")
    wait_for_parts("Asam Pedas")
    time.sleep(8)
    picture("5-preview")
    check_crash()
    adb("shell", "input", "swipe", "200", "1200", "950", "1200", "300")
    time.sleep(1)
    picture("5-preview-moving")
    wait_for_parts("Nasi Campur")
    time.sleep(8)
    picture("5-preview-next")
    # Away and back again: the dish must return.
    adb("shell", "input", "keyevent", "HOME")
    time.sleep(2)
    adb("shell", "am", "start", "-W", "-n", f"{PACKAGE}/com.example.MainActivity")
    wait_for_parts("Nasi Campur")
    picture("5-preview-again")
    if "3D is not available" in adb("logcat", "-d", "-s", "Scene3D"):
        sys.exit("The preview did not come apart in 3D")
    check_crash()
    close_dish("Nasi Campur")


def dish_apart():
    """A dish that comes apart in 3D by itself, a while after its card opens."""
    # Again and again: the second of two once stayed whole.
    for number, (word, name) in enumerate([  # The menu that is open is lunch.
        ("asam", "Asam Pedas"),
        ("kambing", "Kari Kambing"),
        ("campur", "Nasi Campur"),
        ("merah", "Daging Masak Merah"),
    ]):
        tap("Padam carian|Clear search")
        search("Cari hidangan.*|Find a dish.*", word)
        x, y = find(name)
        adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "900")
        # Drawing the parts keeps an emulator without a graphics chip too busy to read the screen, so only pictures here.
        wait_for_parts(name)
        time.sleep(8)
        picture(f"16-dish-apart-{number}")
        if "3D is not available" in adb("logcat", "-d", "-s", "Scene3D"):
            print(adb("logcat", "-d", "-s", "Scene3D"))
            sys.exit("The dish did not come apart in 3D")
        check_crash()
        close_dish(name)
        find("Seterusnya: butiran|Next: details|Butiran|Details")
    tap("Padam carian|Clear search")
    print(adb("logcat", "-d", "-s", "Scene3D"))


def venue_map():
    """The map of the finished APK, where a guest can reach it: the step after the menu."""
    tap("Seterusnya: butiran|Next: details|Butiran|Details")
    for _ in range(6):
        if any((n.get("text") or "") in ("Pilih pada peta", "Choose on the map") for n in nodes()):
            break
        adb("shell", "input", "swipe", "540", "1500", "540", "1000", "400")
        time.sleep(1)
    picture("14-venue-form")
    tap("Pilih pada peta|Choose on the map")
    find("Hantar ke sini|Deliver here")
    time.sleep(SCENE_SECONDS)
    picture("14-venue-map")
    check_crash()
    # My location: the map goes to where the phone says it is, here the Putra Mosque.
    for permission in ("FINE", "COARSE"):
        adb("shell", "pm", "grant", PACKAGE, f"android.permission.ACCESS_{permission}_LOCATION")
    tap("Lokasi saya|My location")
    # The emulator is sometimes late with its first place, so the app gets to ask again.
    for attempt in range(3):
        for _ in range(4):
            adb("emu", "geo", "fix", "101.6893", "2.9360")
            time.sleep(2)
        retry = next((n for n in nodes() if (n.get("text") or "") in ("Cuba lagi", "Retry")), None)
        if retry is None:
            break
        if attempt == 2:
            sys.exit("My location was not found")
        # Not `tap`: the button can be gone by now, and that is the place arriving.
        x, y = middle(retry)
        adb("shell", "input", "tap", str(x), str(y))
    # The distances show that the list is about this place.
    find(r"\d+ m")
    time.sleep(SCENE_SECONDS)
    picture("14-venue-map-here")
    tap(r"\d+ m")
    time.sleep(SCENE_SECONDS)
    picture("14-venue-map-chosen")
    # A finger on the map: the list goes and the sign follows the middle.
    adb("shell", "input", "swipe", "300", "900", "420", "780", "600")
    find("Tunjuk senarai|Show the list")
    time.sleep(SCENE_SECONDS)
    picture("14-venue-map-large")
    check_crash()
    tap("Tunjuk senarai|Show the list")
    find("Dekat dengan awak|Near you|Berdekatan|Close by")
    time.sleep(5)  # The list is still sliding back in: a button on its way is missed.
    x, y = find("Hantar ke sini|Deliver here")
    print("DELIVER", x, y, [(n.get("text") or n.get("content-desc"), n.get("bounds")) for n in nodes() if n.get("text") or n.get("content-desc")], flush=True)
    adb("shell", "input", "tap", str(x), str(y))
    # The small map in the form has taken the place of the large one.
    find("Ubah pada peta|Change on the map")
    time.sleep(SCENE_SECONDS)
    picture("14-venue-form-chosen")
    check_crash()
    tap("Lokasi|Location")
    find("Majlis di mana\\?|Where is the event\\?")
    picture("14-venue-sheet")
    # Close the sheet, then go back to the menu.
    for _ in range(2):
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(1.5)


def rider_map(app, test):
    """The rider's map with made-up places, drawn by a test because it needs an account."""
    # The test APKs carry a key of their own, so the released app leaves first.
    subprocess.run(["adb", "uninstall", PACKAGE], capture_output=True)
    for apk in (app, test):
        print(adb("install", "-r", apk))
    # Uncompiled, the debug APK starts too slowly on an emulator without KVM and Android ends the test.
    subprocess.run(["adb", "shell", "cmd", "package", "compile", "-m", "speed", "-f", PACKAGE], timeout=600)
    answer = subprocess.run(
        ["adb", "shell", "am", "instrument", "-w", f"{PACKAGE}.test/androidx.test.runner.AndroidJUnitRunner"],
        capture_output=True, text=True, timeout=300,
    ).stdout
    print(answer)
    for theme in ("dark", "light"):
        data = adb("exec-out", "run-as", PACKAGE, "cat", f"files/map-{theme}.png", binary=True)
        with open(f"{PICTURES}/15-rider-map-{theme}.png", "wb") as file:
            file.write(data)
    if "OK (" not in answer:
        print(adb("logcat", "-d", "-b", "crash")[-6000:], adb("logcat", "-d", "-s", "Mbgl")[-3000:])
        sys.exit("The rider's map is not right")


def opener():
    """Opened by its icon, as people do. Android's picture and ours must lie on each other; the pictures show it."""
    by_icon = ["-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", f"{PACKAGE}/com.example.MainActivity"]
    adb("shell", "for i in 1 2 3 4 5 6 7 8; do screencap -p /sdcard/open$i.png; done & am start " + " ".join(by_icon) + "; wait")
    os.makedirs(PICTURES, exist_ok=True)
    for i in range(1, 9):
        data = adb("exec-out", "cat", f"/sdcard/open{i}.png", binary=True)
        with open(f"{PICTURES}/0-open-{i}.png", "wb") as file:
            file.write(data)


def main():
    quick = "--quick" in sys.argv
    install = subprocess.run(["adb", "install", "-r", sys.argv[1]], capture_output=True, text=True)
    print(install.stdout, install.stderr)
    if install.returncode:
        sys.exit("The APK could not be installed")
    # Every run starts as a new guest: the app keeps the booking of an earlier run.
    adb("shell", "pm", "clear", PACKAGE)
    # Other apps on a slow emulator may hang; their dialogs must not cover ours.
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    adb("logcat", "-c")
    opener()
    find("Lihat menu dan tempah|See the menu and book")
    time.sleep(3)
    picture("1-welcome")

    tap("Lihat menu dan tempah|See the menu and book")
    tap("Majlis katering|Private event")
    picture("2-booking")
    if quick:
        # A fresh guest again, instead of finding the way back.
        check_crash()
        adb("shell", "pm", "clear", PACKAGE)
        adb("shell", "am", "start", "-n", f"{PACKAGE}/com.example.MainActivity")
    else:
        order_preview()
        venue_map()
        # From the menu to the first step, then out of the booking.
        for _ in range(2):
            adb("shell", "input", "keyevent", "BACK")
            time.sleep(1.5)

    tap("Log masuk|Sign in")
    time.sleep(2)
    picture("3-sign-in")
    adb("shell", "input", "keyevent", "BACK")
    time.sleep(1.5)

    tap("Bantuan dan tetapan|Help and settings")
    for _ in range(12):
        if any(re.fullmatch("Diagnostik app|App diagnostics", n.get("text") or "") for n in nodes()):
            break
        adb("shell", "input", "swipe", "540", "1500", "540", "600", "300")
        time.sleep(1)
    picture("5-settings")
    tap("Diagnostik app|App diagnostics")
    tap("Jalankan diagnostik|Run diagnostics")
    find("Salin keputusan|Copy result")
    picture("6-guest-test")
    print("RESULT", [n.get("text") for n in nodes() if n.get("text")], flush=True)
    tap("Salin keputusan|Copy result")
    find("Disalin|Copied")
    picture("7-copied")
    for _ in range(2):
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(1.5)

    if not quick:
        # Turning the phone recreates the screen.
        adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
        adb("shell", "settings", "put", "system", "user_rotation", "1")
        time.sleep(3)
        scroll_to("Log masuk|Sign in")
        picture("4-sideways")
        adb("shell", "settings", "put", "system", "user_rotation", "0")
        time.sleep(2)

    # An order asked for by another app must not open anything without signing in.
    adb("shell", "am", "start", "-n", f"{PACKAGE}/com.example.MainActivity", "--es", "orderId", "nobody")
    time.sleep(2)
    find("Log masuk|Sign in")

    google_button()
    check_nothing_left_out()

    flags = adb("shell", "dumpsys", "package", PACKAGE)
    if "DEBUGGABLE" in flags.split("flags=[", 1)[-1].split("]", 1)[0]:
        sys.exit("The APK is open to debugging tools")
    check_crash()

    # The name under the icon, to see whether the launcher cuts it short.
    adb("shell", "input", "keyevent", "HOME")
    time.sleep(2)
    adb("shell", "input", "swipe", "540", "2000", "540", "600", "300")
    time.sleep(3)
    picture("9-app-name")
    if quick:
        print("QUICK: the dishes, the maps and the turned phone were not tested")
    elif len(sys.argv) == 4:
        rider_map(*sys.argv[2:4])
    else:
        print("NOT TESTED: the map of the rider, which needs the debug and test APKs")
    print("EMULATOR OK")


main()

"""Installs the APK on the running emulator, uses it as a guest and fails on any crash.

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

# Without a graphics chip the emulator needs this long to build the hall and draw it.
SCENE_SECONDS = 25

def adb(*args, binary=False):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=120)
    return result.stdout if binary else result.stdout.decode(errors="replace")


def nodes():
    for _ in range(5):
        message = adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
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


def find(pattern, wait=90):
    end = time.time() + wait
    while time.time() < end:
        screen = [(node.get("text") or node.get("content-desc") or "", node) for node in nodes()]
        for label, node in screen:
            if re.fullmatch(pattern, label):
                return middle(node)
        close_other_app(dict(screen))
        time.sleep(1)
    picture("not-found")
    print("SEEN", [n.get("text") or n.get("content-desc") for n in nodes() if n.get("text") or n.get("content-desc")])
    check_crash()
    sys.exit(f"Not on screen: {pattern}")


def tap(pattern):
    x, y = find(pattern)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1.5)


def search(hint, word):
    """Types in a search field. A busy emulator can lose keys on their way to the app, so this looks at what arrived.
    That the app itself loses none is for `FastTypingTest`."""
    tap(hint)
    for _ in range(3):
        adb("shell", "input", "text", word)
        for _ in range(5):
            shown = [node.get("text") or "" for node in nodes() if node.get("class") == "android.widget.EditText"]
            if word in shown:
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


def scene_shows():
    """The place of the 3D scene has bright things in it: a cloth, a carton, the hall. While it waits it is dark brown."""
    data = adb("exec-out", "screencap", binary=True)
    width, height = int.from_bytes(data[:4], "little"), int.from_bytes(data[4:8], "little")
    start = len(data) - width * height * 4
    seen = [
        sum(data[at:at + 3]) > 420
        for y in range(int(height * 0.6), int(height * 0.85), 24)
        for at in range(start + (y * width + int(width * 0.08)) * 4, start + (y * width + int(width * 0.92)) * 4, 24 * 4)
    ]
    return sum(seen) / len(seen) > 0.05


def wait_for_scene(name, wait=150):
    """That nothing crashed is not enough: the table was drawn once and stayed nearly clear.

    The emulator draws 3D without a graphics chip: one scene took 45 to 75 seconds there.
    """
    start = time.time()
    while time.time() < start + wait:
        if scene_shows():
            print("SCENE", name, round(time.time() - start), "s", flush=True)
            return
        time.sleep(1)
    picture(f"{name}-not-shown")
    sys.exit(f"The 3D scene is not visible: {name}")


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
        strong = sum(max(dot) > 110 and max(dot) - min(dot) > 70 for dot in dots) / len(dots)
        line = [begin + (y * width + int(width * 0.12)) * 4 for y in range(int(height * 0.07), int(height * 0.09), 2)]
        if strong > 0.04 and all(max(data[at:at + 3]) < 60 for at in line):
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
            if any(max(data[at:at + 3]) > 150 for at in
                   (begin + (y * width + int(width * 0.12)) * 4 for y in range(int(height * 0.07), int(height * 0.09), 2))):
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


def box_preview():
    """The kraft box needs a real graphics system, so it can only be seen here."""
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
    search("Cari hidangan.*|Find a dish.*", "merah")
    tap("Ayam Masak Merah")
    tap("Lihat dalam 3D|See it in 3D")
    find("Tutup kotak|Close the box")
    time.sleep(SCENE_SECONDS)
    picture("5-box-open")
    wait_for_scene("5-box-open")
    adb("shell", "input", "swipe", "300", "1500", "700", "1500", "300")
    time.sleep(5)
    picture("6-box-turned")
    tap("Tutup kotak|Close the box")
    time.sleep(12)
    picture("7-box-closed")
    # Away and back again: the carton must return.
    adb("shell", "input", "keyevent", "HOME")
    time.sleep(2)
    adb("shell", "am", "start", "-W", "-n", f"{PACKAGE}/com.example.MainActivity")
    time.sleep(4)
    picture("8-box-again")
    find("Buka kotak|Open the box")
    if "3D is not available" in adb("logcat", "-d", "-s", "Scene3D"):
        print(adb("logcat", "-d", "-s", "Scene3D"))
        sys.exit("The 3D box did not start")
    adb("shell", "input", "keyevent", "BACK")
    time.sleep(1.5)
    # A dish with gravy comes in a paper bowl.
    tap("Padam carian|Clear search")
    search("Cari hidangan.*|Find a dish.*", "kambing")
    tap("Kari Kambing")
    tap("Lihat dalam 3D|See it in 3D")
    find("Tutup mangkuk|Close the bowl")
    time.sleep(SCENE_SECONDS)
    picture("9-bowl-open")
    wait_for_scene("9-bowl-open")
    tap("Tutup mangkuk|Close the bowl")
    time.sleep(12)
    picture("10-bowl-closed")
    if "3D is not available" in adb("logcat", "-d", "-s", "Scene3D"):
        sys.exit("The 3D bowl did not start")
    # Two dishes: the whole order stands on one table in the hall.
    # Opened again and again, because the scene once failed to appear in two of four runs.
    for turn in range(4):
        tap("Semua|All")
        wait_for_scene(f"table {turn + 1}")
        if turn < 3:
            tap("Kari Kambing")
            wait_for_scene(f"bowl {turn + 1}")
    time.sleep(8)
    picture("13-table")
    wait_for_scene("13-table")
    if "3D is not available" in adb("logcat", "-d", "-s", "Scene3D"):
        sys.exit("The 3D table did not start")
    check_crash()
    adb("shell", "input", "keyevent", "BACK")
    time.sleep(1.5)


def dish_apart():
    """A dish that comes apart in 3D by itself, a while after its card opens."""
    # Again and again: the second of two once stayed whole.
    for number, (word, name) in enumerate([  # The menu that is open is lunch.
        ("asam", "Asam Pedas"),
        ("kambing", "Kari Kambing"),
        ("campur", "Nasi Campur"),
        ("asam", "Asam Pedas"),
    ]):
        tap("Padam carian|Clear search")
        search("Cari hidangan.*|Find a dish.*", word)
        x, y = find(name)
        adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), "900")
        # Drawing the parts keeps an emulator without a graphics chip too busy to read the screen, so only pictures here.
        wait_for_parts(name)
        time.sleep(8)
        picture(f"16-dish-apart-{number}")
        adb("shell", "input", "swipe", "300", "700", "520", "700", "300")
        picture(f"16-dish-turned-{number}")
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
    tap("Pilih pada peta|Choose on the map")
    find("Guna tempat ini|Use this place")
    time.sleep(SCENE_SECONDS)
    picture("14-venue-map")
    check_crash()
    # Close the map, then go back to the menu.
    for _ in range(2):
        adb("shell", "input", "keyevent", "BACK")
        time.sleep(1.5)


def rider_map(app, test):
    """The rider's map with made-up places, drawn by a test because it needs an account."""
    for apk in (app, test):
        print(adb("install", "-r", apk))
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
    print(subprocess.run(["adb", "install", "-r", sys.argv[1]], capture_output=True, text=True).stdout)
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
    box_preview()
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

    # Turning the phone recreates the screen.
    adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", "1")
    time.sleep(3)
    for _ in range(3):
        adb("shell", "input", "swipe", "1200", "900", "1200", "200", "300")
    time.sleep(1)
    picture("4-sideways")
    find("Log masuk|Sign in")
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
    rider_map(*sys.argv[2:4])
    print("EMULATOR OK")


main()

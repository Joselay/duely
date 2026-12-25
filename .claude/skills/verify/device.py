#!/usr/bin/env python3
import argparse
import calendar
import datetime
import glob
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

AVD = "duely-verify"
PORT = "5590"
SERIAL = f"emulator-{PORT}"
APP = "app.duely"
ROOT = subprocess.check_output(["git", "rev-parse", "--show-toplevel"], text=True, cwd=os.path.dirname(os.path.abspath(__file__))).strip()
SDK = os.environ.get("ANDROID_HOME") or "/opt/homebrew/share/android-commandlinetools"
ADB = f"{SDK}/platform-tools/adb"
OUT = "/tmp/duely-verify"
MONTHS = list(calendar.month_name)


def adb(*args, check=True, **kwargs):
    result = subprocess.run([ADB, "-s", SERIAL, *args], capture_output=True, **kwargs)
    if check and result.returncode:
        sys.exit(f"adb {' '.join(args)}\n{result.stdout.decode()}{result.stderr.decode()}")
    return result.stdout.decode(errors="replace")


def shell(command, **kwargs):
    return adb("shell", command, **kwargs)


def running():
    return shell("getprop sys.boot_completed", check=False).strip() == "1"


def settled():
    return "ssm.onCompletedEventUser-0" in adb("logcat", "-d", "-s", "SystemServerTimingAsync", check=False)


def boot(_):
    if not running():
        images = sorted(glob.glob(f"{SDK}/system-images/*/*/arm64-v8a"))
        if not images:
            sys.exit("no arm64 system image installed under " + SDK)
        package = ";".join(images[-1].split("/")[-4:])
        listed = subprocess.check_output([f"{SDK}/emulator/emulator", "-list-avds"], text=True).split()
        if AVD not in listed:
            manager = glob.glob(f"{SDK}/cmdline-tools/*/bin/avdmanager")[0]
            subprocess.run([manager, "create", "avd", "-n", AVD, "-k", package, "-d", "pixel_9"], input=b"no\n", check=True, capture_output=True)
        os.makedirs(OUT, exist_ok=True)
        subprocess.Popen(
            [f"{SDK}/emulator/emulator", "-avd", AVD, "-port", PORT, "-no-window", "-no-audio", "-no-boot-anim", "-no-snapshot"],
            stdout=open(f"{OUT}/emulator.log", "w"), stderr=subprocess.STDOUT, start_new_session=True,
        )
        deadline = time.time() + 180
        while not (running() and settled()):
            if time.time() > deadline:
                sys.exit(f"emulator did not boot, see {OUT}/emulator.log")
            time.sleep(1)
    shell("cmd time_detector set_auto_detection_enabled false")
    print(SERIAL, "ready")


def stop(_):
    adb("emu", "kill", check=False)
    deadline = time.time() + 30
    while SERIAL in subprocess.check_output([ADB, "devices"], text=True) and time.time() < deadline:
        time.sleep(1)
    manager = glob.glob(f"{SDK}/cmdline-tools/*/bin/avdmanager")[0]
    subprocess.run([manager, "delete", "avd", "-n", AVD], capture_output=True)
    print(AVD, "deleted")


def install(args):
    apk = f"{ROOT}/app/build/outputs/apk/{args.variant}/app-{args.variant}.apk"
    adb("uninstall", APP, check=False)
    adb("install", apk)
    shell(f"pm grant {APP} android.permission.POST_NOTIFICATIONS")
    print("installed", apk)


def seed(args):
    items = []
    for index, entry in enumerate(args.entries):
        name, cents, start, *cycle = entry.split(":")
        datetime.date.fromisoformat(start)
        items.append({"id": f"seed-{index}", "name": name, "brand": "CUSTOM", "cents": int(cents), "start": start, "cycle": (cycle or ["MONTHLY"])[0]})
    shell(f"am force-stop {APP}")
    shell(f"run-as {APP} sh -c 'rm -rf shared_prefs; mkdir -p files; cat > files/subscriptions.json'", input=json.dumps(items).encode())
    print("seeded", len(items))


def launch(args):
    shell(f"am force-stop {APP}")
    if args.at:
        when = datetime.datetime.fromisoformat(args.at)
        shell(f"cmd alarm set-timezone {args.zone}")
        utc = shell(f"TZ={args.zone} date -d '{when:%Y-%m-%d %H:%M:%S}' +%s").strip()
        shell(f"cmd alarm set-time {utc}000")
    adb("logcat", "-c")
    shell(f"am start -W -n {APP}/.MainActivity")
    time.sleep(1.5)
    print(shell("date").strip())
    ui(args)


def nodes():
    for _ in range(5):
        if "dumped" in shell("uiautomator dump /sdcard/ui.xml", check=False):
            break
        time.sleep(1)
    else:
        sys.exit("uiautomator could not dump the screen")
    found = []
    for node in ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml")).iter("node"):
        label = node.get("text") or node.get("content-desc")
        kind = node.get("class", "").split(".")[-1]
        if label or kind == "EditText":
            box = [int(value) for value in re.findall(r"\d+", node.get("bounds"))]
            found.append((label, kind, box))
    return found


def ui(_):
    for label, kind, (left, top, right, bottom) in nodes():
        print(f"{label or '<empty>'}  [{kind} {(left + right) // 2},{(top + bottom) // 2}]")


def tap(args):
    matches = [box for label, _, box in nodes() if label == args.label]
    if len(matches) <= args.index:
        sys.exit(f"{len(matches)} nodes labelled {args.label!r}")
    left, top, right, bottom = matches[args.index]
    shell(f"input tap {(left + right) // 2} {(top + bottom) // 2}")
    settle()


def day(args):
    label, box = next(((l, b) for l, _, b in nodes() if re.match(r"\w+ \d{4}, \d+ charges", l or "")), (None, None))
    if not label:
        sys.exit("calendar is not on screen")
    month, year = label.split(",")[0].split()
    offset, length = calendar.monthrange(int(year), MONTHS.index(month))
    if not 1 <= args.day <= length:
        sys.exit(f"{month} has {length} days")
    unit = int(re.findall(r"\d+", shell("wm density"))[-1]) / 160
    rows = max(5, -(-(offset + length) // 7))
    cell = offset + args.day - 1
    pitch = (box[2] - box[0] - 78 * unit) / 6
    x = round(box[0] + 39 * unit + pitch * (cell % 7))
    y = round(box[1] + ((103 + 37 * (cell // 7)) if rows > 5 else (107 + 44.5 * (cell // 7))) * unit)
    shell(f"input swipe {x} {y} {x} {y} 800" if args.long else f"input tap {x} {y}")
    settle()


def type_text(args):
    fields = [box for _, kind, box in nodes() if kind == "EditText"]
    left, top, right, bottom = fields[{"name": 0, "price": 1}[args.field]]
    shell(f"input tap {right - 5} {(top + bottom) // 2}")
    time.sleep(0.5)
    shell("input keyevent KEYCODE_MOVE_END " + "KEYCODE_DEL " * 40)
    shell("input text " + "'" + args.text.replace(" ", "%s") + "'")
    settle()


def settle():
    time.sleep(1.2)


def shot(args):
    os.makedirs(OUT, exist_ok=True)
    path = f"{OUT}/{args.name}.png"
    with open(path, "wb") as file:
        file.write(subprocess.check_output([ADB, "-s", SERIAL, "exec-out", "screencap", "-p"]))
    print(path)


def motion(args):
    shell(f"settings put global animator_duration_scale {args.scale}")


def state(_):
    print("stored:", shell(f"run-as {APP} cat files/subscriptions.json", check=False).strip())
    dump = shell("dumpsys notification --noredact")
    for block in dump.split("NotificationRecord(")[1:]:
        if f"pkg={APP} " in block:
            title = re.search(r"android\.title=String \((.*)\)", block)
            text = re.search(r"android\.text=String \((.*)\)", block)
            if title:
                print("notification:", title[1], "|", text[1] if text else "")
    alarm = re.search(rf"{APP}/\.ReminderReceiver\n\s+type=RTC_WAKEUP origWhen=(\S+ \S+)", shell("dumpsys alarm"))
    print("next alarm:", alarm[1] if alarm else "none")
    crash = adb("logcat", "-d", "-b", "crash")
    print("crash:", crash.strip() if APP in crash else "none")


parser = argparse.ArgumentParser()
commands = parser.add_subparsers(required=True)


def command(name, run, summary):
    sub = commands.add_parser(name, help=summary)
    sub.set_defaults(run=run)
    return sub


command("boot", boot, "create and start the headless emulator")
command("stop", stop, "shut the emulator down and delete it")
command("install", install, "clean-install a built APK").add_argument("variant", nargs="?", default="debug", choices=["debug", "release"])
command("seed", seed, "replace stored subscriptions and reset reminders (debug only)").add_argument("entries", nargs="*", metavar="NAME:CENTS:START[:YEARLY]")
start = command("launch", launch, "cold start the app, optionally at a given local time")
start.add_argument("--at", metavar="YYYY-MM-DDTHH:MM")
start.add_argument("--zone", default="UTC")
command("ui", ui, "list what is on screen")
press = command("tap", tap, "tap a node by its exact label")
press.add_argument("label")
press.add_argument("index", nargs="?", type=int, default=0)
cell = command("day", day, "tap a day of the month on the calendar")
cell.add_argument("day", type=int)
cell.add_argument("--long", action="store_true")
field = command("type", type_text, "replace the text of an edit sheet field")
field.add_argument("field", choices=["name", "price"])
field.add_argument("text")
command("shot", shot, "save a screenshot and print its path").add_argument("name")
command("motion", motion, "set the animation scale: 0 reduced, 1 normal, 10 slow").add_argument("scale", type=float)
command("state", state, "print stored data, reminders, next alarm and crashes")

options = parser.parse_args()
options.run(options)

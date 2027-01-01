#!/usr/bin/env python3
"""Take the proof screenshot: our keyboard on screen, video running behind it.

Dismisses the emulator's ANR dialogs, taps the real message field, and waits
until OUR input method is actually shown before capturing.
"""
import os, re, subprocess, sys, time

SHOTS = "shots"
IME = "juloo.keyboard2.video/juloo.keyboard2.Keyboard2"


def adb(*args, timeout=90):
    try:
        return subprocess.run(["adb"] + list(args), capture_output=True,
                              text=True, timeout=timeout).stdout or ""
    except Exception as e:
        return ""


def ui_xml():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", timeout=120)
    return adb("shell", "cat", "/sdcard/ui.xml")


def nodes(xml):
    for m in re.finditer(r"<node[^>]*>", xml):
        t = m.group(0)
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', t)
        txt = re.search(r'text="([^"]*)"', t)
        if not b:
            continue
        x1, y1, x2, y2 = map(int, b.groups())
        yield t, (txt.group(1) if txt else ""), ((x1 + x2) // 2, (y1 + y2) // 2), (x2 - x1, y2 - y1)


def dismiss_dialog():
    """Tap 'Wait' on an ANR dialog, or close it if it has no Wait button."""
    xml = ui_xml()
    if "responding" not in xml and "isn't" not in xml:
        return False
    for t, text, centre, size in nodes(xml):
        if text.strip().lower() in ("wait", "انتظار"):
            adb("shell", "input", "tap", str(centre[0]), str(centre[1]))
            print("dismissed a dialog: tapped %r" % text)
            time.sleep(3)
            return True
    adb("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS")
    adb("shell", "input", "keyevent", "4")
    print("dismissed a dialog with back")
    time.sleep(3)
    return True


def field_centre():
    for t, text, centre, size in nodes(ui_xml()):
        if "EditText" in t and size[0] > 50 and size[1] > 20:
            return centre
    return None


def ime_state():
    out = adb("shell", "dumpsys", "input_method")
    cur = re.search(r"mCurMethodId=(\S+)", out)
    shown = re.search(r"mInputShown=(\w+)", out)
    return (cur.group(1) if cur else "?"), (shown.group(1) if shown else "?")


def focus():
    out = adb("shell", "dumpsys", "window")
    m = re.search(r"mCurrentFocus=(\S+)", out)
    return m.group(1) if m else "?"


def main():
    os.makedirs(SHOTS, exist_ok=True)
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    adb("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS")
    adb("shell", "am", "start", "-a", "android.intent.action.SENDTO", "-d", "sms:10086")
    time.sleep(5)

    shown = 0
    for i in range(1, 13):
        dismiss_dialog()
        xy = field_centre()
        if xy:
            adb("shell", "input", "tap", str(xy[0]), str(xy[1]))
        else:
            adb("shell", "input", "tap", "540", "2230")
        time.sleep(4)
        cur, sh = ime_state()
        print("try %d: field=%s ime=%s shown=%s focus=%s" % (i, xy, cur, sh, focus()))
        if cur.startswith("juloo.keyboard2.video") and sh == "true":
            shown = 1
            break
        adb("shell", "ime", "enable", IME)
        adb("shell", "ime", "set", IME)
        adb("shell", "settings", "put", "secure", "default_input_method", IME)

    adb("exec-out", "screencap", "-p")  # warm up
    time.sleep(8)
    cur, sh = ime_state()
    with open(os.path.join(SHOTS, "ime-before-shot.txt"), "w") as f:
        f.write("mCurMethodId=%s\nmInputShown=%s\nSHOWN=%d\n" % (cur, sh, shown))
    png = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True)
    open(os.path.join(SHOTS, "video-on.png"), "wb").write(png.stdout)
    open(os.path.join(SHOTS, "ime-state.txt"), "w").write(adb("shell", "dumpsys", "input_method"))
    subprocess.run("adb logcat -d > %s/logcat.txt 2>&1" % SHOTS, shell=True, timeout=300)
    print(open(os.path.join(SHOTS, "ime-before-shot.txt")).read())
    return 0 if shown else 1


if __name__ == "__main__":
    sys.exit(main())

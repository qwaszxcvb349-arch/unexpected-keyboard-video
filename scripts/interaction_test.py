#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Interaction test for the Zakhraf keyboard, driven by adb taps on an emulator.

Every check is a real touch: tap, long press, swipe. The result of a check is
what the text field actually received (read back through uiautomator), so the
report describes behaviour, not intent.

Writes shots-interaction/report.tsv and prints a summary.
"""
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

OUT = os.environ.get("QA_OUT", "shots")
os.makedirs(OUT, exist_ok=True)
REC = []
SHOTS = []
SETTLE = float(os.environ.get("SETTLE", "0.5"))
LONG = float(os.environ.get("LONGPRESS", "1.2"))
PHASE = sys.argv[1] if len(sys.argv) > 1 else "full"
W = H = 0
GEO = {}
FIELD = [None]


def log(*a):
    print(*a, flush=True)


def sh(cmd, t=150):
    try:
        p = subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=t)
        return (p.stdout or "") + (p.stderr or "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def adb(args, t=150):
    return sh("adb " + args, t)


def screencap(name):
    path = os.path.join(OUT, name)
    try:
        with open(path, "wb") as f:
            subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, timeout=120)
        SHOTS.append(name)
    except Exception as e:
        log("screencap failed", name, e)
    return path


def parse(x):
    try:
        root = ET.fromstring(x.strip())
    except Exception:
        return []
    out = []
    for n in root.iter("node"):
        a = n.attrib
        b = re.findall(r"-?\d+", a.get("bounds", ""))
        out.append({
            "text": a.get("text", ""), "desc": a.get("content-desc", ""),
            "cls": a.get("class", ""), "rid": a.get("resource-id", ""),
            "bounds": tuple(map(int, b)) if len(b) == 4 else None,
            "clickable": a.get("clickable") == "true",
            "focused": a.get("focused") == "true",
            "pkg": a.get("package", ""),
            "checked": a.get("checked") == "true",
            "editable": a.get("editable") == "true",
            "focusable": a.get("focusable") == "true",
        })
    return out


def ui_nodes(tag=""):
    raw = ""
    for _ in range(4):
        adb("shell uiautomator dump /sdcard/ui.xml", 60)
        raw = adb("shell cat /sdcard/ui.xml", 60)
        if "<?xml" in raw[:40]:
            break
        time.sleep(0.5)
    if tag:
        try:
            open(os.path.join(OUT, "ui-%s.xml" % tag), "w").write(raw[:300000])
        except Exception:
            pass
    if "<?xml" not in raw[:40]:
        log("uiautomator dump failed:", raw[:200])
        return []
    return parse(raw)


def dismiss_dialogs(tag="dlg"):
    """Close an ANR or a system dialog that would block the whole test."""
    for _ in range(3):
        ns = ui_nodes(tag)
        hit = False
        for n in ns:
            t = (n["text"] or "").strip()
            if t in ("Wait", "انتظار", "انتظر", "Wait "):
                b = n["bounds"]
                if b:
                    log("dismissing dialog:", t)
                    tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
                    hit = True
                    time.sleep(1.5)
                    break
        if not hit:
            for n in ns:
                if "isn't responding" in (n["text"] or "") or "لا يستجيب" in (n["text"] or ""):
                    log("ANR dialog seen, sending BACK")
                    adb("shell input keyevent 4")
                    time.sleep(1.5)
                    hit = True
                    break
        if not hit:
            return
    return


def field_node(tag=""):
    nodes = ui_nodes(tag)
    best = None
    for n in nodes:
        if not n["bounds"]:
            continue
        b = n["bounds"]
        area = (b[2] - b[0]) * (b[3] - b[1])
        cls = n["cls"].lower()
        score = 0
        if "edittext" in cls:
            score += 10
        elif "edit" in cls:
            score += 6
        if n.get("editable"):
            score += 10
        if n["focused"]:
            score += 4
        if score == 0:
            continue
        key = (score, area)
        if best is None or key > best[0]:
            best = (key, n)
    return None if best is None else best[1]


def field_text():
    n = field_node()
    if n is None:
        time.sleep(0.4)
        n = field_node()
    return None if n is None else n["text"]


def reset_keyboard():
    """Close any panel and put the plain keyboard back with the field focused."""
    adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
    time.sleep(1.2)
    if FIELD[0]:
        b = FIELD[0]
        tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
        time.sleep(1.5)


def delta(before, after):
    if before is None or after is None:
        return "?"
    if before == after:
        return ""
    if after.startswith(before):
        return after[len(before):]
    if before.startswith(after):
        return "[-" + before[len(after):] + "]"
    i = 0
    while i < min(len(before), len(after)) and before[i] == after[i]:
        i += 1
    j = 0
    while (j < min(len(before), len(after)) - i
           and before[-1 - j] == after[-1 - j]):
        j += 1
    rem = before[i:len(before) - j] if j else before[i:]
    add = after[i:len(after) - j] if j else after[i:]
    return ("[-%s]" % rem if rem else "") + ("+" + add if add else "")


def tap(x, y):
    adb("shell input tap %d %d" % (int(x), int(y)))


def swipe(x1, y1, x2, y2, ms=240):
    adb("shell input swipe %d %d %d %d %d" % (int(x1), int(y1), int(x2), int(y2), int(ms)))


def hold(x, y, secs=None):
    """A real long press: one swipe of 1px held for the whole duration."""
    s = LONG if secs is None else secs
    adb("shell input swipe %d %d %d %d %d" % (int(x), int(y), int(x), int(y), int(s * 1000)))
    time.sleep(0.3)


def rec(area, element, expected, actual, severity, evidence=""):
    REC.append({"area": area, "element": element, "expected": expected,
                "actual": actual, "severity": severity, "evidence": evidence})
    log("REC\t%s\t%s\t%s\t%s\t%s\t%s" % (area, element, expected, actual, severity, evidence))


def check(area, element, action, expected, sev="متوسط", settle=None, note=""):
    """Run [action], read the field before/after, record what it produced."""
    global SETTLE
    before = field_text()
    if before is None:
        reset_keyboard()
        before = field_text()
    t0 = time.time()
    action()
    time.sleep(SETTLE if settle is None else settle)
    after = field_text()
    if after is None:
        time.sleep(0.6)
        after = field_text()
    dt = (time.time() - t0) * 1000
    d = delta(before, after)
    shown = d if d != "" else "(لا شيء)"
    if expected is None:
        s = "-"
    elif d == expected:
        s = "سليم"
    else:
        s = sev
    rec(area, element, expected, shown, s, "%s %dms" % (note, dt))
    return d


# ---------------------------------------------------------------- geometry

def ime_frame():
    out = adb("shell dumpsys window windows", 60)
    try:
        open(os.path.join(OUT, "dumpsys-window.txt"), "w").write(out)
    except Exception:
        pass
    for block in re.split(r"\n\s*Window #", out):
        if "InputMethod" not in block[:200]:
            continue
        m = re.search(r"frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block)
        if not m:
            continue
        l, t, r, b = map(int, m.groups())
        top = t
        ins = re.search(r"mGivenContentInsets=\[(\d+),(\d+)\]", block)
        if ins and int(ins.group(2)) > 0:
            top = max(top, b - int(ins.group(2)))
        touch = re.search(r"touchable region=SkRegion\(\((-?\d+),(-?\d+),(-?\d+),(-?\d+)\)\)", block)
        if touch:
            top = max(top, int(touch.group(2)))
        return (l, top, r, b)
    return None


def ime_state():
    out = adb("shell dumpsys input_method", 60)
    m = re.search(r"mInputShown=(\w+)", out)
    n = re.search(r"mCurMethodId=(\S+)", out)
    return (n.group(1) if n else "?", m.group(1) if m else "?")


def char_of(d):
    if d and d.startswith("+"):
        d = d[1:]
    return d


def vscan(x, y_start, y_end, step):
    """Tap along a column; stop once the rows have ended (the toolbar)."""
    pts = []
    y = y_start
    started = False
    empties = 0
    while (step > 0 and y <= y_end) or (step < 0 and y >= y_end):
        d = check("geom", "scan y=%d" % y, lambda yy=y: tap(x, yy), None, settle=0.35)
        ch = char_of(d)
        pts.append((y, ch))
        if ch == "?":
            break
        if ch:
            started = True
            empties = 0
        elif started:
            empties += 1
            if empties >= 2:
                break
        if started and len([1 for (yy, cc) in pts if cc and cc != "?"]) >= 5:
            break
        y += step
    return pts


def bands(points):
    """Collapse [(pos, char)] into [(char, p0, p1)] runs."""
    out = []
    for pos, ch in points:
        if out and out[-1][0] == ch:
            out[-1] = (ch, out[-1][1], pos)
        else:
            out.append((ch, pos, pos))
    return out


def hscan(y, x_start, x_end, step):
    pts = []
    x = x_start
    while x <= x_end:
        d = check("geom", "scan x=%d" % x, lambda xx=x: tap(xx, y), None, settle=0.3)
        pts.append((x, char_of(d)))
        x += step
    return pts


# ---------------------------------------------------------------- sections

def setup():
    global W, H
    m = re.search(r"(\d+)x(\d+)", adb("shell wm size"))
    if m:
        W, H = int(m.group(1)), int(m.group(2))
    log("screen %dx%d" % (W, H))
    log(adb("shell pm list packages | grep keyboard2"))
    ime_id = "juloo.keyboard2.video/juloo.keyboard2.Keyboard2"
    time.sleep(8)
    for i in range(8):
        listed = ime_id in adb("shell ime list -a -s")
        log("ime listed=%s (%d)" % (listed, i))
        if listed:
            adb("shell ime enable %s" % ime_id)
            adb("shell ime set %s" % ime_id)
        adb("shell settings put secure default_input_method %s" % ime_id)
        adb("shell settings put secure show_ime_with_hard_keyboard 1")
        cur = ime_state()[0]
        log("current ime:", cur)
        if ime_id in cur:
            break
        time.sleep(3)
    log("ime list:", adb("shell ime list -a -s"))
    apps = [
        ("sms", "shell am start -a android.intent.action.SENDTO -d sms:10000"),
        ("contacts", "shell am start -a android.intent.action.INSERT -t vnd.android.cursor.dir/contact -e phone 01000000000"),
        ("settings", "shell am start -a android.settings.SETTINGS"),
        ("chrome", "shell am start -a android.intent.action.VIEW -d https://example.com"),
    ]
    adb("shell input keyevent 3")
    time.sleep(2)
    dismiss_dialogs("boot")
    for name, cmd in apps:
        adb(cmd)
        n = None
        for i in range(8):
            time.sleep(3)
            dismiss_dialogs("dlg-%s-%d" % (name, i))
            n = field_node("setup-%s-%d" % (name, i))
            if n is not None:
                break
        if n is None:
            log("no field in", name)
            continue
        b = n["bounds"]
        FIELD[0] = b
        log("field in %s: %s %s %s" % (name, n["cls"], n["rid"], b))
        tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
        time.sleep(3)
        st = ime_state()
        log("ime state", st)
        if st[1] != "true":
            tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
            time.sleep(3)
            st = ime_state()
            log("ime state 2", st)
        if st[1] == "true" and "juloo.keyboard2.video" in st[0]:
            return True
        if st[1] == "true":
            log("wrong IME showing:", st[0])
            adb("shell ime set juloo.keyboard2.video/juloo.keyboard2.Keyboard2")
            adb("shell settings put secure default_input_method juloo.keyboard2.video/juloo.keyboard2.Keyboard2")
            time.sleep(3)
            tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
            time.sleep(3)
            st = ime_state()
            log("ime state 3", st)
            if st[1] == "true" and "juloo.keyboard2.video" in st[0]:
                return True
        log("keyboard did not show in", name)
    rec("setup", "حقل كتابة + كيبورد", "يفتحوا", "فشل", "خطير", "شوف ui-setup-*.xml")
    return False


def vscan_down(x, y_start, y_end, step, want=4):
    """Tap downwards from just under the toolbar, stop after [want] key bands."""
    pts = []
    y = y_start
    seen = []
    while y <= y_end:
        d = check("geom", "scan y=%d" % y, lambda yy=y: tap(x, yy), None, settle=0.3)
        ch = char_of(d)
        pts.append((y, ch))
        if ch and ch != "?" and (not seen or seen[-1] != ch):
            seen.append(ch)
            if len(seen) >= want:
                break
        y += step
    return pts


def geometry():
    frame = ime_frame()
    log("ime frame", frame)
    if frame is None:
        rec("geometry", "إطار الكيبورد", "يظهر", "مش لاقيه", "خطير", "dumpsys")
        return False
    top, bottom = frame[1], frame[3]
    x = int(W * 0.60)
    # Start below the toolbar and walk down: the toolbar is never tapped, so no
    # panel can open in the middle of the measurement.
    reset_keyboard()
    time.sleep(0.5)
    y0 = min(bottom - 12, top + 150)
    pts = vscan_down(x, y0, bottom - 40, 22, 99)
    bb = bands(pts)
    log("row bands", bb)
    real = [b for b in bb if b[0] and b[0] != "?" and "[" not in b[0]]
    if len(real) < 4:
        rec("geometry", "صفوف الحروف", "٤ صفوف", " | ".join(str(b[0]) for b in bb)[:80], "خطير", "مسح رأسي")
        return False
    row1, row2, row3, bottom_band = real[0], real[1], real[2], real[3]
    GEO.update({
        "row1_y": (row1[1] + row1[2]) // 2,
        "row2_y": (row2[1] + row2[2]) // 2,
        "row3_y": (row3[1] + row3[2]) // 2,
        "bottom_y": (bottom_band[1] + bottom_band[2]) // 2,
        "row1_h": row1[2] - row1[1],
        "bottom_h": bottom_band[2] - bottom_band[1],
        "toolbar_y": max(top + 14, row1[1] - 70),
        "top": top, "bottom": bottom,
        "rows": [(b[0], b[1], b[2]) for b in bb],
    })
    log("geometry", json.dumps(GEO, ensure_ascii=False))
    reset_keyboard()
    if field_text() is None:
        log("field unreadable before the column scan")
    hp = hscan(GEO["row1_y"], 8, W - 8, 18)
    cols = [b for b in bands(hp) if b[0] and b[0] != "?"]
    GEO["cols"] = [(c, min(a, b), max(a, b)) for (c, a, b) in cols]
    log("col bands", GEO["cols"])
    if len(GEO["cols"]) < 9:
        rec("geometry", "أعمدة الصف الأول", "١١ مفتاح", "%d" % len(GEO["cols"]), "خطير", "مسح أفقي")
        return False
    bp = hscan(GEO["bottom_y"], int(W * 0.50), W - 8, 18)
    GEO["bottom_cols"] = [(c, min(a, b), max(a, b)) for (c, a, b) in bands(bp) if c and c != "?"]
    log("bottom col bands", GEO["bottom_cols"])
    return True


LAYOUT = [
    ["ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"],
    ["ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط"],
    ["ذ", "ع", "ف", "ر", "ى", "ة", "و", "ز", "ظ", "د"],
]
LP = [
    ["١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٪", "٠"],
    ["٪", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩", "٪"],
    ["٠", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩"],
]


def col_x(i):
    cols = GEO["cols"]
    if i >= len(cols):
        i = len(cols) - 1
    return (cols[i][1] + cols[i][2]) // 2


def letters():
    reset_keyboard()
    ys = [GEO["row1_y"], GEO["row2_y"], GEO["row3_y"]]
    for r, row in enumerate(LAYOUT):
        for c, ch in enumerate(row):
            x, y = col_x(c), ys[r]
            d = check("حروف", "%s (صف %d عمود %d)" % (ch, r + 1, c + 1),
                      lambda: tap(x, y), ch, "خطير")
            if d != ch:
                screencap("letter-%d-%d.png" % (r + 1, c + 1))


def longpresses():
    reset_keyboard()
    ys = [GEO["row1_y"], GEO["row2_y"], GEO["row3_y"]]
    for r, row in enumerate(LAYOUT):
        for c, ch in enumerate(row):
            x, y = col_x(c), ys[r]
            exp = LP[r][c]
            d = check("ضغطة طويلة", "%s" % ch, lambda: hold(x, y), exp, "متوسط")


def longpress_drag():
    """Long press, then drag sideways before releasing (popup selection)."""
    ys = [GEO["row1_y"], GEO["row2_y"], GEO["row3_y"]]
    for (r, c, ch, alt) in [(0, 0, "ض", "١"), (0, 6, "ع", "٧"), (1, 4, "ل", "٥")]:
        x, y = col_x(c), ys[r]

        def act(xx=x, yy=y):
            adb("shell input swipe %d %d %d %d 1400" % (int(xx), int(yy), int(xx) + 90, int(yy)))

        d = check("مطول + سحب", "%s (البديل %s)" % (ch, alt), act, alt, "متوسط", settle=1.0)


def swipes():
    reset_keyboard()
    ys = [GEO["row1_y"], GEO["row2_y"], GEO["row3_y"]]
    for (r, c, ch) in [(0, 0, "ض"), (0, 5, "غ"), (1, 5, "ا"), (2, 6, "و")]:
        x, y = col_x(c), ys[r]
        check("سحب لأعلى", "%s" % ch, lambda: swipe(x, y, x, y - 60, 260),
              LP[r][c], "متوسط")
    for (r, c, ch) in [(0, 3, "ق"), (1, 2, "ي"), (2, 4, "ى")]:
        x, y = col_x(c), ys[r]
        check("سحب لليسار", "%s" % ch, lambda: swipe(x, y, x - 60, y, 260), "", "منخفض")
        check("سحب لليمين", "%s" % ch, lambda: swipe(x, y, x + 60, y, 260), "", "منخفض")
        check("سحب لأسفل", "%s" % ch, lambda: swipe(x, y, x, y + 60, 260), "", "منخفض")


def edges():
    reset_keyboard()
    y = GEO["row1_y"]
    for c in (0, 5, 10):
        if c >= len(GEO["cols"]):
            continue
        ch, x0, x1 = GEO["cols"][c]
        for label, x in (("طرف شمال", x0 + 3), ("طرف يمين", x1 - 3)):
            check("أطراف المفتاح", "%s %s" % (ch, label), lambda xx=x: tap(xx, y), ch, "خطير")
        for label, yy in (("طرف فوق", y - max(4, GEO["row1_h"] // 2 - 4)),
                          ("طرف تحت", y + max(4, GEO["row1_h"] // 2 - 4))):
            check("أطراف المفتاح", "%s %s" % (ch, label), lambda yyy=yy: tap(x0 + (x1 - x0) // 2, yyy), ch, "خطير")
    # Between two neighbouring keys.
    for i in range(1, min(6, len(GEO["cols"]))):
        x = (GEO["cols"][i - 1][2] + GEO["cols"][i][1]) // 2
        left, right = GEO["cols"][i - 1][0], GEO["cols"][i][0]
        d = check("بين المفاتيح", "بين %s و %s" % (left, right), lambda xx=x: tap(xx, y), None, "متوسط")
        if d not in (left, right):
            rec("بين المفاتيح", "بين %s و %s" % (left, right), "حرف واحد من الاتنين",
                d if d else "(لا شيء)", "خطير", "ضغطة ضاعت")


def space_backspace():
    reset_keyboard()
    y = GEO["bottom_y"]
    bc = GEO["bottom_cols"]
    # The wide cell is the space bar.
    space = max(bc, key=lambda t: t[2] - t[1])
    sx = (space[1] + space[2]) // 2
    check("المسافة", "ضغطة", lambda: tap(sx, y), " ", "خطير")
    # Cursor move: seed 4 letters, swipe left on space, then type one letter.
    adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text 'ابجد' > /dev/null")
    time.sleep(0.6)
    check("المسافة", "سحب شمال (تحريك المؤشر)", lambda: swipe(sx, y, sx - 80, y, 300), None, "متوسط")
    d = check("المسافة", "الحرف بعد تحريك المؤشر", lambda: tap(col_x(4), GEO["row1_y"]), None, "متوسط")
    rec("المسافة", "نتيجة تحريك المؤشر", "الحرف يتحرك جوه النص", d, "متوسط", "لو ظهر في الآخر يبقى المؤشر مأتحركش")
    check("المسافة", "ضغطة مطولة", lambda: hold(sx, y), None, "منخفض")
    # Backspace
    adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text '12345' > /dev/null")
    time.sleep(0.6)
    bs = bc[-1]
    bx, by = (bs[1] + bs[2]) // 2, y
    if bs[0] not in ("⌫", ""):
        # last cell might be enter; backspace sits at the end of row 3
        r3 = GEO["cols"][-1] if GEO["cols"] else None
        bx = min(W - 40, (r3[2] + W - 8) // 2) if r3 else W - 60
        by = GEO["row3_y"]
    check("المسح", "ضغطة", lambda: tap(bx, by), "[-1]", "خطير")
    adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text '1234567890' > /dev/null")
    time.sleep(0.6)
    d = check("المسح", "ضغطة مطولة", lambda: hold(bx, by, 1.8), None, "متوسط", settle=1.2)
    rec("المسح", "عدد الحروف الممسوحة بالضغط المطول", "أكتر من حرف",
        d, "متوسط" if d in ("[-1]", "") else "سليم")
    adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel type --es text 'كلمة تانية' > /dev/null")
    time.sleep(0.6)
    check("المسح", "سحب شمال (مسح كلمة)", lambda: swipe(bx, by, bx - 80, by, 300), None, "منخفض")


def special_keys():
    """Identify the bottom-row keys by what they produced, not by position."""
    y = GEO["bottom_y"]
    bc = GEO["bottom_cols"]
    log("bottom cells", bc)
    if not bc:
        rec("مفاتيح", "الصف السفلي", "يتقرأ", "فاضي", "خطير", "")
        return
    space = None
    enter = None
    comma = None
    period = None
    others = []
    for c in bc:
        ch = c[0]
        if ch.strip() == "" and ch != "":
            space = c
        elif ch in (",", "،"):
            comma = c
        elif ch == ".":
            period = c
        elif "\n" in ch:
            enter = c
        else:
            others.append(c)
    if enter is None:
        enter = bc[-1]
    # The empty cells keep the layout order: shift, 123+, tashkeel, emoji, globe.
    names = ["شفت", "123+", "التشكيل", "الإيموجي", "الكورة"]
    for i, c in enumerate(others[:5]):
        nm = names[i] if i < len(names) else "زر %d" % i
        if nm == "123+":
            GEO["key_123"] = ((c[1] + c[2]) // 2, y)
        check("مفاتيح", nm, lambda cc=c: tap((cc[1] + cc[2]) // 2, y), None, "متوسط")
        shot = "bottom-%d.png" % i
        screencap(shot)
        nodes = ui_nodes()
        txt = " | ".join((n["text"] or n["desc"]) for n in nodes if (n["text"] or n["desc"]))[:120]
        rec("مفاتيح", "نتيجة %s" % nm, "يفتح/يغيّر", txt or "(مفيش تغيير)", "-", shot)
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
        time.sleep(1)
        reset_keyboard()
    if comma is not None:
        check("مفاتيح", "الفاصلة", lambda: tap((comma[1] + comma[2]) // 2, y), None, "متوسط")
    if period is not None:
        check("مفاتيح", "النقطة", lambda: tap((period[1] + period[2]) // 2, y), None, "متوسط")
    check("مفاتيح", "الإنتر", lambda: tap((enter[1] + enter[2]) // 2, y), "\n", "متوسط")


def number_row_test():
    """The numeric layer must type ٠-٩, not 0-9."""
    k = GEO.get("key_123")
    if not k:
        rec("مفاتيح", "صف الأرقام", "١٢٣ عربية", "مالقيتش مفتاح 123+", "خطير", "")
        return
    reset_keyboard()
    tap(k[0], k[1])
    time.sleep(1.2)
    screencap("number-row.png")
    for i in (1, 4, 8):
        d = check("مفاتيح", "رقم من صف ١٢٣ (عمود %d)" % (i + 1),
                  lambda ii=i: tap(col_x(ii), GEO["row1_y"]), None, "خطير")
        digits = [c for c in d if "\u0660" <= c <= "\u0669" or c.isdigit()]
        if digits:
            ok = all("\u0660" <= c <= "\u0669" for c in digits)
            rec("مفاتيح", "شكل الرقم المكتوب", "عربي ٠-٩",
                "عربي" if ok else "إنجليزي: " + "".join(digits),
                "سليم" if ok else "خطير", "number-row.png")
    reset_keyboard()


def toolbar():
    reset_keyboard()
    y = GEO["toolbar_y"]
    names = ["ع (عربي)", "En (إنجليزي)", "كورة", "ملصقات", "ترجمة a→ي", "زخرفة", "إيموجي", "المربع (كل الأدوات)", "الإعدادات"]
    for i, name in enumerate(names):
        x = int(W - (i + 0.5) * W / 9.0)
        before = ime_state()
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
        time.sleep(0.8)
        before_shot = os.path.join(OUT, "toolbar-%d-before.png" % i)
        with open(before_shot, "wb") as f:
            subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, timeout=120)
        tap(x, y)
        time.sleep(1.8)
        shot = "toolbar-%d.png" % i
        screencap(shot)
        changed = open(before_shot, "rb").read() != open(os.path.join(OUT, shot), "rb").read()
        rec("شريط الأدوات", name, "يفتح حاجة",
            "اتغيرت الشاشة (فتح حاجة)" if changed else "مفيش أي تغيير على الشاشة",
            "سليم" if changed else "متوسط", shot)
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
        time.sleep(0.8)


def fresh_field():
    """Restart the composer so the suggestions are measured on an empty field."""
    adb("shell am force-stop com.google.android.apps.messaging")
    time.sleep(1.5)
    adb("shell am start -a android.intent.action.SENDTO -d sms:10000")
    time.sleep(5)
    dismiss_dialogs("fresh")
    n = field_node("fresh")
    if n is None or n["bounds"] is None:
        log("fresh field: no EditText")
        return False
    b = n["bounds"]
    FIELD[0] = b
    tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
    time.sleep(2.5)
    txt = field_text()
    log("fresh field text:", repr(txt))
    return txt in ("", None)


def tap_char(ch):
    """Type one character with a real key tap."""
    ys = [GEO["row1_y"], GEO["row2_y"], GEO["row3_y"]]
    for r, row in enumerate(LAYOUT):
        if ch in row:
            c = row.index(ch)
            tap(col_x(c), ys[r])
            time.sleep(0.35)
            return True
    log("no key for", ch)
    return False


def suggestions():
    """Type a prefix with real key taps, then check the strip and a tap on it."""
    for prefix in ("يس", "تعا", "ال"):
        if not fresh_field():
            log("could not get an empty field, continuing anyway")
        reset_keyboard()
        before = field_text()
        for ch in prefix:
            tap_char(ch)
        time.sleep(1.4)
        screencap("suggest-%s.png" % prefix)
        typed = field_text()
        got_prefix = delta(before, typed)
        if got_prefix != prefix:
            rec("الاقتراحات", "كتابة %s بمفاتيح حقيقية" % prefix, prefix,
                got_prefix or "(لا شيء)", "خطير", "suggest-%s.png" % prefix)
            continue
        hit = None
        for frac in (0.93, 0.80):
            tap(int(W * frac), GEO["toolbar_y"])
            time.sleep(1.0)
            after = field_text()
            if after is not None and after != typed:
                hit = (frac, after)
                break
        if hit is None:
            rec("الاقتراحات", "بعد كتابة %s" % prefix, "صف اقتراحات، والضغط يستبدل الكلمة",
                "مفيش اقتراح اتغير بالضغط (الشريط فاضي أو مش شغال)", "خطير", "suggest-%s.png" % prefix)
        else:
            rec("الاقتراحات", "بعد كتابة %s" % prefix, "الضغط على اقتراح يستبدل الكلمة",
                "الضغط عند %d%% غيّر النص إلى: %s" % (int(hit[0] * 100), (hit[1] or "")[-24:]), "سليم",
                "suggest-%s.png" % prefix)
        adb("shell input keyevent 4")
        time.sleep(0.5)
        reset_keyboard()


PANELS = [
    ("decor", "الزخارف"), ("tools", "أدوات (المربع)"), ("quick", "الإعدادات السريعة"),
    ("translate", "الترجمة"), ("text_tools", "أدوات النص"), ("text_edit", "تعديل النص"),
    ("sound", "الأصوات"), ("phrases", "الجمل الجاهزة"), ("emoji_search", "بحث الإيموجي"),
]
STICKERS_LAST = ("stickers", "الملصقات")


def panels():
    for pid, name in list(PANELS) + [STICKERS_LAST]:
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
        time.sleep(0.6)
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel %s > /dev/null" % pid)
        time.sleep(2.0)
        shot = "panel-%s.png" % pid
        screencap(shot)
        nodes = ui_nodes()
        frame = ime_frame()
        hgt = (frame[3] - frame[1]) if frame else 0
        clicks = [n for n in nodes if n["clickable"] and n["bounds"]
                  and n["pkg"].startswith("juloo.keyboard2")]
        labels = " | ".join((n["text"] or n["desc"] or n["rid"].split("/")[-1]) for n in clicks)[:200]
        rec("لوحات", name, "تفتح وتشتغل", "ارتفاع %dpx، %d زر: %s" % (hgt, len(clicks), labels), "-", shot)
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
        time.sleep(1.0)


def fast_typing():
    dismiss_dialogs("fast")
    adb("shell input keyevent 4")
    time.sleep(0.5)
    reset_keyboard()
    seqs = [
        [("ا", 1, 5), ("ل", 1, 4), ("ح", 0, 9), ("م", 1, 8), ("د", 2, 9)],
        [("س", 1, 1), ("ل", 1, 4), ("ا", 1, 5), ("م", 1, 8)],
        [("ض", 0, 0), ("ص", 0, 1), ("ث", 0, 2), ("ق", 0, 3), ("ف", 0, 4), ("غ", 0, 5)],
    ]
    ys = [GEO["row1_y"], GEO["row2_y"], GEO["row3_y"]]
    for i, seq in enumerate(seqs):
        before = field_text()
        for (ch, r, c) in seq:
            tap(col_x(c), ys[r])
        time.sleep(1.5)
        after = field_text()
        d = delta(before, after)
        exp = "".join(ch for ch, _, _ in seq)
        rec("كتابة سريعة", "جملة %d (%s)" % (i + 1, exp), exp, d,
            "سليم" if d == exp else "خطير", "بدون انتظار بين الضغطات")


def english_and_heights():
    # Any English left in the keyboard UI.
    seen = set()
    for pid, name in list(PANELS) + [STICKERS_LAST]:
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel %s > /dev/null" % pid)
        time.sleep(1.4)
        for n in ui_nodes():
            t = (n["text"] or n["desc"] or "").strip()
            if re.search(r"[A-Za-z]{3,}", t) and n["pkg"].startswith("juloo"):
                seen.add("%s: %s" % (name, t[:60]))
        adb("shell am broadcast -a juloo.keyboard2.DEBUG --es panel keyboard > /dev/null")
        time.sleep(0.6)
    rec("نصوص إنجليزية", "نصوص لاتينية ظاهرة", "كله عربي",
        " | ".join(sorted(seen))[:400] or "(مفيش)", "خطير" if seen else "سليم", "")
    f = ime_frame()
    rec("الارتفاع", "ارتفاع نافذة الكيبورد", "ثابت ومناسب",
        "%d px من %d" % ((f[3] - f[1]) if f else 0, H), "-", "")


def main():
    log("phase", PHASE)
    if not setup():
        write_report()
        return
    screencap("00-keyboard.png")
    if PHASE in ("probe", "full"):
        ok = geometry()
        screencap("01-geometry.png")
        if not ok:
            write_report()
            return
    if PHASE == "probe":
        write_report()
        return
    letters()
    swipes()
    edges()
    space_backspace()
    special_keys()
    number_row_test()
    toolbar()
    suggestions()
    fast_typing()
    english_and_heights()
    longpresses()
    longpress_drag()
    panels()
    write_report()


def write_report():
    try:
        out = adb("shell \"logcat -d -s 'UKVideo:*' 'Keyboard2:*' | tail -400\"", 90)
        open(os.path.join(OUT, "logcat.txt"), "w").write(out[-400000:])
    except Exception as e:
        log("logcat dump failed", e)
    with open(os.path.join(OUT, "report.tsv"), "w") as f:
        f.write("area\telement\texpected\tactual\tseverity\tevidence\n")
        for r in REC:
            f.write("\t".join(str(r[k]) for k in
                              ("area", "element", "expected", "actual", "severity", "evidence")) + "\n")
    with open(os.path.join(OUT, "geometry.json"), "w") as f:
        json.dump(GEO, f, ensure_ascii=False, indent=1)
    bad = [r for r in REC if r["severity"] not in ("سليم", "-")]
    log("\n=== %d checks, %d findings ===" % (len(REC), len(bad)))
    for r in bad:
        log("%-14s | %-24s | %-22s | %-22s | %s" %
            (r["area"], r["element"][:24], str(r["expected"])[:22], str(r["actual"])[:22], r["severity"]))


if __name__ == "__main__":
    try:
        main()
    except Exception as e:
        import traceback
        traceback.print_exc()
        rec("crash", "الاختبار", "يكمل", str(e)[:120], "خطير", "")
        write_report()
        raise

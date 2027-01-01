#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Mechanical comparison of the Zakhraf keyboard against Gboard and the
original Unexpected Keyboard, using the same real touches on each."""
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

OUT = os.environ.get("QA_OUT", "shots")
os.makedirs(OUT, exist_ok=True)
W = H = 0
LONG = 1.2
REC = []


def log(*a):
    print(*a, flush=True)


def sh(cmd, t=150):
    try:
        p = subprocess.run(cmd, shell=True, capture_output=True, text=True, timeout=t)
        return (p.stdout or "") + (p.stderr or "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def adb(a, t=150):
    return sh("adb " + a, t)


def screencap(name):
    try:
        with open(os.path.join(OUT, name), "wb") as f:
            subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, timeout=120)
    except Exception:
        pass


def parse(x):
    try:
        root = ET.fromstring(x.strip())
    except Exception:
        return []
    out = []
    for n in root.iter("node"):
        a = n.attrib
        b = re.findall(r"-?\d+", a.get("bounds", ""))
        out.append({"text": a.get("text", ""), "desc": a.get("content-desc", ""),
                    "cls": a.get("class", ""), "rid": a.get("resource-id", ""),
                    "pkg": a.get("package", ""),
                    "bounds": tuple(map(int, b)) if len(b) == 4 else None,
                    "focused": a.get("focused") == "true"})
    return out


def nodes():
    for _ in range(3):
        adb("shell uiautomator dump /sdcard/c.xml", 60)
        x = adb("shell cat /sdcard/c.xml", 60)
        if "<?xml" in x[:40]:
            return parse(x)
        time.sleep(0.3)
    return []


def field_text():
    ns = nodes()
    eds = [n for n in ns if "EditText" in n["cls"] and n["bounds"]]
    if not eds:
        return None
    f = [n for n in eds if n["focused"]] or eds
    return f[-1]["text"]


def tap(x, y):
    adb("shell input tap %d %d" % (int(x), int(y)))


def swipe(x1, y1, x2, y2, ms=250):
    adb("shell input swipe %d %d %d %d %d" % (x1, y1, x2, y2, ms))


def hold(x, y, s=LONG):
    adb("shell input swipe %d %d %d %d %d" % (x, y, x, y, int(s * 1000)))


def delta(b, a):
    if b is None or a is None:
        return "?"
    if a.startswith(b):
        return a[len(b):]
    if b.startswith(a):
        return "[-%s]" % b[len(a):]
    i = 0
    while i < min(len(b), len(a)) and b[i] == a[i]:
        i += 1
    return "?" + a[i:]


def rec(ime, metric, value):
    REC.append((ime, metric, value))
    log("CMP\t%s\t%s\t%s" % (ime, metric, value))


def act(fn, settle=0.5):
    b = field_text()
    fn()
    time.sleep(settle)
    a = field_text()
    return delta(b, a), b, a


def ime_frame():
    out = adb("shell dumpsys window windows", 60)
    for block in re.split(r"\n\s*Window #", out):
        if "InputMethod" in block[:600]:
            m = re.search(r"mFrame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", block)
            if m:
                return tuple(map(int, m.groups()))
    return None


def scan_cols(y, step=18):
    pts = []
    x = 8
    while x <= W - 8:
        d, _, _ = act(lambda xx=x: tap(xx, y), 0.3)
        ch = d[1:] if d.startswith("+") else d
        pts.append((x, ch))
        x += step
    bands = []
    for pos, ch in pts:
        if bands and bands[-1][0] == ch:
            bands[-1] = (ch, bands[-1][1], pos)
        else:
            bands.append((ch, pos, pos))
    return [(c, min(a, b), max(a, b)) for (c, a, b) in bands if c]


def scan_rows(x, top, bottom, step=22):
    pts = []
    y = bottom - 10
    while y >= max(top + 4, bottom - 1400):
        d, _, _ = act(lambda yy=y: tap(x, yy), 0.3)
        ch = d[1:] if d.startswith("+") else d
        pts.append((y, ch))
        y -= step
    bands = []
    for pos, ch in pts:
        if bands and bands[-1][0] == ch:
            bands[-1] = (ch, bands[-1][1], pos)
        else:
            bands.append((ch, pos, pos))
    return [(c, min(a, b), max(a, b)) for (c, a, b) in bands if c]


def probe(ime, ime_id, layout_hint):
    global W, H
    adb("shell ime enable %s" % ime_id)
    adb("shell ime set %s" % ime_id)
    adb("shell settings put secure default_input_method %s" % ime_id)
    adb("shell am force-stop com.google.android.apps.messaging")
    adb("shell am start -a android.intent.action.SENDTO -d sms:10000")
    time.sleep(5)
    ns = nodes()
    eds = [n for n in ns if "EditText" in n["cls"] and n["bounds"]]
    if not eds:
        rec(ime, "حقل كتابة", "مفيش - الاختبار فشل")
        return
    e = eds[-1]
    b = e["bounds"]
    tap((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
    time.sleep(3)
    frame = ime_frame()
    if not frame:
        rec(ime, "إطار الكيبورد", "مش لاقيه")
        return
    rec(ime, "ارتفاع الكيبورد", "%d px من %d" % (frame[3] - frame[1], H))
    screencap("cmp-%s.png" % ime)
    rows = scan_rows(int(W * 0.35), frame[1], frame[3])
    rec(ime, "الصفوف", " | ".join("%s@%d-%d" % r for r in rows))
    if not rows:
        rec(ime, "مسح الصفوف", "فاضي - الكيبورد مأفتحش")
        return
    # The letter rows are the bands above the bottom row; take the top-most band.
    y1 = (rows[-1][1] + rows[-1][2]) // 2
    cols = scan_cols(y1)
    rec(ime, "الصف الأول", " | ".join("%s" % c[0] for c in cols))
    if len(cols) < 4:
        return
    # Center taps: exactly one character each.
    ok = 0
    for c in cols[:5]:
        d, _, _ = act(lambda cc=c: tap((cc[1] + cc[2]) // 2, y1))
        ok += 1 if len(d) == 1 else 0
    rec(ime, "ضغطة في نص المفتاح (٥ مفاتيح)", "%d/5 طلّعوا حرف واحد" % ok)
    # Edge taps: same character as the centre.
    same = 0
    tot = 0
    for c in cols[:3]:
        for x in (c[1] + 3, c[2] - 3):
            d, _, _ = act(lambda xx=x: tap(xx, y1))
            tot += 1
            same += 1 if d == "+" + c[0] else 0
    rec(ime, "ضغطة على طرف المفتاح", "%d/%d نفس الحرف" % (same, tot))
    # Between two keys: exactly one character.
    one = 0
    tot = 0
    for i in range(1, min(5, len(cols))):
        x = (cols[i - 1][2] + cols[i][1]) // 2
        d, _, _ = act(lambda xx=x: tap(xx, y1))
        tot += 1
        one += 1 if len(d) == 1 else 0
    rec(ime, "ضغطة بين مفتاحين", "%d/%d طلّعوا حرف واحد" % (one, tot))
    # Long press.
    c = cols[min(3, len(cols) - 1)]
    d, _, _ = act(lambda: hold((c[1] + c[2]) // 2, y1), 0.9)
    rec(ime, "ضغطة مطولة على مفتاح", d or "(لا شيء)")
    # Space: the widest cell of the bottom row.
    yb = (rows[0][1] + rows[0][2]) // 2
    bcols = scan_cols(yb)
    rec(ime, "الصف السفلي", " | ".join(c[0] for c in bcols))
    if bcols:
        sp = max(bcols, key=lambda t: t[2] - t[1])
        sx = (sp[1] + sp[2]) // 2
        d, _, _ = act(lambda: tap(sx, yb))
        rec(ime, "ضغطة على المسافة", d or "(لا شيء)")
        # Cursor move: seed text, swipe left on space, type one character.
        for c2 in cols[:4]:
            tap((c2[1] + c2[2]) // 2, y1)
        time.sleep(1)
        before = field_text()
        swipe(sx, yb, sx - 220, yb, 350)
        time.sleep(0.6)
        tap((cols[0][1] + cols[0][2]) // 2, y1)
        time.sleep(0.8)
        after = field_text()
        rec(ime, "سحب على المسافة (تحريك المؤشر)",
            "المؤشر اتحرك" if (after or "").find(before[-1] if before else "") > 0 else "مفيش تحريك (%s -> %s)" % (before, after))
        # Backspace: the cell that deletes.
        if len(bcols) >= 2:
            bc = bcols[-1]
            bx, by = (bc[1] + bc[2]) // 2, yb
            d, _, _ = act(lambda: tap(bx, by))
            rec(ime, "ضغطة مسح (آخر خانة)", d or "(لا شيء)")
            for c2 in cols[:6]:
                tap((c2[1] + c2[2]) // 2, y1)
            time.sleep(0.8)
            b4 = field_text()
            hold(bx, by, 1.6)
            time.sleep(1.0)
            af = field_text()
            rec(ime, "ضغطة مطولة على المسح",
                "مسح %d حرف" % (len(b4 or "") - len(af or "")))
    # Suggestions: type three keys and look for a strip.
    for c2 in cols[:3]:
        tap((c2[1] + c2[2]) // 2, y1)
    time.sleep(1.5)
    screencap("cmp-%s-suggest.png" % ime)
    ns = nodes()
    sug = [n["text"] for n in ns if n["pkg"] == ime_id.split("/")[0] and n["text"].strip()]
    rec(ime, "شريط الاقتراحات", " | ".join(sug)[:150] or "(فاضي / مش ظاهر)")


def main():
    global W, H
    m = re.search(r"(\d+)x(\d+)", adb("shell wm size"))
    if m:
        W, H = int(m.group(1)), int(m.group(2))
    log("screen", W, H)
    if os.path.exists("/tmp/uk.apk"):
        adb("install -r /tmp/uk.apk")
    adb("shell ime list -a -s")
    for ime, ime_id, hint in (
            ("زخرف", "juloo.keyboard2.video/juloo.keyboard2.Keyboard2", "ar"),
            ("Unexpected Keyboard الأصلي", "juloo.keyboard2/juloo.keyboard2.Keyboard2", "en"),
            ("Gboard", "com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME", "en")):
        try:
            probe(ime, ime_id, hint)
        except Exception as e:
            rec(ime, "الاختبار", "فشل: %s" % e)
    with open(os.path.join(OUT, "compare.tsv"), "w") as f:
        f.write("ime\tmetric\tvalue\n")
        for r in REC:
            f.write("\t".join(r) + "\n")


if __name__ == "__main__":
    main()

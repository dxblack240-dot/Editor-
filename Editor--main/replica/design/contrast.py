#!/usr/bin/env python3
"""Cek kontras WCAG untuk pasangan warna di tokens.json (hanya library standar).

    python3 contrast.py tokens.json
"""
import json, sys

def lum(h):
    h = h.lstrip("#")
    r, g, b = [int(h[i:i+2], 16) / 255 for i in (0, 2, 4)]
    f = lambda c: c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)

def ratio(a, b):
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)

t = json.load(open(sys.argv[1] if len(sys.argv) > 1 else "tokens.json", encoding="utf-8"))
c = t["color"]
fail = 0
for p in t["pairs"]:
    fg, bg = p[0], p[1]
    ui = len(p) > 2 and p[2] == "ui"
    r = ratio(c[fg], c[bg])
    need = 3.0 if ui else 4.5
    ok = r >= need
    grade = ("PASS" if ok else "FAIL") if ui else ("AAA" if r >= 7 else "AA" if r >= 4.5 else "FAIL")
    fail += 0 if ok else 1
    print("  %-5s %6.2f:1  %-24s on %-20s %s" % (grade, r, fg, bg, "ui" if ui else ""))
print("\n  %d pairs, %d failing" % (len(t["pairs"]), fail))
sys.exit(1 if fail else 0)

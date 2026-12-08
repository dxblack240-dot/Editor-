#!/usr/bin/env python3
"""Hasilkan android/Tokens.kt dari tokens.json (hanya library standar Python).

    python3 generate_android.py                                  # paket bawaan com.contoh.editor.ui.theme
    python3 generate_android.py --package com.namaanda.app.ui.theme

Alur setelah replica-brand mengganti warna: ubah nilai di tokens.json, jalankan
contrast.py, lalu jalankan skrip ini, lalu salin Tokens.kt ke proyek Android Studio.
Jangan edit Tokens.kt dengan tangan; perubahan akan tertimpa.
"""
import argparse, json, re, sys

def camel(name):
    parts = re.split(r"[-_]", name)
    return parts[0] + "".join(p.capitalize() for p in parts[1:])

def argb(hexstr):
    h = hexstr.lstrip("#")
    if len(h) == 3:
        h = "".join(c * 2 for c in h)
    return "Color(0xFF%s)" % h.upper()

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--tokens", default="tokens.json")
    ap.add_argument("--out", default="android/Tokens.kt")
    ap.add_argument("--package", default="com.contoh.editor.ui.theme")
    a = ap.parse_args()
    t = json.load(open(a.tokens, encoding="utf-8"))
    L = []
    w = L.append
    w("// DIHASILKAN oleh generate_android.py dari tokens.json. JANGAN diedit tangan.")
    w("package %s" % a.package)
    w("")
    w("import androidx.compose.ui.graphics.Color")
    w("import androidx.compose.ui.unit.TextUnit")
    w("import androidx.compose.ui.unit.dp")
    w("import androidx.compose.ui.unit.sp")
    w("")
    w("object Tokens {")
    for k, v in t["color"].items():
        w("    val %s = %s" % (camel(k), argb(v)))
    w("}")
    w("")
    w("object Spacing {")
    for v in t["space"]:
        w("    val s%d = %d.dp" % (v, v))
    w("}")
    w("")
    w("object Corners {")
    for k, v in t["radius"].items():
        w("    val %s = %d.dp" % (camel(k), v))
    w("}")
    w("")
    w("object Motion {")
    w("    const val fastMs = %d" % t["motion"]["fast"])
    w("    const val baseMs = %d" % t["motion"]["base"])
    w("}")
    w("")
    w("object Sizes {")
    for k, v in t["size"].items():
        w("    val %s = %d.dp" % (camel(k), v))
    w("}")
    w("")
    w("data class TypeToken(val size: TextUnit, val line: TextUnit, val weight: Int)")
    w("")
    w("object TypeScale {")
    for k, v in t["type"].items():
        w("    val %s = TypeToken(%d.sp, %d.sp, %d)" % (camel(k), v["size"], v["line"], v["weight"]))
    w("}")
    if "swatches" in t:
        w("")
        w("data class SwatchToken(val key: String, val label: String, val color: Color)")
        w("")
        w("object TextSwatches {")
        w("    val all = listOf(")
        for s in t["swatches"]:
            w('        SwatchToken("%s", "%s", %s),' % (s["key"], s["label"], argb(s["hex"])))
        w("    )")
        w("}")

    if "chromaSwatches" in t:
        w("")
        w("object ChromaSwatches {")
        w("    val all = listOf(")
        for s in t["chromaSwatches"]:
            w('        SwatchToken("%s", "%s", %s),' % (s["key"], s["label"], argb(s["hex"])))
        w("    )")
        w("}")

    out = "\n".join(L) + "\n"
    open(a.out, "w", encoding="utf-8").write(out)
    print("ditulis %s (%d baris)" % (a.out, len(L)))

if __name__ == "__main__":
    sys.exit(main())

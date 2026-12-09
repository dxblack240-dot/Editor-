#!/usr/bin/env python3
"""Laporan build: baca log Gradle, tampilkan masalah di ringkasan GitHub Actions.

Pakai:  python3 scripts/build-report.py build.log [--status failure|success]
Output: - anotasi ::error file=...,line=... (muncul di tab Files/PR dan di atas run)
        - $GITHUB_STEP_SUMMARY (tabel ringkas, langsung terlihat di halaman run)
        - build-report.md (ikut di-upload sebagai artifact)
"""
import os, re, sys
from collections import OrderedDict

log_path = sys.argv[1] if len(sys.argv) > 1 else "build.log"
status = "failure"
if "--status" in sys.argv:
    status = sys.argv[sys.argv.index("--status") + 1]

text = open(log_path, encoding="utf-8", errors="replace").read() if os.path.exists(log_path) else ""
lines = text.splitlines()
ansi = re.compile(r"\x1b\[[0-9;]*m")
lines = [ansi.sub("", l) for l in lines]

# Kotlin: "e: file:///.../File.kt:142:34 pesan" (pesan bisa lanjut ke baris berikutnya)
kt = re.compile(r"^[ew]: (?:file://)?(?P<path>/\S+?\.kt):(?P<line>\d+):(?P<col>\d+)\s*(?P<msg>.*)$")
kotlin = []
i = 0
while i < len(lines):
    m = kt.match(lines[i])
    if m:
        msg = m["msg"]
        j = i + 1
        while j < len(lines) and lines[j].strip() and not re.match(r"^([ew]: |> Task|FAILURE|\* |BUILD)", lines[j]):
            msg += " " + lines[j].strip(); j += 1
        path = m["path"]
        marker = "/work/"
        rel = path
        ws = os.environ.get("GITHUB_WORKSPACE", "")
        if ws and path.startswith(ws + "/"):
            rel = path[len(ws) + 1:]
        elif "app/src" in path:
            rel = path[path.index("app/src"):]
        kotlin.append(dict(level="error" if lines[i].startswith("e:") else "warning",
                           file=rel, line=int(m["line"]), col=int(m["col"]), msg=msg.strip()))
        i = j
    else:
        i += 1

failed_tasks = list(OrderedDict.fromkeys(re.findall(r"> Task (\S+) FAILED", text)))
went_wrong = ""
for k, l in enumerate(lines):
    if l.startswith("* What went wrong:"):
        went_wrong = " ".join(x.strip() for x in lines[k + 1:k + 4] if x.strip() and not x.startswith("* "))
        break
other_err = [l.strip() for l in lines if re.search(r"(error:|Error:|FAILED|Exception)", l)
             and not kt.match(l) and "Process completed" not in l][:10]
tests = [l.strip() for l in lines if re.match(r"^\S+ > \S+.* FAILED$", l.strip())]

HINTS = [
    (r"'when' expression must be exhaustive",
     "Ada `when` yang belum mencakup semua entri enum/sealed class. Tambahkan cabang yang disebut di pesan, atau `else ->`."),
    (r"Unresolved reference 'runTest'|Unresolved reference 'test'",
     "Library test belum ada: tambahkan `testImplementation(kotlinx-coroutines-test)` di app/build.gradle.kts."),
    (r"Suspend function .* can only be called",
     "Fungsi suspend dipanggil di luar coroutine. Di test, bungkus dengan `runTest { ... }`."),
    (r"Unresolved reference",
     "Nama tidak ditemukan: cek import, ejaan, atau dependency di libs.versions.toml."),
    (r"Type mismatch",
     "Tipe tidak cocok: cek tipe yang diharapkan vs yang diberikan."),
    (r"Could not resolve",
     "Dependency tidak bisa diunduh: cek versi/nama artefak dan repositori."),
    (r"Execution failed for task ':app:(lint|test)",
     "Lint/test gagal: buka laporan di artifact `unit-test-reports`."),
    (r"OutOfMemoryError|Java heap space",
     "Memori Gradle kurang: naikkan -Xmx di gradle.properties."),
    (r"Duplicate class",
     "Ada class ganda dari dua dependency: cek `./gradlew app:dependencies`."),
]
def hint_for(s):
    for pat, h in HINTS:
        if re.search(pat, s):
            return h
    return ""

# ---- anotasi GitHub (klik langsung ke baris kode) ----
for e in kotlin:
    if e["level"] == "error":
        msg = e["msg"].replace("%", "%25").replace("\r", "").replace("\n", "%0A")
        print(f"::error file={e['file']},line={e['line']},col={e['col']},title=Kotlin compile error::{msg}")
for t in failed_tasks:
    print(f"::error title=Task Gradle gagal::{t}")

# ---- ringkasan markdown ----
md = []
if status == "success" and not kotlin and not failed_tasks:
    md.append("# ✅ Build berhasil\n")
else:
    md.append("# ❌ Build GAGAL\n")
    if failed_tasks:
        md.append("**Task gagal:** " + ", ".join(f"`{t}`" for t in failed_tasks) + "\n")
    errs = [e for e in kotlin if e["level"] == "error"]
    if errs:
        md.append(f"## Error kode Kotlin ({len(errs)})\n")
        md.append("| File | Baris | Masalah | Saran |\n|---|---|---|---|")
        for e in errs:
            short = e["msg"].replace("|", "\\|")
            md.append(f"| `{e['file']}` | {e['line']}:{e['col']} | {short} | {hint_for(e['msg'])} |")
        md.append("")
    if tests:
        md.append("## Unit test gagal\n" + "\n".join(f"- `{t}`" for t in tests) + "\n")
    if went_wrong:
        md.append(f"## Penyebab dari Gradle\n> {went_wrong}\n")
    if not errs and not tests and other_err:
        md.append("## Baris mencurigakan di log\n```\n" + "\n".join(other_err) + "\n```\n")
    warn = [e for e in kotlin if e["level"] == "warning"]
    if warn:
        md.append(f"<details><summary>{len(warn)} peringatan Kotlin</summary>\n\n" +
                  "\n".join(f"- `{w['file']}:{w['line']}` {w['msg']}" for w in warn[:30]) + "\n\n</details>\n")
    md.append("**Cara memperbaiki:** klik anotasi merah di atas run (langsung ke baris kode), "
              "atau buka artifact `build-log` untuk log lengkap.\n")

report = "\n".join(md)
open("build-report.md", "w", encoding="utf-8").write(report)
summary = os.environ.get("GITHUB_STEP_SUMMARY")
if summary:
    with open(summary, "a", encoding="utf-8") as f:
        f.write(report + "\n")
else:
    print(report)

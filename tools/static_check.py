#!/usr/bin/env python3
"""Static checks used when no Kotlin compiler is available. NOT a compile. Run: python3 tools/static_check.py"""
import re, glob, io, os, sys, xml.dom.minidom
R = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app/src/main")
rd = lambda p: io.open(p, encoding="utf-8").read()
kt = glob.glob(R + "/java/**/*.kt", recursive=True); src = {f: rd(f) for f in kt}
ok = True
def fail(m):
    global ok; ok = False; print("FAIL:", m)
keys = lambda p: set(re.findall(r'<string name="([^"]+)"', rd(p)))
en, ur = keys(R + "/res/values/strings.xml"), keys(R + "/res/values-ur/strings.xml")
if en != ur: fail(f"EN/UR keys differ {sorted(en ^ ur)[:5]}")
used = set(); [used.update(re.findall(r"R\.string\.(\w+)", s)) for s in src.values()]
if used - en: fail(f"missing strings {sorted(used - en)}")
def strip(s):
    s = re.sub(r"/\*.*?\*/", "", s, flags=re.S); s = re.sub(r"//[^\n]*", "", s)
    s = re.sub(r'"""(.*?)"""', '""', s, flags=re.S); s = re.sub(r'"(\\.|[^"\\\n])*"', '""', s); return re.sub(r"'(\\.|[^'\\\n])'", "''", s)
for f, s in src.items():
    t = strip(s)
    for a, b in ("{}", "()", "[]"):
        if t.count(a) != t.count(b): fail(f"unbalanced {a}{b} {os.path.basename(f)}")
decl = set()
for s in src.values():
    pkg = re.search(r"^package ([\w.]+)", s, re.M).group(1)
    for m in re.finditer(r"^\s*(?:@\w+\s+)*(?:(?:private|internal|public|data|sealed|enum|abstract|open|inline|annotation|value|const)\s+)*(?:class|object|interface|typealias|fun|val|var)\s+(?:<[^>]+>\s*)?(?:[\w.]+\.)?(\w+)", s, re.M):
        decl.add(f"{pkg}.{m.group(1)}")
for f, s in src.items():
    for m in re.finditer(r"^import (com\.hisabbook\.app\.[\w.]+)", s, re.M):
        if m.group(1) not in decl and not m.group(1).endswith(".R"): fail(f"unresolved import {m.group(1)} in {os.path.basename(f)}")
    # duplicate imports
    imps = re.findall(r"^import .*$", s, re.M)
    if len(imps) != len(set(imps)): fail(f"duplicate import in {os.path.basename(f)}")
icons = set(re.findall(r"val (\w+): ImageVector by lazy", rd(R + "/java/com/hisabbook/app/ui/icons/HisabIcons.kt")))
allsrc = "".join(src.values()); miss = set(re.findall(r"HisabIcons\.(\w+)", allsrc)) - icons
if miss: fail(f"undefined icons {miss}")
for f in glob.glob(R + "/res/**/*.xml", recursive=True) + [R + "/AndroidManifest.xml"]: xml.dom.minidom.parse(f)
print("unused icons:", sorted(icons - set(re.findall(r"HisabIcons\.(\w+)", allsrc))))
print("strings:", len(en), "| kotlin files:", len(kt), "| RESULT:", "PASS" if ok else "FAIL")
sys.exit(0 if ok else 1)

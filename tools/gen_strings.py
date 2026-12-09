#!/usr/bin/env python3
"""Collects every plain English UI string from t("English", "Arabic") calls into app/src/main/assets/ui_strings.txt.
The phone uses that list to translate the whole interface into any language with the user's own brain (UiTranslate).
Run by the build, so the list never goes stale. Strings with $ templates are skipped (they are translated when first shown)."""
import re, glob, os
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main")
lit = r'"((?:[^"\\\n]|\\.)*)"'
pat = re.compile(r'\b(?:L\.)?t\(\s*' + lit + r'\s*,\s*' + lit + r'\s*[,)]')
seen = {}
for f in sorted(glob.glob(os.path.join(root, "java", "**", "*.kt"), recursive=True)):
    for m in pat.finditer(open(f, encoding="utf-8").read()):
        e = m.group(1)
        if "$" in e or len(e) < 2 or len(e) > 400: continue
        seen[e] = 1
def unesc(s):
    return s.replace('\\"', '"').replace("\\n", "\n").replace("\\\\", "\\").replace("\\'", "'")
out = sorted({unesc(k) for k in seen})
dst = os.path.join(root, "assets", "ui_strings.txt")
with open(dst, "w", encoding="utf-8") as fh:
    for s in out:
        fh.write(s.replace("\\", "\\\\").replace("\n", "\\n") + "\n")
print(len(out), "strings ->", dst)

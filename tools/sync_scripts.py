#!/usr/bin/env python3
"""Copies the page scripts from the iOS web app (~/Projects/iOS/DekuDealsWeb/Sources) into app/src/main/assets/scripts.

Each WKUserScript becomes <name>.js plus a line in scripts/index.txt saying when it runs ("start" or "end").
Run it after changing a script on iOS:  python3 tools/sync_scripts.py
"""
import os
import re
import sys

IOS = os.path.expanduser(sys.argv[1] if len(sys.argv) > 1 else "~/Projects/iOS/DekuDealsWeb/Sources")
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "scripts")


def swift_literals(expr):
    """The joined value of a Swift expression made of "..." literals and +."""
    parts = re.findall(r'"((?:[^"\\]|\\.)*)"', expr)
    return "".join(unescape(p) for p in parts)


def unescape(s):
    out, i = [], 0
    while i < len(s):
        c = s[i]
        if c == "\\" and i + 1 < len(s):
            n = s[i + 1]
            out.append({"n": "\n", "t": "\t", '"': '"', "\\": "\\", "'": "'", "0": "\0"}.get(n, "\\" + n))
            i += 2
        else:
            out.append(c)
            i += 1
    return "".join(out)


def dedent(body):
    lines = body.split("\n")
    # Swift strips the closing delimiter's indentation from every line.
    indent = len(lines[-1]) - len(lines[-1].lstrip(" "))
    return "\n".join(l[indent:] if l[:indent].strip() == "" else l for l in lines[:-1])


source = "\n".join(open(os.path.join(IOS, f)).read() for f in sorted(os.listdir(IOS)) if f.endswith(".swift"))
constants = {}
for name, expr in re.findall(r"static let (\w+CSS) = ((?:\"(?:[^\"\\]|\\.)*\"\s*(?://[^\n]*\n\s*)?\+?\s*)+)", source):
    constants[name] = swift_literals(expr)

# Only the scripts the iOS app installs, in its order.
used = re.findall(r"addUserScript\(SiteChrome\.(\w+)\)", source)
os.makedirs(OUT, exist_ok=True)
for old in os.listdir(OUT):
    os.remove(os.path.join(OUT, old))
found = {}
pattern = re.compile(r'static let (\w+) = WKUserScript\(source: (#?)"""\n(.*?)"""#?, injectionTime: \.atDocument(Start|End)', re.S)
for name, raw, body, when in pattern.findall(source):
    body = dedent(body)
    if raw:
        js = body
    else:
        def interpolate(m):
            return "".join(constants[n.strip()] for n in m.group(1).split("+"))
        js = unescape(re.sub(r"\\\(([^)]*)\)", interpolate, body))
    found[name] = (js, when.lower())
index = []
for name in used:
    js, when = found[name]
    file = re.sub(r"Script$", "", name)
    open(os.path.join(OUT, file + ".js"), "w").write(js + "\n")
    index.append(f"{file} {when}")
    print(f"{file}.js ({when})")
open(os.path.join(OUT, "index.txt"), "w").write("\n".join(index) + "\n")

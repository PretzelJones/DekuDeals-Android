#!/usr/bin/env python3
"""Copies the page scripts from the iOS app (DekuDeals-iOS) into app/src/main/assets/scripts.

Each WKUserScript becomes <name>.js plus a line in scripts/index.txt saying when it runs ("start" or "end").
Run it after changing a script on iOS:  python3 tools/sync_scripts.py [path to DekuDeals-iOS/Sources]
Without a path it looks for DekuDeals-iOS next to this repository.
"""
import os
import re
import sys

IOS = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "DekuDeals-iOS", "Sources")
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
# Comments between the pieces of a style can hold quoted words, which aren't part of it.
uncommented = re.sub(r"^\s*//[^\n]*\n", "", source, flags=re.M)
for name, expr in re.findall(r"static let (\w+CSS) = ((?:\"(?:[^\"\\]|\\.)*\"\s*\+?\s*)+)", uncommented):
    constants[name] = swift_literals(expr)
# A set of CSS rules under one parent: `let grid = "..."`, then (selector, declarations) pairs.
for name, grid, rules in re.findall(r'static let (\w+CSS): String = \{\n\s*let grid = "([^"]*)"\n(.*?)\n    \}\(\)', source, re.S):
    rules = re.sub(r"^\s*//[^\n]*\n", "", rules, flags=re.M)
    literal = r'"(?:[^"\\]|\\.)*"'
    pairs = re.findall(r"\((%s),\s*(%s(?:\s*\+\s*%s)*)\)" % (literal, literal, literal), rules)
    assert len(pairs) == len(re.findall(r'^\s*\("', rules, re.M)), f"{name}: a rule was not understood"
    constants[name] = "".join(grid + swift_literals(s) + "{" + swift_literals(d) + "}" for s, d in pairs)

# Only the scripts the iOS app installs, in its order.
used = re.findall(r"addUserScript\(SiteChrome\.(\w+)\b", source)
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
# The subscription labels' script takes the app's switches: SiteScripts.kt puts them in place of GAMEPASS and PSPLUS.
for name, body, when in re.findall(r'static func (\w+Script)\([^)]*\) -> WKUserScript \{\s*WKUserScript\(source: #"""\n(.*?)"""#.*?injectionTime: \.atDocument(Start|End)', source, re.S):
    found[name] = (dedent(body), when.lower())
index = []
for name in used:
    js, when = found[name]
    file = re.sub(r"Script$", "", name)
    open(os.path.join(OUT, file + ".js"), "w").write(js + "\n")
    index.append(f"{file} {when}")
    print(f"{file}.js ({when})")
open(os.path.join(OUT, "index.txt"), "w").write("\n".join(index) + "\n")

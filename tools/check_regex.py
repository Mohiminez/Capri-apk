#!/usr/bin/env python3
"""Compiles every regex literal in the Kotlin/Java sources with ICU, the engine Android uses (the desktop JVM accepts patterns Android rejects)."""
import ctypes, glob, os, re, sys

lib = None
for v in range(60, 90):
    try:
        lib = ctypes.CDLL(f"libicui18n.so.{v}"); ver = v; break
    except OSError: pass
opened = getattr(lib, f"uregex_open_{ver}"); opened.restype = ctypes.c_void_p
def bad(p):
    b = p.encode("utf-16-le"); st = ctypes.c_int(0)
    h = opened(ctypes.c_char_p(b), len(b) // 2, 0, None, ctypes.byref(st))
    if h: getattr(lib, f"uregex_close_{ver}")(ctypes.c_void_p(h))
    return st.value if st.value > 0 else 0

ESC = {'n': '\n', 't': '\t', 'r': '\r', 'b': '\b', '"': '"', "'": "'", '\\': '\\', '$': '$'}
def literal(s, i):
    """reads the string literal at s[i]; returns (value, end). Templates become x."""
    raw = s.startswith('"""', i); i += 3 if raw else 1; out = []
    while True:
        if raw and s.startswith('"""', i):
            while s.startswith('""""', i): out.append('"'); i += 1
            return ''.join(out), i + 3
        c = s[i]
        if not raw and c == '"': return ''.join(out), i + 1
        if not raw and c == '\\':
            n = s[i + 1]
            if n == 'u': out.append(chr(int(s[i + 2:i + 6], 16))); i += 6; continue
            out.append(ESC.get(n, '\\' + n)); i += 2; continue
        if c == '$' and s.startswith("${'", i): out.append(s[i + 3]); i += 6; continue
        if c == '$' and s.startswith('${', i):
            d = 1; i += 2
            while d: d += {'{': 1, '}': -1}.get(s[i], 0); i += 1
            out.append('x'); continue
        m = re.match(r'\$[A-Za-z_]\w*', s[i:])
        if c == '$' and m: out.append('x'); i += m.end(); continue
        out.append(c); i += 1

def past_expression(s, i):
    """the end of an expression such as names.joinToString("|") { escape(it) }"""
    depth = 0
    while i < len(s):
        c = s[i]
        if c == '"': i = literal(s, i)[1]; continue
        if c in '([{': depth += 1
        elif c in ')]}':
            if not depth: return i
            depth -= 1
        elif not depth and c in '+,\n': return i
        elif not depth and c == ' ' and re.match(r' +(\+|[^\s{])', s[i:]): return i
        i += 1
    return i

def scan(root):
    failed, unread, total = [], [], 0
    for f in sorted(glob.glob(root + '/**/*.kt', recursive=True) + glob.glob(root + '/**/*.java', recursive=True)):
        s = open(f, encoding='utf-8').read()
        for m in re.finditer(r'\bRegex\(\s*|Pattern\.compile\(\s*|(?=")', s):
            call = m.group() != ''
            if not call: continue
            i = m.end(); parts = []
            while i < len(s) and s[i] == '"':
                v, i = literal(s, i); parts.append(v)
                j = re.match(r'\s*\+\s*', s[i:])
                if not j: break
                i += j.end()
                if s[i] != '"':                       # a name or call in the middle: stands in as x
                    parts.append('x')
                    i = past_expression(s, i)
                    j = re.match(r'\s*\+\s*', s[i:])
                    if not j: break
                    i += j.end()
            line = s.count('\n', 0, m.start()) + 1
            if not parts: unread.append(f"{f}:{line}: {s[m.start():m.start()+90].splitlines()[0]}"); continue
            total += 1
            p = ''.join(parts); e = bad(p)
            if e: failed.append(f"{f}:{line}: ICU error {e}: {p}")
        # "text".toRegex()
        for m in re.finditer(r'"((?:[^"\\\n]|\\.)*)"\.toRegex\(', s):
            v, _ = literal(s, m.start()); total += 1
            if bad(v): failed.append(f"{f}: {v}")
    for name, call in (('Models.kt', 'favourites'), ('Specialists.kt', 'has('), ):
        for f in glob.glob(root + '/**/' + name, recursive=True):
            s = open(f, encoding='utf-8').read()
            for m in re.finditer(r'has\(\s*(?=")' if call == 'has(' else r'favourites\s*=\s*listOf\(', s):
                i = m.end()
                while True:
                    k = re.match(r'[\s,]*(?=")', s[i:])
                    if not k: break
                    v, i = literal(s, i + k.end()); total += 1
                    if bad(v): failed.append(f"{f}: {v}")
    return total, failed, unread

assert bad(r"\b?x") and not bad(r"a+"), "ICU check is not working"
total, failed, unread = scan(([a for a in sys.argv[1:] if a != '-v'] + [os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'java')])[0])
if not total: sys.exit("no patterns found: the check is broken")
print(f"checked {total} patterns, {len(failed)} fail, {len(unread)} built at run time")
for x in failed: print("FAIL", x)
if '-v' in sys.argv:
    for x in unread: print("RUNTIME", x)
sys.exit(1 if failed else 0)

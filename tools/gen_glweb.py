#!/usr/bin/env python3
"""Generate the web-port GLGraphics patch + GLWeb native bridge.

Reads the decompiled `kotori.gfx.GLGraphics` from the GetFlix2
decompilation and rewrites every `native` method into a delegation to a unique
`static native` method on `kotori.gfx.GLWeb` (whose JS names are
`Java_kotori_gfx_GLWeb_<name with '_' -> '_1'>`).

Two methods carry GLArray references; we replace them with an Object-based
bridge (the array payload is handed to JS directly, no long handles):
  - kglPointer(type, GLArray)        -> GLWeb.n_kglPointer(type, data|null)
  - kglDrawIndexed(mode, ..., indices)-> GLWeb.n_kglDrawIndexed(mode, ..., data|Object)

usage: gen_glweb.py <GLGraphics.java> <out patch dir (…/patch/src/kotori/gfx)> <web/glweb-natives.json>
"""
import json
import os
import re
import sys

TYPE_CODE = {
    "int": "I", "float": "F", "boolean": "Z", "long": "J", "byte": "B",
    "short": "S", "char": "C", "double": "D", "Object": "O", "String": "T",
}


def type_code(t):
    t = t.strip()
    arr = ""
    while t.endswith("[]"):
        arr += "A"
        t = t[:-2].strip()
    return arr + TYPE_CODE.get(t, re.sub(r"\W", "", t).upper() or "X")


def parse_params(params):
    out = []
    if not params.strip():
        return out
    for p in params.split(","):
        p = p.strip()
        m = re.match(r"^(.*?)\s+([\w$]+)$", p)
        if m:
            out.append((m.group(1).strip(), m.group(2)))
        else:
            out.append((p, "p%d" % len(out)))
    return out


def main():
    if len(sys.argv) < 4:
        print(__doc__)
        sys.exit(2)
    src_path, out_dir, json_path = sys.argv[1], sys.argv[2], sys.argv[3]
    text = open(src_path, encoding="utf-8").read()
    # The desktop D3D half-pixel offset blurs the glyph atlas on WebGL.
    text = text.replace("Matrix.ortho(left - 0.5, right - 0.5, bottom - 0.5, top - 0.5,",
                        "Matrix.ortho(left, right, bottom, top,")
    # Avoid boxing each vertex for the desktop native tracer.
    text = re.sub(r"^ +NativeTracer\.log(?:Return)?\(.*?\);\n", "", text, flags=re.M)

    # count occurrences of each native method name (to detect overloads)
    counts = {}
    for m in re.finditer(r"\bnative\s+[\w\[\].]+\s+(\w+)\s*\(", text):
        counts[m.group(1)] = counts.get(m.group(1), 0) + 1

    nat_re = re.compile(
        r"^[ \t]*(?:public|protected|private)?\s*(?:static\s+)?(?:final\s+)?native\s+"
        r"([\w\[\].]+)\s+(\w+)\s*\(([^)]*)\)\s*;",
        re.M,
    )

    SPECIAL = {"n_kglPointer", "n_kglDrawIndexed", "n_kglDrawIndexedR"}
    glweb = []
    names = []

    def repl(m):
        ret, name, params = m.group(1), m.group(2), m.group(3)
        if name in SPECIAL:
            return ""  # handled separately below
        plist = parse_params(params)
        types = [t for t, _ in plist]
        uname = name.removesuffix("Native")
        if counts.get(name, 1) > 1:
            uname = name + "_" + "".join(type_code(t) for t in types)
        assert uname not in names, "duplicate GLWeb name: " + uname
        names.append(uname)
        glweb_params = ", ".join("%s a%d" % (t, i) for i, t in enumerate(types))
        glweb.append("    static native %s %s(%s);" % (ret, uname, glweb_params))
        args = ", ".join("a%d" % i for i in range(len(types)))
        decl = ", ".join("%s a%d" % (t, i) for i, t in enumerate(types))
        rtrn = "return " if ret != "void" else ""
        return (
            "    private %s %s(%s) {\n"
            "        %sGLWeb.%s(%s);\n"
            "    }" % (ret, name, decl, rtrn, uname, args)
        )

    out = nat_re.sub(repl, text)

    # ---- special: GLArray-carrying bridges ----
    old_pointer = """    public void kglPointer(int type, GLArray a) {
        throw new UnsupportedOperationException("kglPointer: no GL backend installed");
    }"""
    new_pointer = """    public void kglPointer(int type, GLArray a) {
        GLWeb.n_kglPointer(type, a == null ? null : a.getData());
    }"""
    assert old_pointer in out, "kglPointer shape changed"
    out = out.replace(old_pointer, new_pointer)

    old_indexed = """    public void kglDrawIndexed(int mode, int start, int end, int count, int type, Object indices) {
        throw new UnsupportedOperationException("kglDrawIndexed: no GL backend installed");
    }"""
    new_indexed = """    public void kglDrawIndexed(int mode, int start, int end, int count, int type, Object indices) {
        this.checkMatrixUpdated();
        // GLArray owns the whole index buffer. min/max describe vertex bounds.
        int offset = indices instanceof GLArray || end - start + 1 >= count ? 0 : start;
        GLWeb.n_kglDrawIndexed(mode, offset, end, count, type,
                indices instanceof GLArray ? ((GLArray)indices).getData() : indices);
    }"""
    assert old_indexed in out, "kglDrawIndexed shape changed"
    out = out.replace(old_indexed, new_indexed)

    glweb.append("    static native void n_kglPointer(int a0, Object a1);")
    glweb.append("    static native void n_kglDrawIndexed(int a0, int a1, int a2, int a3, int a4, Object a5);")
    names += ["n_kglPointer", "n_kglDrawIndexed"]

    out = "// GENERATED by tools/gen_glweb.py from decompiled kotori.gfx.GLGraphics (web port py)\n" + out

    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(out_dir, "GLGraphics.java"), "w", encoding="utf-8") as f:
        f.write(out)

    glweb_src = """// GENERATED by tools/gen_glweb.py
package kotori.gfx;

/** Web port: every native GL entry point, implemented in JS as
 *  Java_kotori_gfx_GLWeb_<name with '_' -> '_1'> (see web/runtime.js). */
public final class GLWeb {
    private GLWeb() {
    }

""" + "\n".join(glweb) + "\n}\n"
    with open(os.path.join(out_dir, "GLWeb.java"), "w", encoding="utf-8") as f:
        f.write(glweb_src)

    os.makedirs(os.path.dirname(json_path), exist_ok=True)
    with open(json_path, "w", encoding="utf-8") as f:
        json.dump(names, f, indent=0)

    print("gen_glweb: %d GLWeb natives -> %s" % (len(names), out_dir))


if __name__ == "__main__":
    main()

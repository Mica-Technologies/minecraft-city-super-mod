"""
gen_common.py -- the small helpers the asset generators share: file contents, colours, vectors
and the UV rules every model follows.

Not run on its own. ``gen_cli.py`` holds the command lines (write, --check, --fragments) and
``sound_common.py`` the OGG writer.
"""
import io
import json
import math
import os


# ------------------------------------------------------------------------------------------
# File contents
# ------------------------------------------------------------------------------------------
def png(img):
    """The bytes of a PNG file."""
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def json_text(data):
    """JSON as every generated file has it: two-space indent and a last newline."""
    return json.dumps(data, indent=2) + "\n"


def json_bytes(data):
    return json_text(data).encode()


def write_json(path, data):
    """Writes a JSON file with LF line endings, creating its folder."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        fh.write(json_text(data))


def lang_lines(langs, entries):
    """The lang section ``--fragments`` prints, as a list of lines: every ``(key, {lang: name})``
    of ``entries``, language by language."""
    lines = ["# lang lines, one per language file under assets/csm/lang/", ""]
    for lang in langs:
        lines.append("## " + lang)
        lines += ["%s=%s" % (key, names[lang]) for key, names in entries]
        lines.append("")
    return lines


def names_of(*names):
    """A block's four names, one per language; a missing one fails here."""
    assert len(names) == 4
    return names


# ------------------------------------------------------------------------------------------
# Colours
# ------------------------------------------------------------------------------------------
def clamp(c):
    """A colour as whole numbers within 0..255, with as many channels as it came with."""
    return tuple(max(0, min(255, int(round(v)))) for v in c)


def shade(c, k):
    """``c`` times ``k``, as RGB."""
    return clamp(tuple(v * k for v in c[:3]))


def opaque(c):
    """``c`` clamped, as an opaque RGBA pixel."""
    return clamp(c[:3]) + (255,)


def offset(c, d):
    """``c`` with ``d`` added to each channel, as an opaque RGBA pixel."""
    return opaque([v + d for v in c[:3]])


# ------------------------------------------------------------------------------------------
# Vectors, as (x, y, z) tuples
# ------------------------------------------------------------------------------------------
def vadd(a, b):
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def vsub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def vmul(a, k):
    return (a[0] * k, a[1] * k, a[2] * k)


def vdot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def vcross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def vlen(a):
    return math.sqrt(vdot(a, a))


def vnorm(a):
    n = vlen(a) or 1e-9
    return (a[0] / n, a[1] / n, a[2] / n)


# ------------------------------------------------------------------------------------------
# UVs
# ------------------------------------------------------------------------------------------
def pingpong(x):
    """``x`` folded into 0..1, running up and then back down."""
    x = x % 2.0
    return x if x <= 1.0 else 2.0 - x


def sprite_uv(u, v):
    """An OBJ's UV into the sprite's middle half, mirrored: block textures live in an atlas with
    no wrap, and the border is where mip levels bleed. flip-v is on, so v is written inverted."""
    return (0.25 + 0.5 * pingpong(u), 1.0 - (0.25 + 0.5 * pingpong(v)))


def _span(a, b):
    """The window of a side from ``a`` to ``b``, moved into the cell it starts in; one that
    crosses into the next cell keeps its size and starts at 0."""
    shift = 16 * (min(a, b) // 16)
    if max(a, b) - shift > 16:
        return 0.0, min(16.0, abs(b - a))
    return a - shift, b - shift


def cell_uv(face, f, t):
    """The UV of one face of a box from ``f`` to ``t`` that may reach past its own cell."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    vy = _span(16 - y1, 16 - y0)
    if face == "north":
        u = _span(16 - x1, 16 - x0)
    elif face == "south":
        u = _span(x0, x1)
    elif face == "east":
        u = _span(16 - z1, 16 - z0)
    elif face == "west":
        u = _span(z0, z1)
    elif face == "up":
        u, vy = _span(x0, x1), _span(z0, z1)
    else:
        u, vy = _span(x0, x1), _span(16 - z1, 16 - z0)
    uv = [u[0], vy[0], u[1], vy[1]]
    if uv[0] == uv[2]:
        uv[2] = uv[0] + 0.01
    if uv[1] == uv[3]:
        uv[3] = uv[1] + 0.01
    return [round(v, 4) for v in uv]


def texture_keys(elements):
    """The texture keys a list of elements names, without their ``#``."""
    return {f["texture"][1:] for e in elements for f in e["faces"].values()}


def textured_model(elements, textures, particle, parent=None):
    """A block model whose particle texture is that of the key ``particle``."""
    model = {"textures": dict(textures, particle=textures[particle]), "elements": elements}
    return {"parent": parent, **model} if parent else model

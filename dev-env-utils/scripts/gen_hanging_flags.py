#!/usr/bin/env python3
"""The hanging flags (Signage; issue #435): the flag sheet and its catalogue, the two mount
blocks' models and blockstates, the item icons, and the lang lines.

    py -3 dev-env-utils/scripts/gen_hanging_flags.py            write everything
    py -3 dev-env-utils/scripts/gen_hanging_flags.py --check    fail on drift (see below)
    py -3 dev-env-utils/scripts/gen_hanging_flags.py --fragments  print the tab lines

The flag art
------------
Country and region flags come from flag-icons 7.2.3 (https://github.com/lipis/flag-icons, MIT
licence, copyright Panayiotis Lipiridis), its 4x3 SVG set. The archive is downloaded on first run
to `.tmp/flag-icons-7.2.3/` in the repository (gitignored) with a generic user agent, each SVG is
rasterised with resvg, and nothing of the archive but its licence is committed
(`assets/csm/flags/LICENSE-flag-icons.txt`, which ships in the jar beside the sheet).

A flag is hung by its hoist: the landscape drawing is stretched from 4:3 to 5:3 and transposed,
so the hoist is along the rod and the canton stays at the observer's top left, as flag protocol
has a flag hung vertically. The cloth is 3 wide by 5 high at 32 pixels a block: a 96 x 160 cell.

The sheet
---------
`textures/flags/flags.png`, 2048 x 2048, is a texture of its own, never stitched into the block
atlas: 20 x 12 cells of 98 x 162 (a one pixel gutter of the flag's own edge around each, so a
neighbour never bleeds in). The last cell is plain white, which the custom designs tint.
`flags/flags.json` lists every flag: id, English name, cell. **Ids and cells are a contract**:
worlds save the id, so never rename one; append new presets to EXTRA or LIVERIES and they take the
next free cells after a re-run (the order below is by group, then by name, and a new country
would shift cells, which only the sheet and the catalogue together care about).

Adding a preset
---------------
A drawn design: add an entry to LIVERIES with a function returning a 96 x 160 image. A flag
flag-icons has: add its code to EXTRA. Re-run, then commit the sheet and the catalogue.

--check compares the catalogue, models, blockstates, icons and lang lines with what this script
writes. The sheet itself is compared only when the flag-icons archive is already downloaded:
rasterising is exact for one resvg build, not across them.
"""

import io
import json
import os
import sys
import tarfile
import urllib.request

from PIL import Image, ImageDraw

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(REPO, "modules", "signage", "src", "main", "resources", "assets", "csm")
CACHE = os.path.join(REPO, ".tmp", "flag-icons-7.2.3")
ARCHIVE = "https://codeload.github.com/lipis/flag-icons/tar.gz/refs/tags/v7.2.3"

CELL_W, CELL_H = 96, 160
PAD = 1
COLS, ROWS = 20, 12
SHEET = 2048
WHITE_CELL = COLS * ROWS - 1

# The 193 members of the United Nations, by ISO 3166-1 alpha-2 code.
UN = """
dz ao bj bw bf bi cv cm cf td km cg cd ci dj eg gq er sz et ga gm gh gn gw ke ls lr ly mg mw ml mr
mu ma mz na ne ng rw st sn sc sl so za ss sd tz tg tn ug zm zw
af am az bh bd bt bn kh cn cy ge in id ir iq il jp jo kz kw kg la lb my mv mn mm np kp om pk ph qa
sa sg kr lk sy tj th tl tr tm ae uz vn ye
al ad at by be ba bg hr cz dk ee fi fr de gr hu is ie it lv li lt lu mt md mc me nl mk no pl pt ro
ru sm rs sk si es se ch ua gb
ag ar bs bb bz bo br ca cl co cr cu dm do ec sv gd gt gy ht hn jm mx ni pa py pe kn lc vc sr tt us
uy ve
au fj ki mh fm nr nz pw pg ws sb to tv vu
""".split()
assert len(UN) == 193 and len(set(UN)) == 193, len(UN)

# Observers, organisations, and the regions and territories a terminal or a stadium flies.
EXTRA = """
un eu va ps tw xk hk mo pr gl fo gi bm ky aw cw gg je im gb-eng gb-sct gb-wls gb-nir
""".split()

# Names flag-icons words differently from how a board or a list would.
NAMES = {
    "un": "United Nations", "eu": "European Union", "gb-eng": "England", "gb-sct": "Scotland",
    "gb-wls": "Wales", "gb-nir": "Northern Ireland", "va": "Vatican City",
    "kr": "South Korea", "kp": "North Korea", "ru": "Russia", "sy": "Syria", "la": "Laos",
    "md": "Moldova", "tz": "Tanzania", "ir": "Iran", "bo": "Bolivia", "ve": "Venezuela",
    "vn": "Vietnam", "bn": "Brunei", "fm": "Micronesia", "ps": "Palestine", "tw": "Taiwan",
    "cd": "Congo (Kinshasa)", "cg": "Congo (Brazzaville)", "ci": "Ivory Coast",
    "cv": "Cape Verde", "sz": "Eswatini", "mk": "North Macedonia", "tr": "Turkey",
    "gb": "United Kingdom", "us": "United States", "cz": "Czechia", "tl": "East Timor",
    "st": "Sao Tome and Principe", "cw": "Curacao", "mo": "Macau", "hk": "Hong Kong",
    "xk": "Kosovo",
}


# ------------------------------------------------------------------------------------------
# Drawn presets: CSM's four fictional airlines, as livery banners
# ------------------------------------------------------------------------------------------
def livery(field, ink, mark, emblem):
    img = Image.new("RGBA", (CELL_W, CELL_H), field + (255,))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, CELL_W, 13], fill=mark)
    d.rectangle([0, CELL_H - 8, CELL_W, CELL_H], fill=mark)
    d.rectangle([0, 14, CELL_W, 15], fill=ink)
    emblem(d, CELL_W // 2, 78, mark, ink, field)
    return img


def kestrel(d, cx, cy, mark, ink, field):
    # a falcon's swept wing: two chevrons
    for dy, colour in ((0, mark), (26, ink)):
        d.polygon([(cx - 34, cy - 22 + dy), (cx, cy - 46 + dy), (cx + 34, cy - 22 + dy),
                   (cx + 34, cy - 8 + dy), (cx, cy - 32 + dy), (cx - 34, cy - 8 + dy)],
                  fill=colour)
    d.ellipse([cx - 7, cy + 30, cx + 7, cy + 44], fill=mark)


def lantern(d, cx, cy, mark, ink, field):
    # a lantern: a cap, a lit body, a base
    d.rectangle([cx - 10, cy - 44, cx + 10, cy - 36], fill=mark)
    d.polygon([(cx - 26, cy - 30), (cx + 26, cy - 30), (cx + 20, cy + 26), (cx - 20, cy + 26)],
              fill=mark)
    d.polygon([(cx - 14, cy - 20), (cx + 14, cy - 20), (cx + 10, cy + 16), (cx - 10, cy + 16)],
              fill=field)
    d.ellipse([cx - 5, cy - 10, cx + 5, cy + 8], fill=ink)
    d.rectangle([cx - 16, cy + 30, cx + 16, cy + 38], fill=mark)


def willow(d, cx, cy, mark, ink, field):
    # a leaf on its stem
    d.ellipse([cx - 22, cy - 46, cx + 22, cy + 22], fill=mark)
    d.polygon([(cx - 2, cy - 40), (cx + 2, cy - 40), (cx + 2, cy + 44), (cx - 2, cy + 44)],
              fill=ink)
    for dy in (-22, -6, 10):
        d.line([(cx, cy + dy), (cx - 15, cy + dy - 11)], fill=field, width=2)
        d.line([(cx, cy + dy), (cx + 15, cy + dy - 11)], fill=field, width=2)


def saxton(d, cx, cy, mark, ink, field):
    # a compass star in a ring
    d.ellipse([cx - 34, cy - 34, cx + 34, cy + 34], outline=mark, width=4)
    d.polygon([(cx, cy - 44), (cx + 9, cy - 9), (cx + 44, cy), (cx + 9, cy + 9), (cx, cy + 44),
               (cx - 9, cy + 9), (cx - 44, cy), (cx - 9, cy - 9)], fill=ink)
    d.ellipse([cx - 5, cy - 5, cx + 5, cy + 5], fill=mark)


WHITE = (255, 255, 255)
LIVERIES = [
    # id, name, the drawing (the airlines are gen_transit_airport.py's AIRLINES)
    ("airline_kestrel", "Kestrel Air (livery)",
     lambda: livery((20, 32, 62), WHITE, (214, 92, 32), kestrel)),
    ("airline_lantern", "Lantern Airways (livery)",
     lambda: livery((112, 26, 34), (240, 186, 44), (240, 186, 44), lantern)),
    ("airline_willow", "WillowJet (livery)",
     lambda: livery((240, 242, 238), (40, 120, 66), (54, 146, 82), willow)),
    ("airline_saxton", "Saxton Airlines (livery)",
     lambda: livery((32, 84, 172), WHITE, (200, 206, 214), saxton)),
]


# ------------------------------------------------------------------------------------------
# The flag-icons source
# ------------------------------------------------------------------------------------------
def source(download=True):
    """The unpacked archive's folder, downloading it first if it is not there; None if it is not
    there and may not be fetched."""
    root = os.path.join(CACHE, "flag-icons-7.2.3")
    if os.path.isdir(os.path.join(root, "flags", "4x3")):
        return root
    if not download:
        return None
    os.makedirs(CACHE, exist_ok=True)
    request = urllib.request.Request(ARCHIVE, headers={"User-Agent": "flag-sheet-generator"})
    with urllib.request.urlopen(request, timeout=120) as response:
        data = response.read()
    with tarfile.open(fileobj=io.BytesIO(data), mode="r:gz") as tar:
        base = os.path.realpath(CACHE)
        for member in tar.getmembers():
            target = os.path.realpath(os.path.join(CACHE, member.name))
            if not (member.isfile() or member.isdir()) or not target.startswith(base + os.sep):
                continue
            tar.extract(member, CACHE)
    return root


def raster(root, code):
    """A flag's cell: its 4x3 drawing stretched to 5:3 and transposed (see the module doc)."""
    import resvg_py
    with open(os.path.join(root, "flags", "4x3", code + ".svg"), encoding="utf-8") as fh:
        svg = fh.read()
    png = bytes(resvg_py.svg_to_bytes(svg_string=svg, width=640, height=480))
    img = Image.open(io.BytesIO(png)).convert("RGBA")
    ground = Image.new("RGBA", img.size, (255, 255, 255, 255))
    ground.alpha_composite(img)
    img = ground.resize((CELL_H, CELL_W), Image.LANCZOS)
    return img.transpose(Image.TRANSPOSE)


def catalogue(root):
    """[(id, name)] in sheet order: the UN's members by name, the extras by name, the liveries.
    `root` None reads the names back from the committed catalogue instead."""
    if root is None:
        with open(os.path.join(ASSETS, "flags", "flags.json"), encoding="utf-8") as fh:
            return [(f["id"], f["name"]) for f in json.load(fh)["flags"]]
    with open(os.path.join(root, "country.json"), encoding="utf-8") as fh:
        names = {c["code"]: c["name"] for c in json.load(fh)}
    names.update(NAMES)
    for code in UN + EXTRA:
        if code not in names:
            sys.exit("flag-icons has no flag called " + code)
    out = sorted(((c, names[c]) for c in UN), key=lambda e: e[1])
    out += sorted(((c, names[c]) for c in EXTRA), key=lambda e: e[1])
    out += [(i, n) for i, n, _ in LIVERIES]
    assert len(out) < WHITE_CELL, len(out)
    assert len({i for i, _ in out}) == len(out)
    return out


def cell_origin(cell):
    return (cell % COLS) * (CELL_W + 2 * PAD) + PAD, (cell // COLS) * (CELL_H + 2 * PAD) + PAD


def sheet(root, flags):
    img = Image.new("RGBA", (SHEET, SHEET), (0, 0, 0, 0))
    drawn = {i: fn for i, _, fn in LIVERIES}

    def place(cell, art):
        x, y = cell_origin(cell)
        # the gutter: the art's own edge, one pixel out on every side
        wide = art.resize((CELL_W + 2 * PAD, CELL_H + 2 * PAD), Image.NEAREST)
        img.paste(wide, (x - PAD, y - PAD))
        img.paste(art, (x, y))

    for cell, (code, _) in enumerate(flags):
        place(cell, drawn[code]() if code in drawn else raster(root, code))
    place(WHITE_CELL, Image.new("RGBA", (CELL_W, CELL_H), (255, 255, 255, 255)))
    return img


# ------------------------------------------------------------------------------------------
# Models, blockstates, icons, lang
# ------------------------------------------------------------------------------------------
ROD_Y0, ROD_Y1 = 14.4, 15.6
ROD_Z0, ROD_Z1 = 7.4, 8.6

BLOCKS = [
    # registry name, half the rod's length in sixteenths past the cell, names (en, de, es, sv)
    ("hanging_flag_large", 16, ("Large Hanging Flag", "Große Hängefahne", "Bandera Colgante Grande",
                                "Stor Hängande Flagga")),
    ("hanging_flag_small", 8, ("Small Hanging Flag", "Kleine Hängefahne",
                               "Bandera Colgante Pequeña", "Liten Hängande Flagga")),
]
ITEMS = [
    ("flag_row_hanger", ("Flag Row Hanger", "Fahnenreihen-Aufhänger", "Colgador de Fila de Banderas",
                         "Flaggradshängare")),
]
LANG = {
    "csm.flag.title": ("Hanging Flag", "Hängefahne", "Bandera Colgante", "Hängande Flagga"),
    "csm.flag.search": ("Search", "Suchen", "Buscar", "Sök"),
    "csm.flag.custom": ("Custom design (overrides the flag when set)",
                        "Eigener Entwurf (ersetzt die Fahne, wenn gesetzt)",
                        "Diseño propio (sustituye a la bandera si se indica)",
                        "Egen design (ersätter flaggan när den är satt)"),
    "csm.flag.custom.hint": ("blue;stripe_top:white;circle:#FFCC00",
                             "blue;stripe_top:white;circle:#FFCC00",
                             "blue;stripe_top:white;circle:#FFCC00",
                             "blue;stripe_top:white;circle:#FFCC00"),
    "csm.flag.custom.bad": ("Not a design: %s", "Kein Entwurf: %s", "No es un diseño: %s",
                            "Ingen design: %s"),
    "csm.flag.save": ("Save", "Speichern", "Guardar", "Spara"),
    "csm.flag.page": ("%s of %s", "%s von %s", "%s de %s", "%s av %s"),
    "csm.flag.none": ("No flag matches", "Keine Fahne passt", "Ninguna bandera coincide",
                      "Ingen flagga matchar"),
    "csm.flag.cmd.set": ("Flag at %s, %s, %s set to %s", "Fahne bei %s, %s, %s auf %s gesetzt",
                         "Bandera en %s, %s, %s cambiada a %s", "Flaggan vid %s, %s, %s satt till %s"),
    "csm.flag.cmd.none": ("No hanging flag at %s, %s, %s", "Keine Hängefahne bei %s, %s, %s",
                          "No hay bandera colgante en %s, %s, %s",
                          "Ingen hängande flagga vid %s, %s, %s"),
    "csm.flag.cmd.unknown": ("No flag called %s (try /csm flag list)",
                             "Keine Fahne namens %s (siehe /csm flag list)",
                             "No hay bandera llamada %s (prueba /csm flag list)",
                             "Ingen flagga heter %s (prova /csm flag list)"),
    "csm.flag.row.placed": ("Hung %s flags, %s to %s", "%s Fahnen aufgehängt, %s bis %s",
                            "%s banderas colgadas, de %s a %s", "Hängde %s flaggor, %s till %s"),
    "csm.flag.row.blocked": ("No room to hang a flag there", "Dort ist kein Platz für eine Fahne",
                             "No hay sitio para colgar una bandera ahí",
                             "Ingen plats att hänga en flagga där"),
    "csm.flag.row.count": ("Flags in a row: %s", "Fahnen pro Reihe: %s", "Banderas por fila: %s",
                           "Flaggor per rad: %s"),
    "csm.flag.row.spacing": ("Spacing: %s blocks", "Abstand: %s Blöcke", "Separación: %s bloques",
                             "Avstånd: %s block"),
    "csm.flag.row.start": ("Next row starts at %s", "Nächste Reihe beginnt bei %s",
                           "La siguiente fila empieza en %s", "Nästa rad börjar vid %s"),
    "csm.flag.row.tip1": ("Use under a ceiling: hangs a row to your right",
                          "Unter einer Decke benutzen: hängt eine Reihe nach rechts",
                          "Úsalo bajo un techo: cuelga una fila a tu derecha",
                          "Använd under ett tak: hänger en rad åt höger"),
    "csm.flag.row.tip2": ("Sneak-use in the air: count. On a block: spacing",
                          "Schleichen + Benutzen in der Luft: Anzahl. Auf einem Block: Abstand",
                          "Agachado, al aire: cantidad. En un bloque: separación",
                          "Smyg + använd i luften: antal. På ett block: avstånd"),
    "csm.flag.row.tip3": ("Use on a flag to start from it. Small flag in the other hand: small",
                          "Auf eine Fahne anwenden, um dort zu beginnen. Kleine Fahne in der anderen Hand: klein",
                          "Úsalo en una bandera para empezar por ella. Bandera pequeña en la otra mano: pequeñas",
                          "Använd på en flagga för att börja där. Liten flagga i andra handen: små"),
}
LANGS = ("en_us", "de_de", "es_es", "sv_se")


def box(frm, to, tex, faces):
    return {"from": list(frm), "to": list(to),
            "faces": {f: {"texture": "#" + tex, "uv": [0, 0, 16, 2]} for f in faces}}


def rod_model(half):
    sides = ("north", "south", "up", "down")
    ends = ("east", "west")
    els = [box((8 - 8 - half, ROD_Y0, ROD_Z0), (8 + 8 + half, ROD_Y1, ROD_Z1), "rod",
               sides + ends)]
    # a collar at each end and the hanger eye in the middle
    for x in (-half + 0.2, 15.0 + half):
        els.append(box((x, ROD_Y0 - 0.3, ROD_Z0 - 0.3), (x + 0.8, ROD_Y1 + 0.3, ROD_Z1 + 0.3),
                       "rod", sides + ends))
    els.append(box((7.2, ROD_Y1, 7.2), (8.8, 16, 8.8), "rod", ("north", "south", "east", "west")))
    return {"parent": "block/block", "ambientocclusion": False,
            "textures": {"rod": "csm:blocks/signage/flag_rod",
                         "particle": "csm:blocks/signage/flag_rod"},
            "elements": els}


def blockstate(reg):
    return {"forge_marker": 1,
            "defaults": {"model": "csm:signage/" + reg},
            "variants": {"facing": {"north": {}, "east": {"y": 90}, "south": {"y": 180},
                                    "west": {"y": 270}}}}


def rod_texture():
    img = Image.new("RGBA", (16, 16), (54, 56, 60, 255))
    d = ImageDraw.Draw(img)
    for y in range(0, 16, 2):
        d.line([(0, y), (15, y)], fill=(74, 77, 82, 255))
    d.line([(0, 0), (15, 0)], fill=(96, 99, 104, 255))
    return img


def icon(kind):
    """A 32 x 32 item icon: a rod and its flag, small, or three in a row."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    rod = (74, 77, 82, 255)
    blue, white, red, gold = (40, 84, 170, 255), (240, 240, 236, 255), (196, 44, 48, 255), \
        (236, 186, 48, 255)

    def flag(x0, y0, w, h, a, b, c):
        d.rectangle([x0 - 1, y0 - 2, x0 + w, y0 - 1], fill=rod)
        third = w / 3.0
        d.rectangle([x0, y0, x0 + w - 1, y0 + h - 1], fill=b)
        d.rectangle([x0, y0, x0 + int(third) - 1, y0 + h - 1], fill=a)
        d.rectangle([x0 + w - int(third), y0, x0 + w - 1, y0 + h - 1], fill=c)

    if kind == "hanging_flag_large":
        flag(7, 4, 18, 26, blue, white, red)
    elif kind == "hanging_flag_small":
        flag(10, 6, 12, 18, blue, white, red)
    else:
        flag(1, 6, 9, 15, blue, white, red)
        flag(12, 6, 9, 15, red, gold, red)
        flag(23, 6, 8, 15, (30, 130, 76, 255), white, (30, 130, 76, 255))
        d.line([(0, 2), (31, 2)], fill=rod)
        for x in (5, 16, 27):
            d.line([(x, 2), (x, 4)], fill=rod)
    return img


def outputs(root):
    """{path under ASSETS: bytes} for everything but the sheet, and the catalogue list."""
    out = {}

    def js(path, obj):
        out[path] = (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode("utf-8")

    def png(path, img):
        buf = io.BytesIO()
        img.save(buf, "PNG", optimize=True)
        out[path] = buf.getvalue()

    flags = catalogue(root)
    js("flags/flags.json", {
        "source": "flag-icons 7.2.3 (MIT); liveries drawn by gen_hanging_flags.py",
        "sheet": SHEET, "cellWidth": CELL_W, "cellHeight": CELL_H, "pad": PAD, "columns": COLS,
        "white": WHITE_CELL,
        "flags": [{"id": i, "name": n, "cell": c} for c, (i, n) in enumerate(flags)]})
    for reg, half, _ in BLOCKS:
        js("blockstates/%s.json" % reg, blockstate(reg))
        js("models/block/signage/%s.json" % reg, rod_model(half))
        js("models/item/%s.json" % reg,
           {"parent": "item/generated", "textures": {"layer0": "csm:items/signage/" + reg}})
        png("textures/items/signage/%s.png" % reg, icon(reg))
    for reg, _ in ITEMS:
        js("models/item/%s.json" % reg,
           {"parent": "item/handheld", "textures": {"layer0": "csm:items/signage/" + reg}})
        png("textures/items/signage/%s.png" % reg, icon(reg))
    png("textures/blocks/signage/flag_rod.png", rod_texture())
    return out, flags


def lang_lines(i):
    lines = {}
    for reg, _, names in BLOCKS:
        lines["tile.%s.name" % reg] = names[i]
    for reg, names in ITEMS:
        lines["item.%s.name" % reg] = names[i]
    for key, text in LANG.items():
        lines[key] = text[i]
    return lines


def merge_lang(i, check):
    path = os.path.join(ASSETS, "lang", LANGS[i] + ".lang")
    with open(path, "rb") as fh:
        raw = fh.read()
    eol = b"\r\n" if b"\r\n" in raw else b"\n"
    lines = raw.decode("utf-8").replace("\r\n", "\n").split("\n")
    want = lang_lines(i)
    have = {ln.split("=", 1)[0]: ln for ln in lines if "=" in ln}
    stale = [k for k, v in want.items() if have.get(k) != "%s=%s" % (k, v)]
    if check:
        return ["%s: %s" % (LANGS[i], k) for k in stale]
    if not stale:
        return []
    kept = [ln for ln in lines if ln.split("=", 1)[0] not in want and ln != ""]
    kept += ["%s=%s" % kv for kv in want.items()]
    kept.sort()
    with open(path, "wb") as fh:
        fh.write(eol.join(ln.encode("utf-8") for ln in kept) + eol)
    return stale


def main(argv):
    if "--fragments" in argv:
        for reg, _, names in BLOCKS:
            print('    initTabBlock(new BlockHangingFlag("%s", %s)); // %s'
                  % (reg, "true" if reg.endswith("large") else "false", names[0]))
        print("    initTabItem(new ItemFlagRowHanger()); // %s" % ITEMS[0][1][0])
        return 0
    check = "--check" in argv
    root = source(download=not check)
    out, flags = outputs(root)
    sheet_path = os.path.join(ASSETS, "textures", "flags", "flags.png")
    drift = []
    for rel, data in sorted(out.items()):
        path = os.path.join(ASSETS, *rel.split("/"))
        old = None
        if os.path.exists(path):
            with open(path, "rb") as fh:
                old = fh.read()
        same = old is not None and (old.replace(b"\r\n", b"\n") == data
                                    if rel.endswith(".json") else old == data)
        if same:
            continue
        drift.append(rel)
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "wb") as fh:
                fh.write(data)
    if root is not None:
        img = sheet(root, flags)
        old = Image.open(sheet_path).convert("RGBA") if os.path.exists(sheet_path) else None
        if old is None or old.size != img.size or old.tobytes() != img.tobytes():
            drift.append("textures/flags/flags.png")
            if not check:
                os.makedirs(os.path.dirname(sheet_path), exist_ok=True)
                img.save(sheet_path, "PNG", optimize=True)
        licence = os.path.join(ASSETS, "flags", "LICENSE-flag-icons.txt")
        with open(os.path.join(root, "LICENSE"), "rb") as fh:
            text = fh.read().replace(b"\r\n", b"\n")
        if not os.path.exists(licence) or open(licence, "rb").read().replace(b"\r\n", b"\n") \
                != text:
            drift.append("flags/LICENSE-flag-icons.txt")
            if not check:
                with open(licence, "wb") as fh:
                    fh.write(text)
    elif not os.path.exists(sheet_path):
        drift.append("textures/flags/flags.png (missing; run without --check)")
    for i in range(len(LANGS)):
        drift += merge_lang(i, check)
    name = os.path.basename(__file__)
    if check:
        if drift:
            print("%s: out of date: %s" % (name, ", ".join(drift[:12])))
            return 1
        print("%s: up to date%s" % (name, "" if root else " (sheet not re-rendered: no archive)"))
        return 0
    print("%s: %d flags, wrote %d file(s)" % (name, len(flags), len(drift)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))

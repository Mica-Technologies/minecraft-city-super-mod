#!/usr/bin/env python3
"""Every asset the concrete masonry (CMU) sets ship.

Four finishes, each a block/stairs/slab/fence set: the textures, the five blockstates and the six
model files per set, from one catalogue. ``--check`` writes nothing and fails on drift.

    python dev-env-utils/scripts/gen_cmu.py
    python dev-env-utils/scripts/gen_cmu.py --check
    python dev-env-utils/scripts/gen_cmu.py --fragments   # lang and tab lines to paste

COURSING. A CMU is nominally 8 x 8 x 16 inches. At sixteen pixels to a roughly one-metre block that
is about 6.5 px long and 3.3 px high, which tiles badly. The pattern is drawn instead at 8 px long
and 4 px high -- two units across a block and four courses up it -- so it divides the block exactly
and repeats seamlessly in both directions. Alternate courses step half a unit, which is the running
bond every masonry wall is laid in and the single thing that stops the texture reading as tile.
"""

import os
import random
import sys

from PIL import Image, ImageDraw
import vanilla_stairs  # noqa: E402
from gen_common import lang_lines
import gen_cli

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
MODULE = os.path.join(REPO, "modules", "building", "src", "main", "resources", "assets", "csm")
TEX_DIR = os.path.join(MODULE, "textures", "blocks", "buildingmaterials", "cmu")
MODEL_DIR = os.path.join(MODULE, "models", "block", "buildingmaterials")
STATE_DIR = os.path.join(MODULE, "blockstates")

TEX_REF = "csm:blocks/buildingmaterials/cmu/%s"
MODEL_REF = "csm:buildingmaterials/%s"

SIZE = 16
UNIT_W = 8      # a masonry unit's length, in texture pixels
COURSE_H = 4    # a course's height
JOINT = (0, 0, 0, 0)  # the mortar joint is drawn as a colour per finish, not as a constant


# --------------------------------------------------------------------------------------------
# Finishes
# --------------------------------------------------------------------------------------------
#
# body      the face colour
# grain     how far each pixel may wander from the body colour (0 = flat)
# mortar    the joint, always paler and flatter than the unit
# speckle   (colour, chance) for an aggregate fleck, or None
# relief    how strongly the top edge of a unit catches light -- what makes split face look rough
# seed      an explicit, stable seed. Python's hash() is salted per process and cannot be used
#           for anything a --check has to reproduce

FINISHES = {
    "cmu_standard": dict(
        seed=20260925, body=(150, 148, 143), grain=10, mortar=(176, 174, 169), speckle=None, relief=6,
        lang=("Concrete Block", "Bloque de Hormigón", "Betonstein", "Betongblock")),
    "cmu_splitface": dict(
        seed=20260926, body=(142, 138, 130), grain=26, mortar=(172, 169, 163),
        speckle=((110, 106, 99), 0.18), relief=16,
        lang=("Split-Face Block", "Bloque de Cara Partida", "Spaltstein",
              "Spräckt Betongblock")),
    "cmu_groundface": dict(
        seed=20260927, body=(158, 152, 142), grain=8, mortar=(178, 174, 167),
        speckle=((196, 190, 178), 0.22), relief=4,
        lang=("Ground-Face Block", "Bloque Pulido", "Geschliffener Betonstein",
              "Slipat Betongblock")),
    "cmu_glazed": dict(
        seed=20260928, body=(214, 206, 186), grain=3, mortar=(186, 180, 166), speckle=None, relief=10,
        lang=("Glazed Block", "Bloque Vidriado", "Glasierter Betonstein",
              "Glaserat Betongblock")),
}

ORDER = ["cmu_standard", "cmu_splitface", "cmu_groundface", "cmu_glazed"]


def _shade(rng, colour, amount):
    if amount <= 0:
        return tuple(colour) + (255,)
    d = rng.randint(-amount, amount)
    return tuple(max(0, min(255, c + d)) for c in colour) + (255,)


def face_texture(name):
    """The side of a wall: units in running bond, with a mortar joint round each."""
    spec = FINISHES[name]
    rng = random.Random(spec["seed"])
    img = Image.new("RGBA", (SIZE, SIZE), tuple(spec["mortar"]) + (255,))
    px = img.load()

    for course in range(SIZE // COURSE_H):
        y0 = course * COURSE_H
        # Running bond: every other course steps half a unit, so no two head joints line up.
        offset = (UNIT_W // 2) if course % 2 else 0
        for unit in range(-1, SIZE // UNIT_W + 1):
            x0 = unit * UNIT_W + offset
            for y in range(y0 + 1, y0 + COURSE_H):
                for x in range(x0 + 1, x0 + UNIT_W):
                    if not (0 <= x < SIZE and 0 <= y < SIZE):
                        continue
                    colour = _shade(rng, spec["body"], spec["grain"])
                    if spec["speckle"] and rng.random() < spec["speckle"][1]:
                        colour = tuple(spec["speckle"][0]) + (255,)
                    # The top course of each unit catches the light; on split face this is the
                    # fractured edge and is what makes it read as rough rather than as noise.
                    if y == y0 + 1:
                        colour = _shade(rng, [min(255, c + spec["relief"])
                                              for c in colour[:3]], spec["grain"] // 2)
                    px[x, y] = colour
    return img


def top_texture(name):
    """The top of a wall: the units seen end on, each with its two cores."""
    spec = FINISHES[name]
    rng = random.Random(spec["seed"] + 7)
    img = Image.new("RGBA", (SIZE, SIZE), tuple(spec["mortar"]) + (255,))
    draw = ImageDraw.Draw(img)
    core = tuple(max(0, c - 34) for c in spec["body"]) + (255,)
    for unit in range(SIZE // UNIT_W):
        x0 = unit * UNIT_W
        for y in range(1, SIZE - 1):
            for x in range(x0 + 1, x0 + UNIT_W):
                img.putpixel((x, y), _shade(rng, spec["body"], spec["grain"]))
        # Two hollow cores per unit, which is what a concrete block actually is.
        for cx in (x0 + 2, x0 + 5):
            draw.rectangle([cx, 5, cx + 1, 10], fill=core)
    return img


# --------------------------------------------------------------------------------------------
# Blockstates and models
# --------------------------------------------------------------------------------------------

def _faces(name, tex_ref=TEX_REF, top_suffix="_top"):
    side, top = tex_ref % name, tex_ref % (name + top_suffix)
    return side, top


def blockstates(name, tex_ref=TEX_REF, top_suffix="_top"):
    """The five blockstates of a block/stairs/slab/fence set. ``tex_ref`` is the texture path
    pattern, which is how gen_masonry.py and gen_stucco.py reuse this; an empty ``top_suffix``
    puts the side texture on the top as well, for a finish that looks the same from every face."""
    side, top = _faces(name, tex_ref, top_suffix)
    three = {"bottom": top, "top": top, "side": side}
    return {
        name: {
            "forge_marker": 1,
            "defaults": {"model": "cube_bottom_top",
                         "textures": {"top": top, "bottom": top, "side": side,
                                      "particle": side}},
            "variants": {"inventory": [{}], "normal": [{}]},
        },
        name + "_slab_double": {
            "forge_marker": 1,
            "defaults": {"model": "cube_bottom_top",
                         "textures": {"top": top, "bottom": top, "side": side,
                                      "particle": side}},
            "variants": {"variant": {"default": {}}, "inventory": [{}], "normal": [{}]},
        },
        name + "_slab": {
            "forge_marker": 1,
            "defaults": {"model": "half_slab", "textures": dict(three)},
            "variants": {
                "half": {"bottom": {}, "top": {"model": MODEL_REF % (name + "_slab_top")}},
                "variant": {"default": {}},
                "inventory": [{}], "normal": [{}],
            },
        },
        name + "_stairs": {
            "forge_marker": 1,
            "defaults": {"model": "stairs", "textures": dict(three)},
            "variants": dict(
                vanilla_stairs.forge_variants("stairs",
                                              MODEL_REF % (name + "_stairs_inner"),
                                              MODEL_REF % (name + "_stairs_outer")),
                inventory=[{}], normal=[{}]),
        },
        name + "_fence": {
            "variants": {"inventory": {"model": MODEL_REF % (name + "_fence_inventory")}},
            "multipart": [
                {"apply": {"model": MODEL_REF % (name + "_fence_post")}},
                {"when": {"north": "true"},
                 "apply": {"model": MODEL_REF % (name + "_fence"), "uvlock": True}},
                {"when": {"south": "true"},
                 "apply": {"model": MODEL_REF % (name + "_fence"), "y": 180, "uvlock": True}},
                {"when": {"west": "true"},
                 "apply": {"model": MODEL_REF % (name + "_fence"), "y": 270, "uvlock": True}},
                {"when": {"east": "true"},
                 "apply": {"model": MODEL_REF % (name + "_fence"), "y": 90, "uvlock": True}},
            ],
        },
    }


def models(name, tex_ref=TEX_REF, top_suffix="_top"):
    side, top = _faces(name, tex_ref, top_suffix)
    three = {"bottom": top, "top": top, "side": side}
    fence = {"texture": side, "particle": side}
    return {
        name + "_fence": {"parent": "block/fence_side", "textures": dict(fence)},
        name + "_fence_inventory": {"parent": "block/fence_inventory", "textures": dict(fence)},
        name + "_fence_post": {"parent": "block/fence_post", "textures": dict(fence)},
        name + "_slab_top": {"parent": "block/upper_slab", "textures": dict(three)},
        name + "_stairs_inner": {"parent": "block/inner_stairs", "textures": dict(three)},
        name + "_stairs_outer": {"parent": "block/outer_stairs", "textures": dict(three)},
    }


# --------------------------------------------------------------------------------------------
# Writing
# --------------------------------------------------------------------------------------------

def for_sets(make, names, *args, **kwargs):
    """``models`` or ``blockstates`` of several sets together."""
    out = {}
    for name in names:
        out.update(make(name, *args, **kwargs))
    return out


def write_all(tex_dir, model_dir, state_dir):
    textures = {}
    for name in ORDER:
        textures[name] = face_texture(name)
        textures[name + "_top"] = top_texture(name)
    return gen_cli.write_folders([
        ("tex", tex_dir, TEX_DIR, textures),
        ("model", model_dir, MODEL_DIR, for_sets(models, ORDER)),
        ("state", state_dir, STATE_DIR, for_sets(blockstates, ORDER))])


LANGS = ("en_us", "es_es", "de_de", "sv_se")
# The variants the set base class generates, and what each is called after the set's own name.
VARIANTS = [("", ""), ("_stairs", " Stairs"), ("_slab", " Slab"),
            ("_slab_double", " Double Slab"), ("_fence", " Fence")]
VARIANT_WORDS = {
    "en_us": {"_stairs": "Stairs", "_slab": "Slab", "_slab_double": "Double Slab",
              "_fence": "Fence"},
    "es_es": {"_stairs": "Escaleras", "_slab": "Losa", "_slab_double": "Losa Doble",
              "_fence": "Valla"},
    "de_de": {"_stairs": "Treppe", "_slab": "Stufe", "_slab_double": "Doppelstufe",
              "_fence": "Zaun"},
    "sv_se": {"_stairs": "Trappa", "_slab": "Platta", "_slab_double": "Dubbelplatta",
              "_fence": "Staket"},
}


def lang_entries():
    """(lang key, per-language name) for every block a CMU set registers."""
    out = []
    for name in ORDER:
        base = dict(zip(LANGS, FINISHES[name]["lang"]))
        for suffix, _ in VARIANTS:
            key = "tile.%s%s.name" % (name, suffix)
            names = {}
            for lang in LANGS:
                names[lang] = (base[lang] if not suffix
                               else "%s %s" % (base[lang], VARIANT_WORDS[lang][suffix]))
            out.append((key, names))
    return out


def tab_line(name, display, settings="MASONRY"):
    """The registration of a set. ``settings`` names a CsmBlockSettings constant of the tab."""
    return ('    initTabBlock(new BlockSetFactory("%s", %s)); // %s Set (Block, Fence, Slab, Stairs)'
            % (name, settings, display))


def fragments():
    lines = lang_lines(LANGS, lang_entries())
    lines.append("# tab registration, in CsmTabBuildingMaterials, AFTER the metal sets")
    lines.append("")
    for name in ORDER:
        lines.append(tab_line(name, FINISHES[name]["lang"][0]))
    return "\n".join(lines)


def main():
    roots = {"tex": TEX_DIR, "model": MODEL_DIR, "state": STATE_DIR}
    return gen_cli.folders_main(__doc__, "CMU", roots, write_all, fragments)


if __name__ == "__main__":
    sys.exit(main())

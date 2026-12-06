#!/usr/bin/env python3
"""The Lighting tab's general wall packs (#401): the outdoor wall-mounted box light of every
loading dock, alley and parking lot, in the four lamps it has been sold with.

    python dev-env-utils/scripts/gen_wall_packs.py
    python dev-env-utils/scripts/gen_wall_packs.py --check
    python dev-env-utils/scripts/gen_wall_packs.py --fragments   # tab lines to paste

One housing for all four, the Outdoor Emergency Wall Pack's (gen_emergency_lighting.py): a dark
bronze box against the wall with the ribbed prismatic lens across the lower front. Only the lens
changes with the lamp, off and lit:

  * mercury vapour -- blue-white, the cold green-blue cast of an old MV lamp
  * high-pressure sodium -- amber-orange
  * metal halide -- neutral white
  * LED -- cool white, the emitter rows showing through a clear lens

They are ordinary bright lights (BlockBrightLightFactory): light level 15 and Core's light-up air
under them while on, the four-state redstone and manual switching, and the lit lens swapped in on
states 1 and 3. HID lamps take minutes to reach full output, but no light in this tab models that
warm-up, so these come on at once as the rest do. The lens is drawn unshaded, so a lit lens
reads as the light source from every side.

Every model faces north with its back against the wall at z = 16, as the emergency pack does;
AbstractBrightLight places a light with its back to the wall the player was looking at.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import life_safety_gen_common as lc  # noqa: E402

REPO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ASSETS = os.path.join(REPO, "modules", "lighting", "src", "main", "resources", "assets", "csm")

C = lc.Catalogue("gen_wall_packs.py", "lighting/wallpacks", "lighting/wallpacks", assets=ASSETS)
TAB = "CsmTabLighting"

#: The emergency pack's bronze.
BRONZE = (74, 60, 44)

#: lamp key: (registry suffix, lens off, lens lit, names in en/de/es/sv)
LAMPS = [
    ("mercury_vapor", (150, 164, 166), (206, 230, 255), (
        "Wall Pack (Mercury Vapor)", "Außenwandleuchte (Quecksilberdampf)",
        "Aplique exterior (vapor de mercurio)", "Utomhusvägglampa (kvicksilverånga)")),
    ("hps", (168, 158, 140), (255, 166, 74), (
        "Wall Pack (High-Pressure Sodium)", "Außenwandleuchte (Natriumdampf-Hochdruck)",
        "Aplique exterior (sodio de alta presión)", "Utomhusvägglampa (högtrycksnatrium)")),
    ("metal_halide", (166, 166, 160), (252, 249, 238), (
        "Wall Pack (Metal Halide)", "Außenwandleuchte (Halogen-Metalldampf)",
        "Aplique exterior (halogenuros metálicos)", "Utomhusvägglampa (metallhalogen)")),
    ("led", (142, 148, 154), (234, 244, 255), (
        "Wall Pack (LED)", "Außenwandleuchte (LED)",
        "Aplique exterior (LED)", "Utomhusvägglampa (LED)")),
]


@C.texture("housing_bronze")
def housing():
    return lc.fill(BRONZE, grain=3, seed=20)


def prism(base, lit, seed):
    """The ribbed prismatic lens of the emergency pack: a rib every third row. Lit, the ribs
    are brighter than the glass between them, the way a refractor catches its lamp."""
    def draw():
        img = lc.fill(base, grain=2, seed=seed)
        for y in range(0, 16, 3):
            lc.rect(img, 0, y, 16, y + 1, lc.shade(base, 1.08 if lit else 0.8))
        if lit:
            # the arc tube's hot band, across the middle of the lens
            lc.rect(img, 0, 7, 16, 9, lc.clamp(tuple(v * 0.5 + 255 * 0.5 for v in base)))
        return img
    return draw


def led_lens(base, lit, seed):
    """A clear lens over rows of LED emitters: dark dots off, bright points lit."""
    def draw():
        img = lc.fill(base, grain=2, seed=seed)
        dot = (255, 255, 255) if lit else lc.shade(base, 0.62)
        for y in (3, 7, 11):
            for x in range(1, 16, 3):
                lc.rect(img, x, y, x + 2, y + 2, dot)
        return img
    return draw


def register_textures():
    for i, (key, off, on, _names) in enumerate(LAMPS):
        make = led_lens if key == "led" else prism
        C.texture("lens_%s_off" % key)(make(off, False, 60 + 2 * i))
        C.texture("lens_%s_on" % key)(make(on, True, 61 + 2 * i))


def unshaded(element):
    element["shade"] = False
    return element


def elements():
    """The emergency pack's housing (gen_emergency_lighting.py, "outdoor wall pack")."""
    return [lc.box([3, 7, 10], [13, 12, 16], "body"),
            lc.box([3, 2, 12], [13, 7, 16], "body"),
            lc.box([3.5, 2.5, 10], [12.5, 7, 12], "body", faces=("east", "west", "down")),
            unshaded(lc.box([3.6, 2.6, 9.9], [12.4, 7, 10], "lens", faces=("north",)))]


#: The emergency pack's box, in block units.
BOX = (0.1875, 0.125, 0.5625, 0.8125, 0.75, 1.0)


def wall_pack(key, names):
    reg = "wall_pack_%s" % key
    off, on = C.T("lens_%s_off" % key), C.T("lens_%s_on" % key)
    tex = {"body": C.T("housing_bronze"), "lens": off, "particle": C.T("housing_bronze")}
    state = lc.facing_state(C.M(reg), {
        "state": {str(s): {"textures": {"lens": on if s in (1, 3) else off}} for s in range(4)}})
    java = 'new BlockBrightLightFactory("%s", new AxisAlignedBB(%s), 0)' % (
        reg, ", ".join("%.6f" % v for v in BOX))
    C.add(reg, java, names, {reg: lc.model(tex, elements())}, state, tab=TAB)
    C.as_multipart(reg)


register_textures()
for lamp_key, _off, _on, lamp_names in LAMPS:
    wall_pack(lamp_key, lamp_names)


if __name__ == "__main__":
    sys.exit(C.main())

#!/usr/bin/env python3
"""Backs for the flat ceiling speakers of the Technology tab.

    python dev-env-utils/scripts/gen_speaker_backs.py
    python dev-env-utils/scripts/gen_speaker_backs.py --check

The twenty flat speaker models (Atlas, Bose, Four Jay, JBL Control and Valcom under
models/block/technology/shared_models/) are a card a hundredth of a pixel thick whose north face
wears a photograph of the speaker. This gives the card a back, so the speaker is not see-through
from above or behind:

- **a texture** ``<front>_back.png`` for each of the 28 fronts: the front's outline (its opaque
  texels, with any hole inside the outline filled) in one flat colour taken from the speaker's
  rim, 64 px. Alpha is 0 or 255, and the clear texels carry the same colour, so a mip level does
  not blend a dark fringe into the edge;
- **the models**: the south face wears ``#back``, mirrored (uv 16..0) because it is seen from the
  other side, so an outline that is off centre (valcom_speaker_8 fills the right half) lies
  exactly behind its front. The four edge faces mapped a zero-area strip and are dropped;
- **the blockstates**: ``back`` in the defaults' textures of all 28.

The models and blockstates are hand-made files, so they are edited as text: every other line
keeps its formatting, and a second run changes nothing. A run fails if a blockstate anywhere in
the repo draws one of these models without being in the list, since it would show a missing
texture. Needs Pillow and numpy.
"""
import argparse
import glob
import io
import json
import os
import re
import sys

import numpy as np
from PIL import Image

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(REPO, "modules", "technology", "src", "main", "resources", "assets", "csm")
TEXTURES = "textures/blocks/technology"
MODELS = "models/block/technology/shared_models"

SIZE = 64
OPAQUE = 100        # a front texel more opaque than this is part of the speaker

MODEL_NAMES = (["atlas_speaker_%d" % i for i in range(1, 6)]
               + ["bose_speaker_1", "bose_speaker_2", "fourjay_speaker_1", "fourjay_speaker_2",
                  "jbl_control_speaker", "jbl_control_speaker_black"]
               + ["valcom_speaker_%d" % i for i in range(1, 10)])

STATES = (["atls%d" % i for i in range(1, 6)] + ["bose1", "bose2"]
          + ["%s_speaker_%s" % (m, c) for m in ("altec_lansing", "boston_acoustics", "polk_audio")
             for c in ("black", "white")]
          + ["bosch_speaker_1", "bosch_speaker_2", "fjs1", "fjs2", "jblc1", "jblc2"]
          + ["vcs%d" % i for i in range(1, 10)])

# How far in from the outline the body colour is read, in front texels: a ceiling plate has a
# wide flat margin round its grille, a small speaker only a rim, the Boston Acoustics a hairline.
PLATE_BAND = (4, 12)
RIM_BAND = (2, 4)
BANDS = {"boston_acoustics_speaker_black": (1, 2), "boston_acoustics_speaker_white": (1, 2),
         "valcom_speaker_8": (1, 3)}


# ------------------------------------------------------------------------------------------
# Textures
# ------------------------------------------------------------------------------------------
def outline(front):
    """The front's silhouette as a boolean array, holes inside it filled: everything the clear
    area round the edge of the picture cannot reach."""
    solid = np.asarray(front)[..., 3] > OPAQUE
    clear = np.pad(~solid, 1, constant_values=True)
    outside = np.zeros_like(clear)
    outside[0, :] = outside[-1, :] = outside[:, 0] = outside[:, -1] = True
    while True:
        grown = outside.copy()
        grown[1:] |= outside[:-1]
        grown[:-1] |= outside[1:]
        grown[:, 1:] |= outside[:, :-1]
        grown[:, :-1] |= outside[:, 1:]
        grown &= clear
        if (grown == outside).all():
            break
        outside = grown
    return ~outside[1:-1, 1:-1]


def eroded(mask, n):
    m = np.pad(mask, 1)
    for _ in range(n):
        k = m.copy()
        k[1:] &= m[:-1]
        k[:-1] &= m[1:]
        k[:, 1:] &= m[:, :-1]
        k[:, :-1] &= m[:, 1:]
        k[0] = k[-1] = False
        k[:, 0] = k[:, -1] = False
        m = k
    return m[1:-1, 1:-1]


def body_colour(name, front, mask):
    """The median colour of the rim (or of the plate round the grille)."""
    plate = mask.sum() > 0.6 * mask.size
    lo, hi = BANDS.get(name, PLATE_BAND if plate else RIM_BAND)
    band = eroded(mask, lo) & ~eroded(mask, hi)
    rgb = np.asarray(front)[..., :3][band]
    return tuple(int(v) for v in np.median(rgb, axis=0))


def back(name, front):
    """The back texture, drawn the same way round as the front."""
    mask = outline(front)
    k = mask.shape[0] // SIZE
    assert mask.shape == (SIZE * k, SIZE * k), name
    cover = mask.reshape(SIZE, k, SIZE, k).sum(axis=(1, 3))
    out = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    out[..., :3] = body_colour(name, front, mask)
    out[..., 3] = np.where(cover * 2 >= k * k, 255, 0)
    return Image.fromarray(out, "RGBA")


# ------------------------------------------------------------------------------------------
# Models and blockstates, as text
# ------------------------------------------------------------------------------------------
_FACE = r'(?m)^([ \t]*)"%s": \{[^{}\n]*\}(,?)[ \t]*(\r?\n)'


def model_text(text):
    for f in ("east", "west", "up", "down"):
        text = re.sub(_FACE % f, "", text)
    return re.sub(_FACE % "south",
                  lambda m: '%s"south": {"uv": [16, 0, 0, 16], "texture": "#back"}%s'
                            % (m.group(1), m.group(3)), text)


def check_model(name, data):
    faces = data["elements"][0]["faces"]
    assert len(data["elements"]) == 1 and faces == {
        "north": {"uv": [0, 0, 16, 16], "texture": "#0"},
        "south": {"uv": [16, 0, 0, 16], "texture": "#back"}}, name


def state_text(text, texture):
    if '"back"' in text:
        return text
    return re.sub(r'(?m)^([ \t]*)("0": "[^"]*")(\r?\n)',
                  lambda m: '%s%s,%s%s"back": "%s_back"%s'
                            % (m.group(1), m.group(2), m.group(3), m.group(1), texture,
                               m.group(3)), text, count=1)


def users():
    """The blockstates and models in every tree that name one of the speaker models."""
    names = re.compile(r'shared_models/(?:%s)"' % "|".join(MODEL_NAMES))
    roots = [os.path.join(REPO, "src")] + glob.glob(os.path.join(REPO, "modules", "*", "src"))
    for root in roots:
        for path in glob.glob(os.path.join(root, "main", "resources", "assets", "**", "*.json"),
                              recursive=True):
            with open(path, encoding="utf-8") as fh:
                if names.search(fh.read()):
                    yield path


def read(rel):
    with open(os.path.join(ASSETS, rel), encoding="utf-8", newline="") as fh:
        return fh.read()


def outputs():
    """Every file this owns: path under assets -> its text, or its picture."""
    known = {os.path.normcase(os.path.join(ASSETS, "blockstates", s + ".json")) for s in STATES}
    strangers = [p for p in users() if os.path.normcase(os.path.abspath(p)) not in known]
    if strangers:
        raise SystemExit("these draw a speaker model without a back texture; add them:\n  "
                         + "\n  ".join(strangers))
    out = {}
    for name in MODEL_NAMES:
        rel = "%s/%s.json" % (MODELS, name)
        out[rel] = model_text(read(rel))
        check_model(name, json.loads(out[rel]))
    for state in STATES:
        rel = "blockstates/%s.json" % state
        text = read(rel)
        texture = json.loads(text)["defaults"]["textures"]["0"]
        out[rel] = state_text(text, texture)
        assert json.loads(out[rel])["defaults"]["textures"]["back"] == texture + "_back", state
        name = texture.rsplit("/", 1)[1]
        front = Image.open(os.path.join(ASSETS, TEXTURES, name + ".png")).convert("RGBA")
        out["%s/%s_back.png" % (TEXTURES, name)] = back(name, front)
    return out


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    stale = []
    for rel, want in sorted(outputs().items()):
        path = os.path.join(ASSETS, rel)
        if isinstance(want, str):
            same = read(rel) == want
        else:
            same = (os.path.exists(path)
                    and Image.open(path).convert("RGBA").tobytes() == want.tobytes())
        if same:
            continue
        stale.append(rel)
        if args.check:
            continue
        if isinstance(want, str):
            with open(path, "w", encoding="utf-8", newline="") as fh:
                fh.write(want)
        else:
            buf = io.BytesIO()
            want.save(buf, "PNG", optimize=True)
            with open(path, "wb") as fh:
                fh.write(buf.getvalue())
    if args.check and stale:
        print("out of date (re-run without --check):\n  " + "\n  ".join(stale))
        return 1
    print("gen_speaker_backs.py: %s" % ("up to date" if not stale else
                                        "wrote %d files" % len(stale)))
    return 0


if __name__ == "__main__":
    sys.exit(main())

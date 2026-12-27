"""Vanilla's stairs rotation table (``oak_stairs.json``), for every generator that writes stairs.

A stairs block has forty drawn states from three models: straight, inner corner and outer corner.
The turns cannot be split into one blockstate property each. A left-hand corner turns a further
quarter, an upside-down one flips and turns differently again, and Forge does not add the
rotations of separate property variants together -- the last one wins. So every state is written
out whole.
"""

FACING_TURN = (("east", 0), ("south", 90), ("west", 180), ("north", 270))
HALVES = ("bottom", "top")
SHAPES = ("straight", "inner_left", "inner_right", "outer_left", "outer_right")


def rotation(turn, half, shape):
    """``(x, y)`` for a stair whose facing alone is worth ``turn`` degrees."""
    if half == "bottom":
        return 0, (turn - 90) % 360 if shape.endswith("_left") else turn
    return 180, (turn + 90) % 360 if shape.endswith("_right") else turn


def forge_variants(straight, inner, outer):
    """The forty whole-state entries of a Forge format blockstate, each uv-locked where turned."""
    models = {"straight": straight, "inner": inner, "outer": outer}
    out = {}
    for facing, turn in FACING_TURN:
        for half in HALVES:
            for shape in SHAPES:
                x, y = rotation(turn, half, shape)
                entry = {"model": models[shape.split("_")[0]]}
                if x:
                    entry["x"] = x
                if y:
                    entry["y"] = y
                if x or y:
                    entry["uvlock"] = True
                out["facing=%s,half=%s,shape=%s" % (facing, half, shape)] = [entry]
    return out

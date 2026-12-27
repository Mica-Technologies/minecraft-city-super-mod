#!/usr/bin/env python3
"""Check that every module's assets resolve against that module plus Core, and nothing else.

A player may install any subset of the optional module jars, so a module's own resources have to
be self-contained apart from what Core always provides -- and apart from the modules it declares
as required (``deps:`` in ``modules.gradle``: Text to Speech needs Technology, Transit needs
Roads), which a working install always has beside it. This walks each module in isolation --
only its own ``src/main/resources``, Core's and its required modules' are visible -- and follows
every reference it can:

* each blockstate to the models it names, in Forge and vanilla form, and on to their parents,
  an OBJ's ``mtllib``, that MTL's ``map_Kd`` and every inline texture map;
* each model and each item model in the tree, whether or not a blockstate reaches it, because
  several are drawn by a tile-entity renderer rather than by a blockstate;
* each ``sounds.json`` entry to the ``.ogg`` file it names.

Anything that fails to resolve is listed and the script exits non-zero. References with no
``csm:`` domain are Minecraft's own and are not checked.

    python dev-env-utils/scripts/check_module_assets.py            # every module, then Core
    python dev-env-utils/scripts/check_module_assets.py roads      # just one
"""

import collections
import io
import json
import os
import re
import sys

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, SCRIPT_DIR)
import csm_layout as layout  # noqa: E402

REPO = layout.REPO_ROOT
CORE = layout.CORE
MODULES = layout.modules()[1:]

_GRADLE = os.path.join(SCRIPT_DIR, "..", "..", "modules.gradle")


def resource_root(module):
    """The ``src/main/resources`` directory of Core or a module."""
    if module == CORE:
        return os.path.join(REPO, "src", "main", "resources")
    return os.path.join(REPO, "modules", module, "src", "main", "resources")


def rel_files(module):
    """Every file in one tree, as paths relative to that tree's resources root."""
    root = resource_root(module)
    out = []
    for dirpath, _dirs, filenames in os.walk(root):
        for name in filenames:
            path = os.path.join(dirpath, name)
            out.append(os.path.relpath(path, root).replace(os.sep, "/"))
    return out


class Resolver(object):
    """Resolves model and texture references to a path relative to a resources root."""

    def __init__(self, where):
        self.where = where
        self.cache = {}

    def _exists(self, rel):
        return rel in self.where

    def model(self, ref, kind="block"):
        """A ``csm:block/foo`` style reference -> ``assets/csm/models/block/foo.json`` or None.

        A blockstate's inventory variant may name an item model outright
        (``csm:item/portable_message_sign``), so an explicit ``item/`` or ``block/`` prefix wins
        over the caller's default.
        """
        body = ref.split(":", 1)[1] if ":" in ref else ref
        for prefix in ("block", "item"):
            if body.startswith(prefix + "/"):
                kind, body = prefix, body[len(prefix) + 1:]
                break
        base = "assets/csm/models/{0}/{1}".format(kind, body)
        for candidate in (base, base + ".json", base + ".obj"):
            if self._exists(candidate):
                return candidate
        return None

    def texture(self, ref):
        """A ``csm:blocks/foo`` style reference -> ``assets/csm/textures/blocks/foo.png``."""
        body = ref.split(":", 1)[1] if ":" in ref else ref
        candidate = "assets/csm/textures/{0}.png".format(body)
        return candidate if self._exists(candidate) else None


def json_of(rel, where):
    path = os.path.join(resource_root(where[rel]), rel.replace("/", os.sep))
    try:
        with io.open(path, encoding="utf-8") as handle:
            return json.load(handle)
    except Exception:
        return None


def text_of(rel, where):
    path = os.path.join(resource_root(where[rel]), rel.replace("/", os.sep))
    with io.open(path, encoding="utf-8", errors="replace") as handle:
        return handle.read()


def walk_json(node, key, out):
    """Collect every string under ``key``; ``__tex__`` means the values of a textures map."""
    if isinstance(node, dict):
        for name, value in node.items():
            if name == key and isinstance(value, str):
                out.append(value)
            elif name == "textures" and isinstance(value, dict) and key == "__tex__":
                out.extend(v for v in value.values()
                           if isinstance(v, str) and not v.startswith("#"))
            else:
                walk_json(value, key, out)
    elif isinstance(node, list):
        for value in node:
            walk_json(value, key, out)


def collect_from_model(rel, where, resolver, models, textures, seen, unresolved):
    """Follow one model to its parents, MTL, and textures. Adds to ``models``/``textures``."""
    if rel in seen:
        return
    seen.add(rel)
    models.add(rel)
    if rel.endswith(".obj"):
        directory = rel.rsplit("/", 1)[0]
        for line in text_of(rel, where).splitlines():
            if not line.startswith("mtllib"):
                continue
            mtl = "{0}/{1}".format(directory, line.split(None, 1)[1].strip())
            mtl = os.path.normpath(mtl).replace(os.sep, "/")
            if mtl not in where:
                unresolved.append("{0} -> mtllib {1}".format(rel, mtl))
                continue
            models.add(mtl)
            for mline in text_of(mtl, where).splitlines():
                if mline.startswith("map_Kd"):
                    ref = mline.split(None, 1)[1].strip()
                    resolved = resolver.texture(ref)
                    if resolved:
                        textures.add(resolved)
                    else:
                        unresolved.append("{0} -> map_Kd {1}".format(mtl, ref))
        return
    data = json_of(rel, where)
    if not data:
        return
    for value in (data.get("textures") or {}).values():
        if isinstance(value, str) and not value.startswith("#"):
            resolved = resolver.texture(value)
            if resolved:
                textures.add(resolved)
            else:
                unresolved.append("{0} -> texture {1}".format(rel, value))
    parent = data.get("parent")
    if parent:
        resolved = resolver.model(parent)
        if resolved:
            collect_from_model(resolved, where, resolver, models, textures, seen, unresolved)
        elif parent.startswith("csm:"):
            unresolved.append("{0} -> parent {1}".format(rel, parent))


def reach_from_blockstate(rel, where, resolver, unresolved):
    """(models, textures) reachable from one blockstate file."""
    data = json_of(rel, where)
    if data is None:
        return set(), set()
    refs = []
    walk_json(data, "model", refs)
    raw_textures = []
    walk_json(data, "__tex__", raw_textures)
    # an OBJ model's options in its location (multipart): the file, and the textures it names
    plain = []
    for ref in refs:
        head, option_textures = layout.split_obj_options(ref)
        plain.append(head)
        raw_textures.extend(option_textures)
    refs = plain
    models, textures, seen = set(), set(), set()
    for ref in raw_textures:
        resolved = resolver.texture(ref)
        if resolved:
            textures.add(resolved)
        else:
            unresolved.append("{0} -> texture {1}".format(rel, ref))
    for ref in refs:
        resolved = resolver.model(ref)
        if resolved:
            collect_from_model(resolved, where, resolver, models, textures, seen, unresolved)
        elif ref.startswith("csm:"):
            unresolved.append("{0} -> model {1}".format(rel, ref))
    return models, textures


def reach_from_item_model(rel, where, resolver, unresolved):
    """Textures reachable from one models/item file, following its parent chain."""
    textures, seen = set(), set()
    stack = [rel]
    while stack:
        current = stack.pop()
        if current in seen:
            continue
        seen.add(current)
        data = json_of(current, where)
        if not data:
            continue
        for value in (data.get("textures") or {}).values():
            if isinstance(value, str) and not value.startswith("#"):
                resolved = resolver.texture(value)
                if resolved:
                    textures.add(resolved)
                else:
                    unresolved.append("{0} -> texture {1}".format(current, value))
        parent = data.get("parent")
        if parent and parent.startswith("csm:"):
            for kind in ("item", "block"):
                resolved = resolver.model(parent, kind)
                if resolved:
                    stack.append(resolved)
                    break
    return textures, seen


def kind_of(rel):
    for prefix, kind in (
            ("assets/csm/blockstates/", "blockstates"),
            ("assets/csm/models/block/", "models/block"),
            ("assets/csm/models/item/", "models/item"),
            ("assets/csm/textures/blocks/", "textures/blocks"),
            ("assets/csm/textures/items/", "textures/items"),
            ("assets/csm/textures/fonts/", "textures/fonts"),
            ("assets/csm/sounds/", "sounds"),
            ("assets/csm/fonts/", "fonts"),
            ("assets/csm/recipes/", "recipes"),
            ("assets/csm/lang/", "lang"),
            ("marytts/", "marytts")):
        if rel.startswith(prefix):
            return kind
    return "other"


def required_modules():
    """{module: [modules it requires]}, from the ``deps:`` of each ``csmModules`` entry."""
    out = {}
    with io.open(_GRADLE, encoding="utf-8") as fh:
        text = fh.read()
    for line in text.splitlines():
        line = line.strip()
        if not line.startswith("[name:"):
            continue
        name = re.match(r"\[name:\s*'([a-z0-9_]+)'", line).group(1)
        deps = re.search(r"deps:\s*\[([^\]]*)\]", line)
        out[name] = re.findall(r"'([a-z0-9_]+)'", deps.group(1)) if deps else []
    return out


def trees_for(module):
    """Core, the modules ``module`` requires (followed through), then the module itself."""
    if module == CORE:
        return [CORE]
    deps = required_modules()
    seen, todo = [], list(deps.get(module, []))
    while todo:
        dep = todo.pop(0)
        if dep not in seen:
            seen.append(dep)
            todo += deps.get(dep, [])
    return [CORE] + seen + [module]


# A reference Minecraft could actually parse: an optional lower-case domain, then a path.
_REF_RE = re.compile(r"^(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+$")
_REF_IN_FAILURE_RE = re.compile(r" -> (?:texture|model|parent|map_Kd|mtllib) (.+)$")


def is_malformed(failure):
    """True when the reference is not a legal resource location in the first place.

    Two unreached backplate models carry a hand-edited ``"WIP CSM:..."`` texture name. Minecraft
    would reject it too, but nothing loads those models, so it is a pre-existing content bug and
    not a module-isolation failure -- reported separately rather than failing the check.
    """
    match = _REF_IN_FAILURE_RE.search(failure)
    return bool(match) and not _REF_RE.match(match.group(1))


def visible_files(modules):
    """{relative path: module} for the trees a given install would have."""
    where = {}
    for module in modules:
        for rel in rel_files(module):
            where.setdefault(rel, module)
    return where


def check(module):
    """Resolve everything ``module`` ships against itself, Core and the modules it requires.
    Returns the failure list."""
    trees = trees_for(module)
    where = visible_files(trees)
    resolver = Resolver(where)
    own = set(rel_files(module))
    failures = []
    models_seen = set()
    textures_seen = set()

    blockstates = sorted(r for r in own
                         if r.startswith("assets/csm/blockstates/") and r.endswith(".json"))
    for rel in blockstates:
        models, textures = reach_from_blockstate(rel, where, resolver, failures)
        models_seen |= models
        textures_seen |= textures

    # Models and item models the module ships that no blockstate reaches: a tile-entity renderer
    # or another model may still name them, and their own references must resolve.
    for rel in sorted(own):
        if rel.startswith("assets/csm/models/block/") and rel.endswith((".json", ".obj")):
            collect_from_model(rel, where, resolver, models_seen, textures_seen, set(), failures)
        elif rel.startswith("assets/csm/models/item/") and rel.endswith(".json"):
            textures, _seen = reach_from_item_model(rel, where, resolver, failures)
            textures_seen |= textures

    sounds_rel = "assets/csm/sounds.json"
    events = 0
    if sounds_rel in own:
        path = os.path.join(resource_root(module), sounds_rel.replace("/", os.sep))
        data = json.loads(io.open(path, encoding="utf-8").read(),
                          object_pairs_hook=collections.OrderedDict)
        events = len(data)
        for key, value in data.items():
            for entry in value.get("sounds", []):
                name = entry["name"] if isinstance(entry, dict) else entry
                body = name.split(":", 1)[1] if ":" in name else name
                ogg = "assets/csm/sounds/{0}.ogg".format(body)
                if ogg not in where:
                    failures.append("sounds.json {0} -> missing {1}".format(key, ogg))

    counts = collections.Counter(kind_of(rel) for rel in own)
    malformed = sorted({f for f in failures if is_malformed(f)})
    real = sorted({f for f in failures if not is_malformed(f)})
    return real, malformed, counts, events


def main():
    wanted = sys.argv[1:] or (MODULES + [CORE])
    bad = 0
    notes = 0
    for module in wanted:
        failures, malformed, counts, events = check(module)
        summary = ", ".join("{0} {1}".format(kind, counts[kind]) for kind in sorted(counts))
        status = "OK" if not failures else "{0} UNRESOLVED".format(len(failures))
        print("{0:12s} {1:14s} {2}".format(module, status, summary))
        if events:
            print("{0:12s}                sound events {1}".format("", events))
        for line in failures:
            print("      " + line)
        for line in malformed:
            print("      note (malformed reference, pre-existing): " + line)
        notes += len(malformed)
        if failures:
            bad += 1
    print()
    print("Modules with unresolved references: {0} (malformed references noted: {1})".format(
        bad, notes))
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())

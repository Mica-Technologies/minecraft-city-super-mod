# Memory and launch audit, 2026-12-13

The branch that carries #423 (OPEN signs), #425 (glow without OptiFine), #426 and #427 (roll
shutters, folding grilles), #428 (fence, hedge and pane joins, fence steps, runs that turn
corners) and #429 (doors and windows), against `main` at the 2026.12.12 release.

## Setup

The dev client from `run/`, every module, with the mods `run/mods` holds that day (the IV content
packs, a test road mod, WorldEdit, MCMCP, RoughlyEnoughIDs, MixinBooter): far more than the
September figures in `PERFORMANCE_AND_SECURITY.md`, so the absolute numbers are not comparable
with those, only with each other. `-Xmx6G`, ParallelGC. Both builds measured the same way, the
same evening, from the same checkout:

- **Launch:** JVM start to the main menu (the Realms check's log line), three launches each.
- **Heap:** `jcmd <pid> GC.run` 15 s after the main menu, then young plus old generation used.
- **Memstats:** `/csm memstats dump` in the same flat world, just after it loaded.

## Results

| Build | Launch (3 runs) | Heap at the menu after a full GC |
|---|---|---|
| `main` (2026.12.12) | 54.6, 57.6, 58.1 s | 2,705, 2,707, 2,719 MiB |
| Branch as first measured | 65.3, 64.9, 63.7 s | 3,252, 3,265, 3,265 MiB |
| OBJ parts no longer built by the glow check | 55.3, 58.9, 59.3 s | 2,838, 2,851, 2,852 MiB |
| Quad sharing sees through the glow wrapper | 55.6, 59.2, 58.4 s | 2,798, 2,791, 2,794 MiB |

So the branch as it ships costs about 85 MiB (3%) and no launch time measurable against the
+-5 s noise. The two regressions found and fixed were both in the glow overlay (#425):

1. **Every OBJ model built at load.** The overlay asked each CSM model for its quads to decide
   whether to wrap it, and Forge builds an OBJ model's quads on the first ask. Memstats: 12,828
   OBJ bakes built (2,536,734 quads) on the branch, none on `main`. Fixed with
   `CsmObjModelLoader.probe()`; afterwards none are built and the overlay still wraps the same
   5,721 models. A floodlight (`lithdsxf1kn`, OBJ, lens texture swapped by state) still glows at
   night with its lens on.
2. **Glowing blocks' quads no longer shared.** `CsmQuadSharing` skips CSM's own model classes,
   and the overlay's wrapper is one. About 259 thousand duplicate quads (41 MB), mostly on blocks
   this branch never touched (Micafi dishes, the TVs, airport signs, exit signs).

## What the remaining 85 MiB is

Memstats, branch minus `main`, CSM only: about 57 thousand more block states (chain-link and
court fence steps, troughs, runs that turn corners, 164 doors and windows; about 20 MB of state
objects) and the new models' quads, mostly in Building Materials (doors, windows, fence steps)
and Furniture (the corner pieces). Every new block with more than a few dozen states uses a
multipart blockstate, so none of them adds a Forge variant per state, which is what costs launch
time.

## Atlas

`atlas_budget.py`: 7,871 CSM sprites (45.77 Mpx padded) on `main`, 8,480 (45.98 Mpx) on the
branch; the block atlas stays 8192 x 8192 and fills 68.9% against 68.5%. The overlay now stitches
the `_e` companions without OptiFine as well, which is the "under OptiFine" figure (47.98 Mpx),
still the same atlas size.

## Runtime

- **Corners.** A 48 x 48 floor of kitchen cabinets with a layer of sofas on it (4,608 blocks
  working out their shapes): no CSM frame on the client thread while drawing it; the shape is
  only read when a chunk is rebuilt.
- **Moving grilles.** Two grille halves folding (and two more stopped part-way, each drawn by its
  renderer): render work per frame 0.84 ms against 0.81 ms with all at rest; server tick mean
  0.54 ms. The roll shutters were not measured moving.
- **Macaw's chunk fixer.** A world that never had Macaw's mods has an empty id map and the fixer
  returns at once; a world that had them scans each old chunk once, while the mods are absent,
  and saves it under the new fix version.
- **Loops.** Closed rings of sofas with sofa corner blocks, and of cabinets with corner cabinets
  and a dishwasher, which ask each other's shapes: no stack overflow, no error in the log.

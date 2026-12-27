# BoundingBoxExtractionTool

Extracts axis-aligned bounding boxes from Minecraft block model JSON files and generates rounded
variants suitable for use in block class definitions.

## How It Works

1. Scans every source tree's `assets/csm/models/block/**/shared_models/` for JSON model files
2. Parses each model's `"elements"` array to find all cuboid definitions
3. For each cuboid, reads the `"from"` and `"to"` coordinates
4. Calculates the overall axis-aligned bounding box (AABB) encompassing all elements
5. Generates three output variants per model:
   - **Regular** — Raw calculated bounding box
   - **Rounded** — Coordinates rounded to significant Minecraft values (-16, 0, 16, 32)
   - **Reasonable** — Enforces minimum box size for clickability, applies separate min/max rounding

## Configuration

Constants in the source code (not configurable at runtime):

| Parameter | Default | Purpose |
|-----------|---------|---------|
| `minBoxSideSize` | 1.6 | Minimum bounding box dimension (ensures clickable hitbox) |
| `ENABLE_MODEL_ROUNDING` | false | Round individual element coordinates before bbox calc |
| `ENABLE_BBOX_ROUNDING` | true | Round final bounding box coordinates |
| `modelRoundingThreshold` | 0.099999 | Threshold for model coordinate rounding |
| `bboxRoundingThreshold` | 0.05 | Threshold for bbox coordinate rounding |

## Output

Writes text files to `dev-env-utils/boundingBoxExtractorToolOutput/` with the calculated bounding
box coordinates for each model.

That is all it does by default. To write the box into the blocks' Java source as well, name them:

```bash
  -Dexec.args="/path/to/minecraft-city-super-mod --write my_block my_other_block"
```

Only the named blocks are touched, in the Java file that declares each one, whichever tree that is.
A class with no `getBlockBoundingBox` gets one; an existing one is replaced only if all it does is
return a single box of plain numbers, so a box that follows the block state or a neighbour is
reported and left alone. The calculated box is in the model's own orientation. Read the diff.

## Limitations

1. **Shared models only** — Only processes the `shared_models` folders under each tree's
   `assets/csm/models/block/`. Does not handle per-block or item models.
2. **No rotation support** — Extracted bounding boxes don't account for model rotation transforms.
3. **Hardcoded thresholds** — Rounding parameters require source code changes to modify.
4. **Silent on parse failures** — Malformed JSON files are skipped without clear error reporting.

## Usage

```bash
# Via IntelliJ run configuration:
# Use "Extract Bounding Boxes" run config

# Via command line:
mvn exec:java \
  -Dexec.mainClass="com.micatechnologies.minecraft.csm.tools.BoundingBoxExtractionTool" \
  -Dexec.args="/path/to/minecraft-city-super-mod"
```

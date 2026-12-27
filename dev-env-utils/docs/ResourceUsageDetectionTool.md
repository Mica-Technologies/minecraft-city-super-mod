# ResourceUsageDetectionTool

Lists every resource in the mod that nothing refers to: blockstates, block and item models,
textures, sounds and lang entries. It prints to the console and changes nothing.

`BlockItemIntegrityTool` also reports unused files, follows more kinds of reference (OptiFine
companions, names built in Java, generator source tiles) and is the one CI runs. Use this tool for a
second list grouped by resource type, and check anything it names by hand before deleting it.

## How It Works

1. Reads every block and item the creative tabs register (`CsmLayout.registrations()`)
2. Collects the resource files of every source tree, Core and each module
3. Reads the references out of the blockstates, the block and item models, the MTL files and each
   module's `sounds.json`, including the textures given inline on an OBJ model name
   (`csm:foo.obj?skin=csm:blocks/bar`)
4. Prints what is on disk and in none of those, and a summary per type

| Type | Reported when |
|------|---------------|
| Blockstate | No registered block has the name |
| Block model | No blockstate or model names it |
| Item model | No block or item has the name, or the block's blockstate has its own `inventory` variant |
| Texture | No blockstate, model or MTL names it |
| Sound | No `sounds.json` names the file |
| Lang entry | No registered block, item or tab has the key (`en_us` only) |

## Known Limitations

- References made only in Java code are not seen: a texture a renderer binds, an item model chosen
  per setup, or a per-stack name.
- A model used only by an unused model counts as used.
- OBJ and MTL files are not reported.

## Usage

```bash
mvn -q clean compile exec:java \
  -Dexec.mainClass="com.micatechnologies.minecraft.csm.tools.ResourceUsageDetectionTool" \
  -Dexec.args="/path/to/minecraft-city-super-mod"
```

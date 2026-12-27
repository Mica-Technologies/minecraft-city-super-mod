# RegistryConsistencyTool

Cross-references all registration sources (creative tab registrations, blockstates, models, lang entries) to
find orphans and inconsistencies.

## What It Checks

1. **Blocks without blockstate files** — Registered blocks that have no blockstate JSON
2. **Blockstate files without registered blocks** — Orphan blockstate files. A block set's fence,
   slab and stairs count as registered
3. **Blocks without lang entries** — Blocks missing `tile.<id>.name=...` in en_us.lang
4. **Items without lang entries** — Items missing `item.<id>.name=...` in en_us.lang
5. **Orphan lang entries** — Lang entries with no registered block or item

## How It Works

- Reads every block and item the creative tabs register (`CsmLayout.registrations()`), which is the
  only complete list: one class can register many blocks
- Scans blockstate directory for all `.json` files
- Scans block/item model directories
- Parses en_us.lang for `tile.*` and `item.*` entries
- Cross-references all sources and reports mismatches

## Output

```
--- Blocks without blockstate files ---
  MISSING BLOCKSTATE: exampleblock (from BlockExample.java)

--- Lang entries without blocks/items ---
  ORPHAN LANG: tile.removedblock.name=Old Block Name

========================================
Registry Consistency Report
========================================
Registered blocks: 1321
Registered items: 15
Blockstate files: 1321
Block model files: 1017
Item model files: 15
Lang block entries: 1306
Lang item entries: 15
Issues found: 0
========================================
```

## Usage

```bash
# Via IntelliJ: "Check Registry Consistency" run config
# Via CLI:
mvn exec:java -Dexec.mainClass="com.micatechnologies.minecraft.csm.tools.RegistryConsistencyTool" \
  -Dexec.args="/path/to/minecraft-city-super-mod"
```

## When to Run

- After adding or removing blocks/items
- After editing lang files
- To find orphaned resources from deleted blocks

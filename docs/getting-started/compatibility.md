# Compatibility

## Minecraft versions

The City Super Mod supports:

- **[Forge 1.12.2](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.12.2.html)**

With every module installed, CSM needs **[RoughlyEnoughIDs](https://modrinth.com/mod/reid)** and **[MixinBooter](https://modrinth.com/mod/mixinbooter)** to fit 1.12.2's 4,096 block
IDs; see [Installation](installation.md#block-ids-roughlyenoughids-is-required).

Support is not provided or planned for versions not listed above. If you would like to help add
support for another version, contributions are welcome — see the
[repository README](https://github.com/Mica-Technologies/minecraft-city-super-mod).

## Other mods

CSM is written to sit alongside other mods rather than take anything over:

- **It adds nothing to world generation.** No ores, no structures, no biome changes. A CSM world
  generates exactly as a vanilla one does, so the mod can be added to an existing save without
  changing terrain that is already there.
- **It claims no vanilla behaviour.** Nothing here replaces or overrides a vanilla block, item or
  recipe.
- **Power uses Forge Energy**, so the power grid blocks interoperate with any other mod that speaks
  it.

### Known interactions

| Mod | Note |
|---|---|
| **OptiFine** | Works. The mod's own renderers write their lighting per vertex specifically so shader packs read it correctly. |
| **Immersive Engineering** | No dependency in either direction. CSM's span wire is its own implementation and does not use IE's wire system. |
| **WorldEdit / FAWE** | Fine. Blocks with tile entities (signals, panels, dynamic signs) keep their configuration through a copy only if the tool copies tile entity data. |
| **Dynmap** | CSM blocks need their own renderdata files for the web map to draw their shapes. DynmapBlockScan's automatic output fails on CSM's models and floods the server log with warnings. Generate `csm-models.txt` and `csm-texture.txt` with the repository's Dynmap Renderdata tool ([Tooling](../developer/tooling.md#java-tools)), copy both into the server's `dynmap/renderdata/` folder, and restart. Regenerate them for each CSM version, since new blocks need new entries. |
| **SUM (server utility mod)** | Optional. With SUM's economy on, a module allowed in its `economy_integration.allowedMods` trades in the player's wallet instead of emeralds: `csm_roads` for the [parking meters](../guides/streetscape.md), and `csm_furnishings` for the Market & Store tab's working shops and the [pawn shop](../guides/shops-and-pawn.md). With SUM installed, the Technology tab's three iPhones also open SUM's phone on a right-click (see [Technology](../guides/technology.md#what-works-and-what-is-for-looks)). Without SUM, meters, shops and pawn shops use emeralds and the iPhones are decorative; nothing else changes. |
| **LDEncore** | Optional. The Bowfeng BF-5 and Harrow Unison XG-100 handheld radios tune in to LDEncore's FM stations: press **VFO** and type the station's frequency. See [FM radio](../guides/radios.md#fm-radio-ldencore). [Intercoms](../guides/intercom.md#music-and-radio-between-pages) can play the stations over their speakers. |
| **LDIC** | Optional. Lets you choose which microphone and speakers the handheld radios and intercom voice pages use, on its **Sound Devices** page under **Music & Sounds**. Without it, the radios use your computer's default devices. See [Which microphone and speakers](../guides/radios.md#which-microphone-and-speakers). |
| **Road mods with sloped road blocks** | Work zone devices and everything in the Streetscape tab settle onto sloped and partial-height road and sidewalk blocks instead of floating above them. |

## Adding CSM to an existing world

Safe. Because the mod generates nothing, adding it to a world mid-playthrough changes no terrain and
breaks no chunks.

## Removing CSM from a world

Removing the mod leaves every CSM block as air with a Forge "missing block" warning on load. Back up
first, and clear the blocks before removing it if you want to keep the world tidy.

# Block and Item Base Classes

Comprehensive reference for the abstract class hierarchy in
`src/main/java/com/micatechnologies/minecraft/csm/codeutils/` — Core's tree, since every module's
blocks and items extend these.

## Design Philosophy

All blocks and items in this mod auto-register themselves during construction. You never
manually call registration methods -- the constructors handle it via `CsmRegistry`. This means
creating a block is as simple as extending the right base class, implementing a few abstract
methods, and adding it to a tab.

Key patterns:
- **Auto-registration**: Constructors call `CsmRegistry.registerBlock(this)` and create an
  `ItemBlock` automatically.
- **Template methods**: Abstract methods in `ICsmBlock`/`ICsmItem` ensure consistent behavior.
- **Rotation abstraction**: `RotationUtils` handles bounding box rotation math for all
  directional blocks.
- **NBT delegation**: Tile entity subclasses only implement `readNBT`/`writeNBT`; the parent
  handles Minecraft's save/load/sync plumbing.

## Block Class Hierarchy

```
Block (Minecraft)
├── AbstractBlock ← root of all mod blocks
│   ├── AbstractBlockRotatableNSEW ← 4-direction horizontal rotation
│   ├── AbstractBlockRotatableNSEWUD ← 6-direction full rotation
│   │   ├── AbstractBlockTrafficPole ← pole with mount detection
│   │   │   └── AbstractBlockTrafficPoleDiagonal ← 8-dir mount detection
│   │   └── (many subsystem blocks)
│   ├── AbstractBlockRotatableHZEight ← 8-direction horizontal rotation
│   ├── AbstractPoweredBlockRotatableNSEWUD ← 6-dir + redstone POWERED
│   ├── AbstractBlockUnitPart ← a cell of a multi-block unit, answered by its master
│   │   └── AbstractBlockUnitTowardPart ← stores the step towards the master
│   └── AbstractBlockSetBasic ← auto-creates fence+slab+stairs set
│
├── BlockFence (Minecraft)
│   └── AbstractBlockFence
│
├── BlockStairs (Minecraft)
│   └── AbstractBlockStairs
│
└── BlockSlab (Minecraft)
    └── AbstractBlockSlab ← auto-creates double slab variant
```

## AbstractBlock (Root)

**Extends:** `Block` | **Implements:** `IHasModel`, `ICsmBlock`

The foundation for every block in the mod.

### Constructors

```java
// Simple (defaults to STONE sound, no tool, 0 hardness/resistance/light)
AbstractBlock(Material material)

// Full control
AbstractBlock(Material material, SoundType soundType, String harvestToolClass,
    int harvestLevel, float hardness, float resistance, float lightLevel, int lightOpacity)
```

| Parameter | Type | Purpose | Example |
|---|---|---|---|
| `material` | Material | Physics/map color | `Material.ROCK`, `Material.IRON` |
| `soundType` | SoundType | Step/break/place sounds | `SoundType.STONE`, `SoundType.METAL` |
| `harvestToolClass` | String | Required tool type | `"pickaxe"`, `"axe"`, `"shovel"` |
| `harvestLevel` | int | Minimum tool tier (0=wood, 1=stone, 2=iron, 3=diamond) | `1` |
| `hardness` | float | Break time | `2.0F` |
| `resistance` | float | Explosion resistance | `10.0F` |
| `lightLevel` | float | Light emission (0.0-1.0) | `0.0F` |
| `lightOpacity` | int | Light blocking (0-15) | `0` |

### What the Constructor Does

```java
// Automatically called in constructor:
setTranslationKey(getBlockRegistryName());
setRegistryName(CsmConstants.MOD_NAMESPACE, getBlockRegistryName());
CsmRegistry.registerBlock(this);
CsmRegistry.registerItem(new ItemBlock(this));  // Creates inventory item
```

### Abstract Methods (from ICsmBlock)

Every block subclass must implement these:

| Method | Returns | Purpose |
|---|---|---|
| `getBlockRegistryName()` | `String` | Unique ID in `snake_case` (e.g., `"my_block"`) |
| `getBlockBoundingBox(state, source, pos)` | `AxisAlignedBB` | Collision/selection box (null = full cube) |
| `getBlockIsOpaqueCube(state)` | `boolean` | Does the block fully obscure what's behind it? |
| `getBlockIsFullCube(state)` | `boolean` | Is it a full 1x1x1 cube? |
| `getBlockConnectsRedstone(state, access, pos, facing)` | `boolean` | Can redstone wire connect? |
| `getBlockRenderLayer()` | `BlockRenderLayer` | Render pass (`SOLID`, `CUTOUT`, `CUTOUT_MIPPED`, `TRANSLUCENT`) |

> **`AbstractBlock` does NOT override `getMetaFromState`, and the vanilla default THROWS** for any
> state it was not told how to encode. A non-rotatable block that adds properties of its own — even
> actual-state-only ones resolved from neighbours — must say `getMetaFromState → 0` itself. Leaving
> it out does not break that one block: it fails the whole mod's pre-init, and the symptom is a
> crash to desktop with nothing pointing at the block that caused it. (Cost exactly that on the
> road plate.) The rotatable subclasses below all handle it, so this only bites blocks extending
> `AbstractBlock` directly.

> **`getRenderType` is asked of the block's DEFAULT state when a chunk is built**
> (`RenderChunk.rebuildChunk`: `block.getDefaultState().getRenderType() != INVISIBLE`), not of the
> state placed. A block that draws in some states and not others must therefore never return
> `INVISIBLE` for its default state, or no state of it is ever drawn: return `MODEL` for all and
> give the empty states an empty model. (The #314 lab exhaust fan's nozzle parts were invisible in
> every world for exactly this; `ExhaustBlocksTest.partIsDrawnWhateverItsDefaultState` holds it.)

### Tile Entity Support

Any block can support a tile entity by implementing `ICsmTileEntityProvider`:

```java
public class MyBlock extends AbstractBlock implements ICsmTileEntityProvider {
    @Override
    public Class<? extends TileEntity> getTileEntityClass() {
        return MyTileEntity.class;
    }

    @Override
    public String getTileEntityName() {
        return "mytileentity";  // Must be unique
    }

    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new MyTileEntity();
    }
}
```

Registration is automatic -- `Csm.java` scans all registered blocks for `ICsmTileEntityProvider`
and registers their tile entity classes.

#### Giving a block that already exists a tile entity

A tile entity is created in exactly one place in normal play: `Chunk.setBlockState`, when the block
is placed. Every other path assumes a block that wants one already has it saved beside it. So when
a block that never had a tile entity gains one -- the signal backplates did when their rendering
moved into a TESR, the wire mounts did when they became live span hangers -- every copy already
standing in a saved world comes back without one. The same happens to blocks written straight into
a chunk section without going through `setBlockState`: a schematic or clipboard captured before the
block had a tile entity, or a world editor's fast path (FAWE's `//set` does this).

The server never notices, because nothing asks. The client only receives the tile entities the
server puts in the chunk packet, and the chunk renderer collects TESRs with
`EnumCreateEntityType.CHECK`, which does not create. A block whose whole appearance comes from its
TESR is therefore invisible. Then something near the player -- a block probe, the crosshair, a tool
-- calls `World.getTileEntity`, which *does* create on the client, and the client's `addTileEntity`
kicks the chunk into a rebuild: the block appears at close range out of nowhere. That client-side
tile entity is never saved, so leaving and returning replays it. "Invisible until you get close,
invisible again when you come back" is this cycle, exactly.

`CsmTileEntityBackfillHandler` closes it. On every server-side `ChunkEvent.Load` it walks the
chunk's non-empty sections, and for each CSM block whose state wants a tile entity and has none it
creates one through `world.setTileEntity` and marks the chunk dirty. After that the tile entity is
in the chunk packet and in the save, and the next load finds nothing to do. Migration is therefore
one pass per chunk, as chunks are visited, at a cost of a few hundred microseconds of palette
lookups; nothing scans the save and nothing has to be run by hand. It is filtered by registry
namespace rather than base class, so a CSM block that provides its tile entity without extending
`AbstractBlock` is covered and other mods' blocks are left alone.

The backfilled tile entity is constructed with no NBT, which is the state a freshly placed block
starts in. That is correct for every tile entity we have added to an existing block so far. If a
future one needs data that cannot be defaulted, it needs its own migration, and its default
constructor is the place to say so.

### Block Retirement (ICsmRetiringBlock)

Blocks scheduled for replacement implement `ICsmRetiringBlock`:

```java
public interface ICsmRetiringBlock {
    String getReplacementBlockId();
}
```

On random ticks, the old block is automatically replaced with the new one, preserving facing.

### Thin Blocks That Answer "Full Cube" (`leavesRoomInCell`)

Poles, signal heads, wires and the like return `true` from `getBlockIsFullCube` because things
attach to them: torches, crosswalk heads, mount kits. Vanilla also takes such a block for solid
rock: it pushes a player out of the cell beside the pole, suffocates them and shades the blocks
round it. `AbstractBlock.leavesRoomInCell(state)` separates the two. Return `true` for a block that
is smaller than its cell, and it is no longer a *normal* cube (`isNormalCube`, `isBlockNormalCube`,
`causesSuffocation`) while its faces still carry what stands on it and redstone still passes through
it. `AbstractBlockTrafficPole` and `AbstractBlockControllableSignal` do; the few of their subclasses
that fill the cell say `false` again. A new thin block with nothing attached to it should simply
return `false` from `getBlockIsFullCube`.

### Boxes and the Actual State

`AbstractBlockRotatableNSEWUD.getBoundingBox` works the actual state out before asking
`getBlockBoundingBox`, on every collision and ray trace. A block whose actual state looks at its
neighbours and whose box does not depend on them returns `false` from
`boundingBoxNeedsActualState()`; the traffic poles do, except the two families with a wider base.

### Snow Accumulation Opt-out (ICsmNoSnowAccumulation)

Vanilla's snow-layer placement gates on the block below reporting a solid UP face via
`isSideSolid`. Thin-geometry blocks (signs, signal heads, brackets) that still return
`isFullCube=true` for collision/lighting reasons end up with a hovering 1×1 snow layer
above them in biomes that snow — visually wrong.

`ICsmNoSnowAccumulation` is an empty marker interface. `AbstractBlock.isSideSolid`
returns `false` for `EnumFacing.UP` whenever the block implements it, so vanilla's
`SNOW_LAYER.canPlaceBlockAt` check fails and no snow forms. Other faces keep their
default behaviour, so torches / redstone on the sides continue to work.

Applied to the traffic signs, all configurable signals (signal heads, crosswalk signals,
sensors, ramp meters, tattle-tale beacons, train controller), and the non-pole traffic
accessories (backplates, mount kits, fatigue mitigators, street name signs, horizontal
pole mounts, mini solar panel). Poles themselves are intentionally **not** marked — snow
on a pole cap reads as realistic.

### Traffic Pole Mount Opt-out (ICsmTrafficPoleIgnored, ICsmTrafficPoleStateIgnored)

A traffic pole decides which of its faces grow a mount stub by looking at what is next to them
(`AbstractBlockTrafficPole.isMountableAdjacent`). A block that already draws its own mounting
hardware -- crosswalk signal mounts, signal heads, sensor housings, mast arm curves, beacons --
would end up with two contradictory connections on the same joint, so it opts out by implementing
the empty marker `ICsmTrafficPoleIgnored`.

The marker is matched by assignability, exactly as the class entries in `IGNORE_BLOCK` are, so
implementing it on an abstract base (`AbstractBlockControllableSignalHead`,
`AbstractBlockControllableCrosswalkSignalNew`) covers every subclass. `IGNORE_BLOCK` itself now
holds only the marker plus the vanilla blocks (snow, plants, rails, wires, torches, carpets, and
things that stand beside a pole rather than on it: flower pots, signs, banners, heads, beds,
chests, cakes, cauldrons, brewing stands, anvils, ladders, buttons, levers, pressure plates,
tripwire), which cannot implement a CSM interface -- that is what keeps `codeutils` free of any
subsystem import. Vanilla building materials (logs, walls, fences, glass) stay mountable: a pole
beside a wall is mounted to it.

The second reason to opt out is that a block merely stands beside a pole, which has no reason to
bolt onto it: trees and their leaves, plantings, park amenities, furniture, novelties, the arcade
and game room, produce crates, transit furniture, construction site props. These implement
`ICsmTrafficPoleBystander`, a sub-interface of the marker, usually on a family's base class
(`BlockResidentialFurniture`, `BlockParkProp`, `BlockPlatformFixture`). The flanks treat the two
alike. The pole ends do not: the concrete and pedestal poles run their end flush into
`ICsmTrafficPoleIgnored` hardware, but treat a bystander as they treat vanilla leaves or carpet,
so the end keeps its cap. A new free-standing prop should implement `ICsmTrafficPoleBystander`;
a new block that draws its own pole hardware, `ICsmTrafficPoleIgnored`.

`ICsmTrafficPoleStateIgnored` is the state-aware form, for a block whose mounting hardware is
part of its configuration rather than its type:

```java
public interface ICsmTrafficPoleStateIgnored {
    boolean isIgnoredForTrafficPole(IBlockAccess world, BlockPos pos);
}
```

The pole asks it per placed block, so the block can be ignored in one state and mounted in
another. `BlockDynamicStreetSign` is the only implementer today: hanging blades are ignored, flat
blades stay mountable. It runs during chunk load too, so an implementation must cope with the tile
entity not being attached yet.

Both filters sit alongside the user's `trafficPoleIgnoreBlocks` config list, which is matched by
registry name and is unaffected by either interface.

A fourth filter goes by shape: a **flat overlay** is never mounted to (`isFlatOverlay`, #258). A
block whose box covers its whole footprint but stands no more than a sixteenth tall, carpet height,
is a skin laid over what is under it: road paint and markings (the external road mod's paint blocks
among them, pulled down onto the road under them), floor finishes, manhole and grate covers. Named
classes could not cover another mod's markings, and the shape covers every one of them without
naming any mod. `TrafficPoleFlatOverlayTest` holds the rule.

### Pole Fit (ICsmPoleFitted, CsmPoleFit)

The opposite problem: a side-mounted arm that has to *reach* the pole. CSM has three vertical
traffic pole styles -- the 12-across pole family, the 8-across thin pole and the 6-across
pedestal pole -- and every arm that clamps to a pole's side (the light mounts, the NOV tapered
masts, the SCE light mounts) was modelled against the widest one: its plate
reaches two sixteenths into the block behind, which is where a 12-across pole's skin is. Against
the thin pole that plate stops two sixteenths short, against the pedestal pole three, and the
arm reads as floating beside the pole (#197).

**The arm adapts to the pole, never the other way round.** `AbstractBlockTrafficPole` reports
its tube radius through `getPoleRadius()` (6 by default, 4 for the thin pole, 3 for the
pedestal), and `CsmPoleFit` (Core, `codeutils`) turns that into one of `LARGE`, `THIN` or
`PEDESTAL` by the midpoints between those radii. A block opts in with the empty marker
`ICsmPoleFitted`:

* `AbstractBlockRotatableNSEW` and `AbstractBlockRotatableNSEWUD` add `CsmPoleFit.PROPERTY`
  (`polefit`) to the state container of any implementer -- it is a marker rather than a
  constructor flag because `createBlockState` runs inside the `Block` constructor, before any
  subclass field exists -- and resolve it in `getActualState` from the block behind
  (`pos.offset(facing.getOpposite())`, the pole family's placement rule). It is never stored in
  metadata.
* The blockstate carries a `polefit` variant block that swaps in a `_thin` or `_pedestal` model.
  Both models and the variant block are generated by
  `dev-env-utils/scripts/gen_pole_fit_models.py` from the large-pole model: a plate lying
  wholly beyond the block face is moved back to the thinner pole's skin, the arm element that
  crosses the face is stretched to still reach it, and everything else is copied untouched. Its
  catalogue is the one list of which arms adapt, and `--check` fails on drift.
* The factory block classes (`BlockTrafficAccessoryNSEWUD`, `BlockRotatableNSEWUDFactory`)
  each expose a `PoleFitted` subclass for the same reason the opt-in is a marker.

`ICsmPoleFitted` extends `ICsmTrafficPoleIgnored`: a fitted arm draws its own joint, and a pole
growing a band-and-bracket stub into a plate that is already bolted on reads as a broken joint.
So opting into the fit opts out of the pole's stub in the same stroke, with nothing for an
implementer to remember.

The GE Powerbracket has the same large-pole plate and is deliberately not fitted: it is a
wall-mount specialty that is rarely put on a pole.

Anything that is not a pole -- a wall, a full block, air -- gets `LARGE`, which is the model
that reaches least far and so the safe one against a surface at the block face. The mast arm
curve uses the same enum but packs the fit into its own `shape` slot, because its root model
already depends on the cell and the mount mask; see `MAST_ARM_CURVE_SYSTEM.md`.

### Constants Only: the Factories (`CsmBlockSettings`)

A block that differs from others only in constants gets no class. Its tab makes it from a factory,
a name and a `CsmBlockSettings`:

```java
private static final CsmBlockSettings CHAIR =
    CsmBlockSettings.of(Material.WOOD, SoundType.WOOD, "axe", 1, 1F, 5F);

initTabBlock(new BlockRotatableNSEWUDFactory("chair", CHAIR.box(2, 0, 2, 14, 16, 14)));
```

| Factory | Base class |
|---|---|
| `BlockFactory` | `AbstractBlock` |
| `BlockRotatableNSEWFactory` (`.PoleFitted`, `.Bystander`) | `AbstractBlockRotatableNSEW` |
| `BlockRotatableNSEWUDFactory` (`.PoleFitted`, `.Bystander`) | `AbstractBlockRotatableNSEWUD` |
| `BlockSetFactory` | `AbstractBlockSetBasic` |

* Settings never change: `light`, `box` (blocks or sixteenths), `opaqueCube`, `fullCube`,
  `connectsRedstone`, `layer`, `passable` and `noCollision` each return a copy. The defaults are a
  full box, neither an opaque nor a full cube, no light, `CUTOUT_MIPPED`.
* `fullCube()` with a box that does not fill the cell answers `leavesRoomInCell` for itself. Use
  `solidCell()` for a full cube that must stay solid all the same.
* Another marker interface needs a nested class like `PoleFitted`, in the module that wants it.
* Code that compares block classes (`getClass()`, `instanceof BlockExample`, a pole's ignore list,
  the fence and stair join families) sees every block of one factory as the same class.
* `gen_wiki_reference.py` and the integrity and Dynmap tools read the name, stats and layer off the
  registration. Keep the settings constant in the tab, or name its class (`Holder.CHAIR`).

### One Class, Several Names

`Block`'s constructor asks for the registry name before a subclass's fields exist. A class used for
several blocks passes the name to the super constructor, as the first argument; one with a single
name overrides `getBlockRegistryName()` with a literal, which the tools read. Any other constructor
argument that is needed that early (for `createBlockState`, say) goes through `CsmPending`.
`AbstractItem` takes a name the same way.

## AbstractBlockRotatableNSEW (4-Direction)

**Extends:** `AbstractBlock`

Adds horizontal rotation (North, South, East, West).

### Property

```java
public static final PropertyDirection FACING = BlockHorizontal.FACING;
// Values: NORTH, SOUTH, EAST, WEST
```

### Meta Encoding

4 bits used entirely for facing (values 0-3).

### Placement

Block faces opposite to the player's horizontal look direction (player places block facing
toward them).

### Bounding Box Rotation

Override `getBlockBoundingBox()` to return the bounding box as if facing **NORTH**. The base
class automatically rotates it to match the actual facing via `RotationUtils`.

```java
@Override
public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    // Define as if facing NORTH (Z+ side is the back/wall)
    return new AxisAlignedBB(0.1, 0.0, 0.8, 0.9, 1.0, 1.0);
}
// Auto-rotated for EAST, SOUTH, WEST
```

## AbstractBlockRotatableNSEWUD (6-Direction)

**Extends:** `AbstractBlock`

Adds full rotation including up and down. This is the most commonly used base class for
wall-mounted devices (fire alarms, signs, sensors, etc.).

### Property

```java
public static final PropertyDirection FACING = BlockDirectional.FACING;
// Values: NORTH, SOUTH, EAST, WEST, UP, DOWN
```

### Meta Encoding

Values 0-5 for 6 directions. This leaves `floor(15/6) = 2` values for an additional property
(max range 0-1 for a second property like SOUND).

### Placement

Uses `EnumFacing.getDirectionFromEntityLiving()` -- the block faces the surface it's placed on
(wall-mounting behavior).

## AbstractBlockRotatableHZEight (8-Direction)

**Extends:** `AbstractBlock`

Eight-direction horizontal rotation for signs and poles.

### Property

```java
public static final PropertyEnum<DirectionEight> FACING =
    PropertyEnum.create("facing", DirectionEight.class);
// Values: N, S, E, W, NE, NW, SE, SW (indices 0-7)
```

### Meta Encoding

Values 0-7 for 8 directions. Uses full meta range -- no room for additional properties.

### Special: Stacking Behavior

When placed on top of a block that `inheritsFacingFrom` accepts, inherits the lower block's
facing direction. Otherwise, calculates 8-direction from player yaw in 22.5-degree increments.

The default accepts the same class only; `AbstractBlockSign` widens it to any sign block, so a
sign stacks onto its post. It used to accept any eight-way block at all, which turned a sign
placed on a guardrail to face the way the rail does.

## AbstractPoweredBlockRotatableNSEWUD (6-Dir + Redstone)

**Extends:** `AbstractBlock`

6-direction rotation plus a `POWERED` boolean property.

### Properties

```java
public static final PropertyDirection FACING = BlockDirectional.FACING;
public static final PropertyBool POWERED = PropertyBool.create("powered");
```

### Meta Encoding

Bits 0-2 = FACING (0-5), Bit 3 = POWERED flag. Fits in 4 bits.

### Behavior

Updates `POWERED` when adjacent redstone power changes (`neighborChanged()`), and reads it as the
block goes in (`getStateForPlacement()`, and `onBlockAdded()` for commands and pasted structures),
since placing a block does not notify the block itself.

## AbstractBlockSetBasic (Block Set Generator)

**Extends:** `AbstractBlock`

Creates a complete set of 4 blocks from a single class:
- `my_block` (the base block)
- `my_block_fence`
- `my_block_stairs`
- `my_block_slab` (+ `my_block_slab_double`)

### Usage

```java
public class BlockBrickRed extends AbstractBlockSetBasic {
    public BlockBrickRed() {
        super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
    }

    @Override
    public String getBlockRegistryName() { return "brick_red"; }
    // Creates: brick_red, brick_red_fence, brick_red_stairs, brick_red_slab
}
```

All variants auto-register and share the parent's creative tab.

## AbstractBlockFence / Stairs / Slab

These extend Minecraft's vanilla `BlockFence`, `BlockStairs`, and `BlockSlab` directly (not
`AbstractBlock`) but implement the same `IHasModel` and `ICsmBlock` interfaces.

### Fences: one join rule (#400)

Every CSM fence and railing joins its neighbours through `codeutils/CsmFenceJoins`, whatever its
base class: `AbstractBlockFence` overrides vanilla's `canConnectTo` with it, and the fences built on
`AbstractBlock` (`BlockSiteFence`'s chain-link, temporary and silt fences, Venues' court fence,
Parks' hoop fence and gazebo railing) call `CsmFenceJoins.joins` from their `getActualState`. A
fence runs a panel to:

- any block that implements `ICsmFence` and accepts the join (`acceptsFenceJoin`; a stair railing
  cell accepts only on a side it has a railing along, the barbed-wire tops only barbed wire);
- any `BlockFence` or `BlockWall`, whatever its material (vanilla joins only fences of the same
  material, which left a CSM metal fence standing apart from a CSM brick or wooden one);
- a fence gate, on its post sides;
- a face shaped like a fence or wall post (another mod's fences and walls);
- a solid face, except the blocks vanilla's fences skip (glass, leaves, pumpkins, pistons...).

The other way round, a CSM fence that is not a `BlockFence` answers Forge's `canBeConnectedTo`
through `CsmFenceJoins.canBeConnectedTo`, so vanilla fences and walls beside it join it.
`ICsmFence.getFenceStackGroup` names the fences that stack as one (Building's chain-link and the
court fence are both `chainlink`), read by `CsmFenceJoins.stacksWith`. A new fence implements
`ICsmFence` and joins through `CsmFenceJoins`; `CsmFenceJoinsTest` holds the table.

### Which sides of a block are solid

Vanilla calls every side of a block `SOLID` unless the block says otherwise. A block that hides its
own side against a solid one (some mods' road decks do) then shows a see-through square round a
ceiling light. So `AbstractBlock.getBlockFaceShape` asks `CsmFaceShapes`, which reads the bounding
box: a side is solid only if the box covers it. Three things are kept on purpose:

- a top that fills the cell's plan is solid at any height, so things stay on counters and cabinets;
- a smaller top over the middle of the cell is `CENTER_BIG`, which carries a torch or a sign's post;
- a full-height box through the middle has `MIDDLE_POLE_THICK` sides, which fences and walls join.

Vanilla torches, levers and ladders do not hold on the side of a block that thin. A block that needs
another answer overrides `getBlockFaceShape`. `CsmFaceShapesTest` holds the table.

### Runs that turn corners (#428)

A run block (a counter, desk or bench set side by side) that should join along its run and turn
L and T corners by itself, as vanilla's stairs do, keeps one property, `CsmRunCorners.SHAPE`
(`shape`, a `CsmRunShape`, actual state), in place of left and right booleans, and sets it from
`getActualState` with `CsmRunCorners.shape(world, pos, this, FACING)` (or the overload taking a
`BiPredicate<Block, Block>` "same kind" test; the default is `CsmJoinFamilies.same`, the same
thing in any colour or finish). Build the state with `CsmBlockStateContainer(this, FACING, SHAPE)`;
only the facing is stored, so a class moved from left/right booleans to the shape loads old
worlds unchanged.

The twelve shapes: `single`, `end_left`, `end_right`, `straight`; `outer_left`/`outer_right`
(another run behind, facing across: the front wraps round that side) and `inner_left`/
`inner_right` (another run in front, facing across: the fronts meet inside the L), each with an
`_end` form for when the block's own run stops at the corner (the short L). Left and right are
the block's own (`rotateYCCW()`/`rotateY()` of its facing). A run facing the other way is never
joined, beside or behind, and a run on the block's own axis turns no corner. A side neighbour is
joined when it faces the same way or is a corner whose other run is this block, which the
helper reads from that neighbour's own neighbours. Where three or four runs turn into one another
(a pinwheel) two corners can each claim the other, as vanilla's stairs do; a straight piece and
its neighbour always agree. `CsmRunCornersTest` holds the rules; the store counters
(`furniture.market.BlockStoreCounter`) are the first class on it. In a blockstate, key each part
on a `shape` value list (`"shape": "single|end_left|outer_right_end|inner_left_end"` for a left
end panel) and draw a left-turning corner with the right-turning model's mirror image at the
block's own facing, never by turning the facing.

### AbstractBlockSlab Special Behavior

The constructor automatically creates and registers a double-slab variant:
- Single: `getBlockRegistryName()`
- Double: `getBlockRegistryName() + "_double"`

Uses a `VARIANT` property (single value: DEFAULT) and `HALF` property (TOP/BOTTOM).

## AbstractBlockTrafficPole

**Extends:** `AbstractBlockRotatableNSEWUD`

Specialized for traffic signal poles with dynamic mount detection.

### Properties

```java
public static final PropertyBool MOUNT_EAST = PropertyBool.create("mounteast");
public static final PropertyBool MOUNT_WEST = PropertyBool.create("mountwest");
public static final PropertyBool MOUNT_UP = PropertyBool.create("mountup");
public static final PropertyBool MOUNT_DOWN = PropertyBool.create("mountdown");
```

### Mount Detection

`getActualState()` dynamically checks adjacent blocks to set MOUNT properties. Uses
`BlockUtils.getRelativeFacing()` to rotate the check directions based on the pole's facing.
Certain block types can be excluded via `getIgnoreBlock()`.

### Color Variants

Abstract method `getTrafficPoleColor()` returns a `TRAFFIC_POLE_COLOR` enum value (BLACK,
SILVER, TAN, WHITE, UNPAINTED).

`AbstractBlockTrafficPoleDiagonal` extends this with additional `MOUNT_NORTH` and
`MOUNT_SOUTH` properties for diagonal mount detection.

### Constructors

```java
public AbstractBlockTrafficPole()                    // Material.ROCK
protected AbstractBlockTrafficPole(Material material)
```

Every pole is rock; the second form exists only so a subclass whose registry name is a
constructor argument can run code before `super()` through the argument expression
(`super(stash(name, color))`), since `getBlockRegistryName()` is called from the `AbstractBlock`
constructor before the subclass's fields exist.

### Tube Ends (BlockTrafficPolePedestal)

The mount booleans describe the pole's four **flanks**; nothing in the base class looks along
the tube's axis, which is how a stack of poles reads as one continuous post. The pedestal pole
adds that: two `PropertyEnum<EndStyle>` properties, `endn` and `ends` (NONE / CAP / BASE), set
in `getActualState` from the block beyond each end -- seamless where another pedestal pole
continues it, the pedestal base where a vertical pole stands on the ground, the domed cap where
the tube ends in the open. They are named for the ends of the tube in model space, not "top" and
"bottom", because which end is on the ground depends on the facing. See
`assets/docs/PEDESTAL_POLE_SYSTEM.md`.

## Units of Several Blocks

A piece bigger than one block (a CT scanner, a scoreboard, a pad-mount transformer) is one
**master**, which holds the state, draws the unit and drops its item, and invisible **parts** that
make the rest of its footprint solid and clickable. Core has the shared machinery, in `codeutils/`:

| Class | What it does |
|---|---|
| `ICsmUnitMaster` | implemented by the master block: its cells, the part for each, a cell's box, the outline, and who may break it |
| `CsmUnitShape` | a fixed footprint and boxes, given facing north and worked out once for each facing; answers most of `ICsmUnitMaster` |
| `CsmUnits` | `fillParts` (from `onBlockAdded`), `placeParts` (from `onBlockPlacedBy`: all or nothing, with the item given back), `removeParts` (from `breakBlock`), `takeBack` |
| `AbstractBlockUnitPart` | the part: shape, outline, breaking, blast resistance, picking and clicks all from the master |
| `AbstractBlockUnitTowardPart` | a part whose metadata is the step towards its master; use this for a new unit |
| `ItemMultiCellUnit` | an item that places the unit only where every cell is free |
| `CsmUnitGuard` | keeps a structure's cells from taking each other apart twice; also for structures with no master |

Each module keeps its own small part class, because the part's registry name, hardness and
resistance belong to the module. A master cannot be a shared base class: masters already extend
their module's own.

Choose the way of placing by the item. With `ItemMultiCellUnit`, call `CsmUnits.fillParts` from
`onBlockAdded`, so that `/setblock` of the master alone builds the unit too. Pass `true` for
`protectsCells` in a new unit, and answer `prepareUnitBreak` with `CsmUnits.isBreakAllowed`, so
land claims are respected at every cell. With a plain item, call `CsmUnits.placeParts` from
`onBlockPlacedBy`.

## Item Classes

### AbstractItem

**Extends:** `Item` | **Implements:** `IHasModel`, `ICsmItem`

```java
AbstractItem()                        // 0 damage, 64 stack size
AbstractItem(int maxDamage, int maxStackSize)
```

Must implement: `String getItemRegistryName()`

Auto-registers via `CsmRegistry.registerItem(this)`.

### AbstractItemSpade

**Extends:** `ItemSpade` | **Implements:** `IHasModel`, `ICsmItem`

```java
AbstractItemSpade(ToolMaterial material)
AbstractItemSpade(int maxDamage, int maxStackSize, ToolMaterial material)
```

## Tile Entity Classes

### AbstractTileEntity

**Extends:** `TileEntity`

Base for all non-ticking tile entities. Handles NBT save/load/sync plumbing.

**Must implement:**
```java
void readNBT(NBTTagCompound compound)           // Load your data
NBTTagCompound writeNBT(NBTTagCompound compound) // Save your data, return compound
```

**Provided sync helpers:**

| Method | Saves to Disk | Syncs to Client | Re-renders |
|---|---|---|---|
| `markDirty()` | Yes | No | No |
| `markDirtySync(world, pos)` | Yes | No | No |
| `markDirtySync(world, pos, true)` | Yes | Yes | No |
| `markDirtySync(world, pos, state)` | Yes | No | Yes |
| `markDirtySync(world, pos, state, true)` | Yes | Yes | Yes |
| `syncServerToClient(world)` | No | Yes | No |

> **Guard every setter that syncs.** A tile entity can be configured *before* it is placed — a
> test constructs one directly, and so does any code that prepares one before `setWorld`. The sync
> helpers dereference `world`, so an unguarded `markDirtySync` in a setter is an NPE waiting for
> the first caller who does that. The pattern used throughout the traffic blocks is a private
> helper:
>
> ```java
> private void sync() {
>   if (world != null && !world.isRemote) {
>     markDirtySync(world, pos, true);
>   }
> }
> ```
>
> This has been found twice by unit tests (the school zone beacon and the in-roadway warning
> light) and zero times by playing the game, which is roughly the point.

### AbstractTickableTileEntity

**Extends:** `AbstractTileEntity` | **Implements:** `ITickable`

Adds configurable tick behavior.

**Must implement (in addition to readNBT/writeNBT):**

| Method | Returns | Purpose |
|---|---|---|
| `doClientTick()` | `boolean` | Should this also tick on the client? (Server always ticks) |
| `pauseTicking()` | `boolean` | Temporarily stop ticking? |
| `getTickRate()` | `long` | Ticks between `onTick()` calls |
| `onTick()` | `void` | Your tick logic |

**Tick condition:**
```
Ticks when: (server OR doClientTick) AND !pauseTicking AND (worldTime % tickRate == 0)
```

## Blocks that both open a GUI and are targeted by a tool

**A block's `onBlockActivated` runs before the held item's `onItemUse`.** So a block with its own
right-click GUI can never be selected by a tool: the GUI opens over the top of every attempt, the
tool does nothing, and there is nothing in the log to say why.

Any such block needs an explicit exemption:

```java
@Override
public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
    EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
  if (player.getHeldItem(hand).getItem() instanceof ItemSignalLinkTool) {
    return false;   // let the tool have the click
  }
  player.openGui(Csm.instance, GUI_ID, world, pos.getX(), pos.getY(), pos.getZ());
  return true;
}
```

This has caught three blocks so far — `BlockRadarSpeedSign` with `ItemSensorZoneTool`, and
`BlockLaneControlController` and `BlockLaneControlSignal` with `ItemSignalLinkTool`. It is
invisible until someone tries to use the tool on the block, so it is worth checking for whenever a
block gains a GUI *or* whenever a tool gains a new kind of target.

## Registration and Tabs

### CsmRegistry

Central registry -- you rarely interact with it directly since constructors handle registration.

```java
CsmRegistry.getBlock("my_block");      // Lookup by registry name
CsmRegistry.getBlocks();               // All registered blocks
CsmRegistry.getItems();                // All registered items
```

Registration is **Core's**, whichever jar a block class ships in. The mod is built as a mandatory
Core jar plus nine optional module jars (`assets/docs/MODULE_SYSTEM.md`): a module's blocks still
self-register into Core's `CsmRegistry` from their constructors, and Core's `RegistryEvent`
listeners still hand them to Forge, which is what keeps every registry name in the `csm` namespace.
A module must never call `GameRegistry`/`ForgeRegistries` itself.

### CsmTab (Creative Tabs)

Tabs are defined in the `…csm.tabs` package — Core's tree holds the Materials tab, and each module's
tree holds its own — and loaded via annotation:

```java
@CsmTab.Load(order = 5)
public class CsmTabLifeSafety extends CsmTab {
    @Override public String getTabId() { return "tablifesafety"; }
    @Override public Block getTabIcon() { return CsmRegistry.getBlock("firealarmcontrolpanel"); }
    @Override public boolean getTabSearchable() { return true; }
    @Override public boolean getTabHidden() { return false; }

    @Override
    public void initTabElements(FMLPreInitializationEvent event) {
        initTabBlock(BlockFireAlarmControlPanel.class, event);
        initTabItem(ItemSignalLinker.class, event);
        // ...
    }
}
```

The `order` annotation value determines tab display order in the creative menu. `CsmTab.initTabs`
discovers tab classes through the ASM data table, which spans **every loaded jar**, so a module
contributes its tabs without Core naming them. Order is also registry order, so a hidden tab takes
a negative value and registers its retiring blocks first.

`initTabBlock(Class, event)` instantiates the block (triggering auto-registration) and assigns
it to this tab. `initTabItem(Class, event)` does the same for items.
`initTabBlockIfLoaded(modId, className, event)` and `initTabItemIfLoaded(...)` are the variants for
an entry whose class ships in *another* module: the class is named as a string and the entry is
skipped when that module is absent, so the tab keeps its order either way.

## Utility Classes

### RotationUtils

Rotates bounding boxes to match facing direction:

```java
// For NSEW and NSEWUD blocks:
AxisAlignedBB rotated = RotationUtils.rotateBoundingBoxByFacing(northFacingBox, facing);

// For HZEight blocks:
AxisAlignedBB rotated = RotationUtils.rotateBoundingBoxByFacing(northFacingBox, directionEight);
```

Define your bounding box as if the block faces **NORTH**. The utility handles all rotation math.

`RotationUtils.box16(x0, y0, z0, x1, y1, z1)` makes a box from sixteenths, and
`getAngleFromNorth(facing)` gives the angle to turn a north-facing model by.

### Saving positions

`SerializationUtils` writes lists of positions: `setPositionLongs` / `getPositionLongs` (packed,
two ints each) and `setPositionInts` / `getPositionInts` (x, y, z). The two layouts are not
interchangeable: a tile entity keeps the one its saves have. `getSavedData` loads or makes a
`WorldSavedData`.

### Packets about a block

`CsmBlockPacket` carries a position and `CsmBlockActionPacket` a position and an action ordinal.
A handler extends `CsmBlockPacketHandler`, which checks on the server thread that the player may
change the block (`CsmPacketUtils.mayEdit`) and that the tile entity is of the right class before
it calls `apply`. Each message still needs a packet class of its own.

### CsmText

`clean` strips formatting codes and control characters from text a player typed, `cleanAscii` keeps
printable ASCII only, and `brackets` / `coordinates` write a position.

### BlockUtils

Checks for adjacent blocks in specific directions:

```java
// Check if there's a specific block type to the east
boolean hasMount = BlockUtils.getIsBlockToSide(world, pos.east(), MyBlock.class);

// Relative facing (for rotated adjacency checks)
EnumFacing relative = BlockUtils.getRelativeFacing(blockFacing, EnumFacing.EAST);
```

## Quick Reference: Choosing a Base Class

| I need... | Use this base class |
|---|---|
| A simple full cube | `AbstractBlock` |
| A block that is nothing but constants | a factory and `CsmBlockSettings` |
| A block that faces N/S/E/W | `AbstractBlockRotatableNSEW` |
| A wall-mounted block (any face) | `AbstractBlockRotatableNSEWUD` |
| A sign/pole with 8 rotations | `AbstractBlockRotatableHZEight` |
| A redstone-reactive rotatable block | `AbstractPoweredBlockRotatableNSEWUD` |
| A full block set (fence+stairs+slab) | `AbstractBlockSetBasic` |
| Just a fence | `AbstractBlockFence` |
| Just stairs | `AbstractBlockStairs` |
| Just a slab | `AbstractBlockSlab` |
| A traffic signal pole | `AbstractBlockTrafficPole` |
| A diagonal traffic pole | `AbstractBlockTrafficPoleDiagonal` |
| The invisible cells of a multi-block unit | `AbstractBlockUnitTowardPart` (see "Units of Several Blocks") |

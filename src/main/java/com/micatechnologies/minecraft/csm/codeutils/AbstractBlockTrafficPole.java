package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.CsmConfig;
import java.util.Locale;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBanner;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCake;
import net.minecraft.block.BlockCarpet;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.BlockSnowBlock;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.jetbrains.annotations.NotNull;

/**
 * Abstract block class which provides the same common methods and properties as
 * {@link AbstractBlockRotatableNSEWUD} with the addition of traffic pole mounting properties
 *
 * @version 1.0
 * @see Block
 * @see AbstractBlock
 * @see AbstractBlockRotatableNSEWUD
 */
public abstract class AbstractBlockTrafficPole extends AbstractBlockRotatableNSEWUD {

  /**
   * Enumerated type representing the color of the traffic pole.
   */
  public enum TRAFFIC_POLE_COLOR implements IStringSerializable {
    BLACK,
    SILVER,
    TAN,
    WHITE,
    UNPAINTED;

    @Override
    public String getName() {
      return this.toString().toLowerCase(Locale.ROOT);
    }
  }

  /**
   * The east mounting property.
   *
   * @since 1.0
   */
  public static final PropertyBool MOUNT_EAST = PropertyBool.create("mounteast");

  /**
   * The west mounting property.
   *
   * @since 1.0
   */
  public static final PropertyBool MOUNT_WEST = PropertyBool.create("mountwest");

  /**
   * The up mounting property.
   *
   * @since 1.0
   */
  public static final PropertyBool MOUNT_UP = PropertyBool.create("mountup");

  /**
   * The down mounting property.
   *
   * @since 1.0
   */
  public static final PropertyBool MOUNT_DOWN = PropertyBool.create("mountdown");

  /**
   * Whether a vertical pole draws one more block of itself reaching down through the block under
   * it, to the ground.
   *
   * <p>Set when the pole stands on an {@link ICsmPostPassesThrough} block — a guardrail — which
   * stops short of the top of its cell. Without it the pole starts at the top of that cell and
   * hovers a block above the ground every other pole stands on. Derived in
   * {@link #getActualState}, never stored.</p>
   *
   * <p>Only the plain vertical poles carry it; a subclass that builds its own state container
   * leaves it out, and {@link #getActualState} only sets it where it exists. Named to sort
   * before {@code facing}: the blockstate supplies the extension from the two vertical facing
   * variants, because which way along the pole is DOWN depends on the facing, and a
   * {@code null} submodel from this property is what switches it off.</p>
   *
   * @since 2026.9
   */
  public static final PropertyBool EXTEND_DOWN = PropertyBool.create("extenddown");

  /**
   * The list of global ignore blocks. Matched by assignability, so an entry covers its subclasses
   * as well.
   *
   * <p>Every CSM block in this list is covered by the single {@link ICsmTrafficPoleIgnored} entry:
   * a block that draws its own mounting hardware -- crosswalk signal mounts, signal heads, sensor
   * housings, mast arm curves, beacons -- implements that marker itself rather than being named
   * here, which is what keeps this class free of any subsystem import. So does anything that
   * merely stands beside a pole, which a pole has no reason to bolt onto: trees, plantings, park
   * amenities, furniture, props, through the sub-interface {@link ICsmTrafficPoleBystander}.
   *
   * <p>The rest are vanilla blocks of the same two kinds: natural blocks whose geometry would not
   * align with a pole's mounting visuals (snow layers, plants, rails, wires, torches, carpets), and
   * things that stand or hang beside a pole rather than on it (flower pots, signs, banners, heads,
   * beds, chests, cakes, cauldrons, brewing stands, anvils, ladders, buttons, levers, pressure
   * plates, tripwire). They cannot implement a CSM interface, so they stay listed. Building
   * materials -- logs, walls, fences, glass -- are deliberately absent: a pole beside a wall is
   * mounted to it. Subclass relationships are honored: for example, {@link BlockBush} covers
   * flowers, saplings, tall grass, dead bushes, mushrooms, lily pads, double plants, and crops.
   */
  public static final Class<?>[] IGNORE_BLOCK =
      {ICsmTrafficPoleIgnored.class,
          BlockSnow.class, BlockSnowBlock.class, BlockBush.class, BlockLeaves.class,
          BlockVine.class, BlockCarpet.class, BlockTorch.class, BlockRedstoneWire.class,
          BlockRailBase.class, BlockCactus.class, BlockReed.class, BlockWeb.class,
          BlockFlowerPot.class, BlockSign.class, BlockBanner.class, BlockSkull.class,
          BlockBed.class, BlockChest.class, BlockEnderChest.class, BlockCake.class,
          BlockCauldron.class, BlockBrewingStand.class, BlockAnvil.class, BlockLadder.class,
          BlockButton.class, BlockLever.class, BlockBasePressurePlate.class,
          BlockTripWireHook.class, BlockTripWire.class};


  /**
   * Cached combined ignore-block array (global + subclass-specific), computed lazily on first use
   * to avoid array allocation on every getActualState() call.
   */
  private volatile Class<?>[] cachedCombinedIgnoreBlock;

  /**
   * Constructs an {@link AbstractBlockTrafficPole} instance.
   *
   * @since 1.0
   */
  public AbstractBlockTrafficPole() {
    this(Material.ROCK);
  }

  /**
   * Constructs an {@link AbstractBlockTrafficPole} instance with an explicit material.
   *
   * <p>Every pole is {@link Material#ROCK}; this overload exists so that a subclass whose
   * registry name is a constructor argument can run code before {@code super()} through the
   * argument expression, since {@link #getBlockRegistryName()} is called from the
   * {@link AbstractBlock} constructor. See {@code BlockTrafficPolePedestal}.
   *
   * @param material the block material
   *
   * @since 2026.9.4
   */
  protected AbstractBlockTrafficPole(Material material) {
    this(null, material);
  }

  /**
   * Constructs an instance of a class that is used for more than one block.
   *
   * @param registryName the registry name, or {@code null} if the class overrides
   *                     {@link #getBlockRegistryName()}
   * @param material     the material of the block
   *
   * @since 2026.12
   */
  protected AbstractBlockTrafficPole(@Nullable String registryName, Material material) {
    super(registryName, material, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  /**
   * Retrieves the bounding box of the block.
   *
   * @param state  the block state
   * @param source the block access
   * @param pos    the block position
   *
   * @return The bounding box of the block.
   *
   * @since 1.0
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return SQUARE_BOUNDING_BOX;
  }

  /**
   * Retrieves whether the block is an opaque cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is an opaque cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block is a full cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is a full cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return true;
  }

  /** A pole is thinner than its cell: a player beside it is not inside a solid block. */
  @Override
  protected boolean leavesRoomInCell(IBlockState state) {
    return true;
  }

  /** The box of a pole does not depend on its mounts; the ones with a base override this. */
  @Override
  protected boolean boundingBoxNeedsActualState() {
    return false;
  }

  /**
   * Retrieves whether the block connects to redstone.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return {@code true} if the block connects to redstone, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return false;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  /**
   * Creates a new {@link BlockStateContainer} for the block with the required property for
   * rotation.
   *
   * @return a new {@link BlockStateContainer} for the block
   *
   * @see Block#createBlockState()
   * @since 1.0
   */
  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, MOUNT_EAST, MOUNT_WEST, MOUNT_UP, MOUNT_DOWN,
        EXTEND_DOWN);
  }

  /**
   * Updates the block state based on the presence of adjacent blocks, considering the block's
   * facing direction.
   * <p>
   * This method is called to retrieve the actual state of the block, taking into account its
   * environment. It checks for the presence of blocks in each direction (east, west, north, south,
   * up, down) relative to the block's facing direction. The method uses helper methods to determine
   * if there are blocks adjacent to the block and updates the block state with properties
   * indicating the presence of these blocks.
   * </p>
   *
   * @param state   The current block state.
   * @param worldIn The world in which the block is located.
   * @param pos     The position of the block in the world.
   *
   * @return The updated block state with properties indicating the presence of adjacent blocks.
   */
  @Override
  @SuppressWarnings("deprecation")
  public @NotNull IBlockState getActualState(IBlockState state,
      @NotNull
      IBlockAccess worldIn,
      @NotNull
      BlockPos pos) {
    EnumFacing facing = state.getValue(FACING);

    if (cachedCombinedIgnoreBlock == null) {
      cachedCombinedIgnoreBlock = buildCombinedIgnoreBlock(getIgnoreBlock());
    }
    Class<?>[] ignoreBlock = cachedCombinedIgnoreBlock;

    // Check for blocks in each direction relative to the block's facing direction.
    // Uses the precomputed rotation lookup table (BlockUtils.getRelativeFacingOpposite) so
    // the 4 per-frame switch evaluations + 4 getOpposite() calls collapse to 4 array reads.
    boolean isBlockToEast = isMountableAdjacent(worldIn,
        pos.offset(BlockUtils.getRelativeFacingOpposite(facing, EnumFacing.EAST)),
        ignoreBlock);
    boolean isBlockToWest = isMountableAdjacent(worldIn,
        pos.offset(BlockUtils.getRelativeFacingOpposite(facing, EnumFacing.WEST)),
        ignoreBlock);
    boolean isBlockAbove = isMountableAdjacent(worldIn,
        pos.offset(BlockUtils.getRelativeFacingOpposite(facing, EnumFacing.UP)), ignoreBlock);
    boolean isBlockBelow = isMountableAdjacent(worldIn,
        pos.offset(BlockUtils.getRelativeFacingOpposite(facing, EnumFacing.DOWN)),
        ignoreBlock);

    // Update the block state with the presence of blocks in each direction
    IBlockState actual = state.withProperty(MOUNT_EAST, isBlockToEast)
        .withProperty(MOUNT_WEST, isBlockToWest)
        .withProperty(MOUNT_UP, isBlockAbove).withProperty(MOUNT_DOWN, isBlockBelow);
    if (actual.getPropertyKeys().contains(EXTEND_DOWN)) {
      // Only a pole standing upright reaches down: lying on its side, nothing under it is
      // something it would stand on.
      boolean upright = facing == EnumFacing.UP || facing == EnumFacing.DOWN;
      actual = actual.withProperty(EXTEND_DOWN, upright
          && worldIn.getBlockState(pos.down()).getBlock() instanceof ICsmPostPassesThrough);
    }
    return actual;
  }

  /**
   * Builds a combined ignore-block array by merging the global {@link #IGNORE_BLOCK} list with
   * the subclass-specific list returned by {@link #getIgnoreBlock()}. This is used by both
   * {@link AbstractBlockTrafficPole} and {@link AbstractBlockTrafficPoleDiagonal} to avoid
   * duplicating the merge logic.
   *
   * @param blockSpecificIgnore the subclass-specific ignore list (may be {@code null})
   *
   * @return the combined ignore-block array
   */
  protected static Class<?>[] buildCombinedIgnoreBlock(Class<?>[] blockSpecificIgnore) {
    if (blockSpecificIgnore == null) {
      return IGNORE_BLOCK;
    }
    Class<?>[] combined = new Class<?>[IGNORE_BLOCK.length + blockSpecificIgnore.length];
    System.arraycopy(IGNORE_BLOCK, 0, combined, 0, IGNORE_BLOCK.length);
    System.arraycopy(blockSpecificIgnore, 0, combined, IGNORE_BLOCK.length,
        blockSpecificIgnore.length);
    return combined;
  }

  /**
   * The box of a tube lying along Z in the middle of its cell, which is how a pole's model lies.
   *
   * @param radius the tube's radius in sixteenths of a block
   *
   * @return the box
   */
  protected static AxisAlignedBB centredBox(double radius) {
    double lo = (8.0 - radius) / 16.0;
    double hi = (8.0 + radius) / 16.0;
    return new AxisAlignedBB(lo, lo, 0.0, hi, hi, 1.0);
  }

  /**
   * Whether a pole that stops against a block stops in the open: at air, water, snow layers,
   * plants and the other things nothing would be bolted to. A block that is only
   * {@link ICsmTrafficPoleIgnored} is not one of them: a signal head on the pole's top is solid
   * hardware the tube runs straight into. A {@link ICsmTrafficPoleBystander} (a tree, a bench, a
   * crate) is.
   *
   * @param worldIn the world
   * @param pos     the position beyond the pole's end
   * @param block   the block there
   *
   * @return {@code true} if the end is in the open
   */
  protected static boolean isOpenEnd(IBlockAccess worldIn, BlockPos pos, Block block) {
    if (worldIn.isAirBlock(pos) || block.isReplaceable(worldIn, pos)
        || block instanceof ICsmTrafficPoleBystander) {
      return true;
    }
    Class<?> blockClass = block.getClass();
    for (Class<?> ignored : IGNORE_BLOCK) {
      if (ignored != ICsmTrafficPoleIgnored.class && ignored.isAssignableFrom(blockClass)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether an end of a pole is the foot of an upright one, on something that is not pole
   * hardware itself: another pole, or a CSM block that draws its own mount, meets it flush.
   *
   * @param facing the pole's facing
   * @param end    the direction the end points in
   * @param block  the block beyond it
   *
   * @return {@code true} if the end stands on the ground
   */
  protected static boolean standsOnGround(EnumFacing facing, EnumFacing end, Block block) {
    return end == EnumFacing.DOWN && facing.getAxis() == EnumFacing.Axis.Y
        && !(block instanceof AbstractBlockTrafficPole)
        && !(block instanceof ICsmTrafficPoleIgnored);
  }

  /**
   * Checks whether a pole should render a mount/connector for the block at {@code pos}. This
   * applies two filters on top of the vanilla "is something solid here" test: the compiled
   * class-based ignore list ({@link #IGNORE_BLOCK} + subclass additions) and the user-managed,
   * config-driven registry-name ignore set
   * ({@link CsmConfig#getTrafficPoleIgnoreBlockIds()}). The config set is read by reference on
   * every call, so edits made through {@code /csm poleignore} or {@code /csm reloadconfig} take
   * effect on the next block update with no explicit cache invalidation required here.
   *
   * @param worldIn     the world/block access
   * @param pos         the adjacent position to test
   * @param ignoreBlock the combined class-based ignore array
   *
   * <p>Public rather than protected because the mast arm curve needs the same three filters and
   * is deliberately not a subclass: it is horizontally rotatable only, where this class is
   * six-way, so inheriting would give it up/down facings that a curve cannot have. Sharing the
   * method is what keeps the two from drifting apart.
   *
   * @return {@code true} if the pole should render a connector toward {@code pos}
   */
  public static boolean isMountableAdjacent(IBlockAccess worldIn, BlockPos pos,
      Class<?>[] ignoreBlock) {
    IBlockState state = worldIn.getBlockState(pos);
    ResourceLocation registryName = state.getBlock().getRegistryName();
    if (registryName != null
        && CsmConfig.getTrafficPoleIgnoreBlockIds().contains(registryName)) {
      return false;
    }
    if (isIgnoredForItsState(worldIn, pos, state)) {
      return false;
    }
    if (isFlatOverlayAt(worldIn, pos, state)) {
      return false;
    }
    return BlockUtils.getIsBlockToSide(worldIn, pos, ignoreBlock);
  }

  /**
   * The fourth filter: a flat overlay is never something a pole mounts to.
   *
   * <p>Road paint, floor finishes, manhole and grate covers and the like are a skin of a block
   * laid over whatever is under them, and a pole that drew a mount toward one reached for a stripe
   * of paint. Named classes cannot cover them, since another mod's road markings are among them,
   * so this goes by shape: a block whose box covers its whole footprint but stands no more than a
   * sixteenth tall (carpet height) is an overlay, whichever mod it is from.</p>
   *
   * <p>Asking a neighbour for its box can come straight back here: a rotatable block's box is
   * worked out from its actual state, and a neighbouring pole's actual state asks this pole for
   * its box in turn, so two poles side by side recursed until the stack overflowed. A check
   * already in progress on this thread therefore answers {@code false} to the nested one. That
   * nested answer only shapes a neighbour's mounts while its box is measured, and no pole's
   * mounts make its box flat, so the outer answer is unchanged. Per thread, since chunks are
   * tessellated on several.</p>
   *
   * @param worldIn the world/block access
   * @param pos     the adjacent position to test
   * @param state   the block state there
   *
   * @return {@code true} if the block there is a flat overlay
   */
  private static boolean isFlatOverlayAt(IBlockAccess worldIn, BlockPos pos, IBlockState state) {
    if (state.getMaterial() == Material.AIR) {
      return false;
    }
    boolean[] inProgress = FLAT_OVERLAY_CHECK_IN_PROGRESS.get();
    if (inProgress[0]) {
      return false;
    }
    inProgress[0] = true;
    try {
      return isFlatOverlay(state.getBoundingBox(worldIn, pos));
    } catch (RuntimeException e) {
      return false;   // a block whose box needs more context than a neighbour lookup gives
    } finally {
      inProgress[0] = false;
    }
  }

  /** Set while {@link #isFlatOverlayAt} measures a neighbour's box on this thread. */
  private static final ThreadLocal<boolean[]> FLAT_OVERLAY_CHECK_IN_PROGRESS =
      ThreadLocal.withInitial(() -> new boolean[1]);

  /**
   * Whether a block box is a flat overlay: its whole footprint, at most a sixteenth tall.
   * Package-private for the test.
   *
   * @param box the block's bounding box, in block units
   *
   * @return {@code true} for a flat overlay
   */
  static boolean isFlatOverlay(@Nullable AxisAlignedBB box) {
    if (box == null) {
      return false;
    }
    double footprint = 1.0 - 0.05;
    return box.maxY - box.minY <= 1.0 / 16 + 1e-4
        && box.maxX - box.minX >= footprint && box.maxZ - box.minZ >= footprint;
  }

  /**
   * The third filter: blocks a pole should ignore only in some of their states.
   *
   * <p>{@link #IGNORE_BLOCK} is type-based, so it can only say "always" or "never". That is
   * the wrong answer for a block whose mounting hardware is part of its configuration rather
   * than its type. A block implementing {@link ICsmTrafficPoleStateIgnored} is asked per placed
   * block instead, so it can be ignored in one state and mounted in another.
   *
   * <p>Today that is the dynamic street sign, which is ignored on its hanging mounts and
   * mountable on its flat one. The rule itself lives with the sign, not here.
   *
   * @param worldIn the world/block access
   * @param pos     the adjacent position to test
   * @param state   the block state there
   *
   * @return {@code true} if this particular block, in its current state, should be ignored
   */
  private static boolean isIgnoredForItsState(IBlockAccess worldIn, BlockPos pos,
      IBlockState state) {
    Block block = state.getBlock();
    return block instanceof ICsmTrafficPoleStateIgnored
        && ((ICsmTrafficPoleStateIgnored) block).isIgnoredForTrafficPole(worldIn, pos);
  }

  /**
   * Abstract method which must be implemented to return the block classes of blocks which should be
   * ignored when checking for adjacent blocks.
   *
   * @return Array of block classes to ignore when checking for adjacent blocks.
   */
  public abstract Class<?>[] getIgnoreBlock();

  public abstract TRAFFIC_POLE_COLOR getTrafficPoleColor();

  /**
   * The radius of this pole's tube, in sixteenths of a block.
   *
   * <p>An accessory whose geometry is cut to meet a pole -- the mast arm curve's root cell --
   * picks the joint it was generated for from this number. The pole family's own mount stubs
   * do not need it: a stub is one model reused everywhere, because it only ever leaves the
   * pole's own block face. The default is the 12-across pole family; the thin pole and the
   * pedestal pole override it.
   *
   * @return the tube radius in 1/16 block units
   *
   * @since 2026.9
   */
  public double getPoleRadius() {
    return 6.0D;
  }
}

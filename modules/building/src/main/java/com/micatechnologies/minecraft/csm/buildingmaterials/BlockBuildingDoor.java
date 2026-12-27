package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmExtendedBlockState;
import com.micatechnologies.minecraft.csm.codeutils.ICsmCentredThinWall;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorCard;
import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorLeaf;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockPane;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;

/**
 * A door: interior wood, hollow metal, fire, exit, storefront or residential. One class,
 * constructed by registry name ({@code door_<style>_<colour>}).
 *
 * <p>Two blocks, a lower and an upper half, as a vanilla door is, and the state is split between
 * them the same way: the lower half stores the facing (the way to the inside: the way the player
 * faced when placing it, from outside) and whether it is open; the upper half stores the hinge
 * side, whether a {@link ItemDoorCloser door closer} is fitted, and whether the door is
 * {@link #REVERSED reversed} ({@link DoorSwingDirection}). Each half reads the rest from the other
 * as actual state. Most kinds hang as a vanilla door does, the leaf along the outside face of the
 * cell, and swing inward; the exit, storefront and fire doors swing outward, as real ones do, with
 * the leaf along the inside face ({@link #outswing()}); any placed door may be reversed from its
 * kind's default ({@link #outward}), by sneaking as it is placed or with the
 * {@link ItemDoorSwingTool door swing tool}.</p>
 *
 * <ul>
 *   <li><b>At rest</b> a door is baked models: no tile entity. Only while it swings does its
 *   upper half have one, {@link TileEntityDoorSwing}, on the clients only, whose renderer turns
 *   the closed model about the hinge and which takes itself away when the swing is over. Whether
 *   the swing is drawn or the door snaps is each client's own choice ({@code animateDoors}).</li>
 *   <li><b>Pairs.</b> A door placed beside another hinges on its far side, turning a shut
 *   neighbour round if need be, so the two meet at the latch; a pair opens and closes
 *   together.</li>
 *   <li><b>Redstone</b> holds a door open while it is powered.</li>
 *   <li><b>A door closer</b>, fitted with the item, shuts the door three seconds after it is
 *   opened. Sneak-clicking the door with an empty hand takes it off again.</li>
 *   <li><b>A keypad</b> linked to the door locks it: it then opens from outside only with the
 *   code, and from inside as ever. Locks are kept in {@link DoorLocks}, since no state bit is
 *   left.</li>
 * </ul>
 *
 * <p>The models come from {@code dev-env-utils/scripts/gen_doors.py}.</p>
 *
 * @version 1.4
 * @since 2026.9
 */
public class BlockBuildingDoor extends AbstractBlock implements ICsmTileEntityProvider,
    ICsmDoorLeaf {

  /**
   * Which half of the door a block is.
   *
   * @since 1.0
   */
  public enum Half implements IStringSerializable {
    LOWER, UPPER;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  /**
   * Which side the hinges are on, seen from outside.
   *
   * @since 1.0
   */
  public enum Hinge implements IStringSerializable {
    LEFT, RIGHT;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  public static final PropertyEnum<Half> HALF = PropertyEnum.create("half", Half.class);
  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyBool OPEN = PropertyBool.create("open");
  public static final PropertyEnum<Hinge> HINGE = PropertyEnum.create("hinge", Hinge.class);
  public static final PropertyBool CLOSER = PropertyBool.create("closer");
  /**
   * Whether the door is swinging. Actual state only, never stored: it is whether the upper half
   * has a {@link TileEntityDoorSwing}, and the models draw nothing while it is true.
   */
  public static final PropertyBool SWING = PropertyBool.create("swing");
  /**
   * Whether the door swings the other way from its kind's default: out for most doors, in for the
   * exit, storefront and fire doors. Stored in the upper half, in the bit that used to say it was
   * swinging.
   */
  public static final PropertyBool REVERSED = PropertyBool.create("reversed");
  /**
   * Which way a door centred in a wall of panes is moved, in world directions, or null where it
   * hangs as ever (#395, {@link DoorCentring}). Unlisted, read from the neighbours as each half
   * is drawn: a listed property would double the baked variants of every door for something
   * that only moves the quads, which {@link DoorCentringModel} does.
   */
  public static final IUnlistedProperty<EnumFacing> CENTRE = new IUnlistedProperty<EnumFacing>() {
    @Override
    public String getName() {
      return "centre";
    }

    @Override
    public boolean isValid(EnumFacing value) {
      return true;
    }

    @Override
    public Class<EnumFacing> getType() {
      return EnumFacing.class;
    }

    @Override
    public String valueToString(EnumFacing value) {
      return String.valueOf(value);
    }
  };

  /** How long a swing takes, in ticks. SHARED with {@link TileEntityDoorSwingRenderer}. */
  static final int SWING_TICKS = 8;
  /** How long a door closer holds the door open, in ticks. */
  static final int CLOSER_TICKS = 60;
  /**
   * The block event that tells every client a door has started to swing: param bit 1 opening,
   * and above it which halves move ({@link #MOVE_BOTH}, {@link #MOVE_LOWER}, {@link #MOVE_UPPER};
   * only a Dutch door moves one half alone).
   */
  static final int EVENT_SWING = 2;
  /** Both halves of the leaf move together: every door but a Dutch door's half. */
  static final int MOVE_BOTH = 0;
  /** Only the lower half moves (a Dutch door opened whole while its top already stood open). */
  static final int MOVE_LOWER = 1;
  /** Only the upper half moves (a Dutch door's top). */
  static final int MOVE_UPPER = 2;
  /**
   * The block event that tells every client a door's move is over (#352): drop a finished move and
   * redraw the door from its state now. SHARED with {@link BlockCustomDoor} and
   * {@link BlockCathedralDoor}, whose own move events are 1 and 2.
   */
  static final int EVENT_SETTLE = 3;
  /**
   * The block event that tells every client to redraw the cells round a door whose side changed
   * (#395): whether it is centred may have changed, and with it the door beside it in a pair and
   * the panes that join it, which can be two cells from the change -- further than the redraw a
   * block change makes by itself.
   */
  private static final int EVENT_REDRAW = 4;

  /** SHARED with gen_doors: the leaf's thickness, and so its plane, in blocks. */
  private static final double LEAF = 1.75 / 16;
  private static final AxisAlignedBB CLOSED_NORTH = new AxisAlignedBB(0, 0, 1 - LEAF, 1, 1, 1);
  private static final AxisAlignedBB CLOSED_OUT_NORTH = new AxisAlignedBB(0, 0, 0, 1, 1, LEAF);
  private static final AxisAlignedBB OPEN_LEFT_NORTH = new AxisAlignedBB(0, 0, 0, LEAF, 1, 1);
  private static final AxisAlignedBB OPEN_RIGHT_NORTH =
      new AxisAlignedBB(1 - LEAF, 0, 0, 1, 1, 1);

  /**
   * When each door that shuts itself is due to, per world, as a world tick: the last time it was
   * opened by hand plus its hold time -- a fitted closer's, or a custom door's auto-close. The
   * scheduled tick reads it ({@link #closeDue}) rather than shutting outright, because a tick
   * cannot be moved or cancelled once scheduled, and a second schedule for the same block is
   * dropped while the first is pending: a door shut by hand and opened again before its time was
   * up slammed on the first opening's tick, long before the second opening's time was up (issue
   * #234). Not saved: after a restart a pending tick shuts the door as it always did.
   */
  private static final Map<World, Map<BlockPos, Long>> CLOSE_AT =
      Collections.synchronizedMap(new WeakHashMap<>());

  /**
   * When each door's latest move ends, by the cell whose tick ends it (#352). A door clicked again
   * mid-swing asks for a second tick at a cell that already has one pending, which the server
   * drops; the pending tick finds the move still going and waits on for it ({@link #settleDue}).
   */
  private static final Map<World, Map<BlockPos, Long>> SETTLE_AT =
      Collections.synchronizedMap(new WeakHashMap<>());

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();
  static final ThreadLocal<Hinge> PENDING_HINGE = new ThreadLocal<>();
  private static final ThreadLocal<Boolean> PENDING_REVERSED = new ThreadLocal<>();
  /** A neighbour to turn round to pair with the door being placed, or null. */
  private static final ThreadLocal<BlockPos> PENDING_FLIP = new ThreadLocal<>();

  private final String registryName;

  /**
   * Constructs a {@link BlockBuildingDoor}.
   *
   * @param registryName {@code door_<style>_<colour>}
   *
   * @since 1.0
   */
  public BlockBuildingDoor(String registryName) {
    super(pendingMaterial(registryName), metal(registryName) ? SoundType.METAL : SoundType.WOOD,
        metal(registryName) ? "pickaxe" : "axe", 0, 3F, 15F, 0F, 0);
    this.registryName = registryName;
    setDefaultState(blockState.getBaseState().withProperty(HALF, Half.LOWER)
        .withProperty(FACING, EnumFacing.NORTH).withProperty(OPEN, false)
        .withProperty(HINGE, Hinge.LEFT).withProperty(CLOSER, false).withProperty(SWING, false)
        .withProperty(REVERSED, false));
    PENDING_REGISTRY_NAME.remove();
  }

  private static boolean metal(String registryName) {
    return registryName.contains("metal") || registryName.contains("storefront")
        || registryName.contains("trailer");
  }

  /**
   * Whether this is the narrow leaf of a 1.5-leaf pair ({@code door_hosp_*_narrow}): an 8 px leaf
   * hinged in the middle of its cell beside a fixed sidelite. It pairs with the full leaf of its
   * own finish ({@link #pairFamily}), takes no closer, and stays shut when a hand opens the full
   * leaf -- held by its bolts, as a real inactive leaf is -- but opens with it on redstone, and
   * opens both when it is clicked itself.
   *
   * @return whether the leaf is narrow
   *
   * @since 1.2
   */
  public boolean narrow() {
    return getBlockRegistryName().endsWith("_narrow");
  }

  /**
   * The doors this one pairs with: its own kind, and a narrow leaf with the full leaf of its finish.
   *
   * @return the registry name of the full leaf
   *
   * @since 1.2
   */
  protected String pairFamily() {
    String n = getBlockRegistryName();
    return n.endsWith("_narrow") ? n.substring(0, n.length() - "_narrow".length()) : n;
  }

  /**
   * Whether a door of {@code other}'s kind can make a pair with this one.
   *
   * @param other the other block
   * @return whether the two pair
   *
   * @since 1.2
   */
  protected boolean pairsWith(Block other) {
    return other == this || other instanceof BlockBuildingDoor
        && other.getClass() == getClass()
        && ((BlockBuildingDoor) other).pairFamily().equals(pairFamily());
  }

  /**
   * Whether this kind of door always has its closer: the smoke barrier doors, which a real code
   * requires to be self-closing. Their upper half reads the closer bit as set whatever the meta
   * says, the closer cannot be taken off, and breaking one drops no closer item.
   *
   * @return whether the closer is built in
   *
   * @since 1.2
   */
  public boolean builtInCloser() {
    return getBlockRegistryName().startsWith("door_smoke_");
  }

  /**
   * Where a left-hinged leaf turns, in blocks from its cell's west edge (inside to the north).
   * SHARED with gen_doors.PIVOT and NARROW_PIVOT_X.
   *
   * @return the pivot's x
   *
   * @since 1.2
   */
  public double pivotX() {
    return (narrow() ? 8.875 : 0.875) / 16;
  }

  /**
   * How long the door takes to open or shut, in ticks: a swing, or a slide.
   *
   * @return the ticks
   *
   * @since 1.2
   */
  public int motionTicks() {
    return SWING_TICKS;
  }

  /** The door block at {@code pos}, or null. */
  @Nullable
  protected static BlockBuildingDoor doorAt(IBlockAccess world, BlockPos pos) {
    Block b = world.getBlockState(pos).getBlock();
    return b instanceof BlockBuildingDoor ? (BlockBuildingDoor) b : null;
  }

  private static Material pendingMaterial(String registryName) {
    PENDING_REGISTRY_NAME.set(registryName);
    return metal(registryName) ? Material.IRON : Material.WOOD;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  /**
   * Whether this kind of door swings out, toward the outside, unless a placed one is
   * {@link #REVERSED reversed}. Which way a particular door swings is {@link #outward}.
   *
   * @return whether the kind swings out by default
   *
   * @since 1.0
   */
  public boolean outswing() {
    return DoorSwingDirection.outswingKind(getBlockRegistryName());
  }

  /**
   * Whether this placed door swings out, toward the outside, rather than in: its kind's default,
   * the other way if it is reversed. A door that swings out hangs along the inside face of the
   * cell -- the depth mirror of one that swings in -- and turns outward about a pivot there, so the
   * open leaf lies along the jamb inside its own cell either way. Nothing else changes: the facing
   * is still the way to the inside, and the inside is still the side a keypad lock lets out freely.
   *
   * @param door the whole door's state ({@link #whole}), which carries the upper half's bit
   *
   * @return whether the door swings out
   *
   * @since 1.1
   */
  public boolean outward(IBlockState door) {
    return DoorSwingDirection.outward(outswing(), door.getValue(REVERSED));
  }

  /**
   * Whether a door of this kind can be made to swing the other way. A custom door's movement is
   * set in the Door Workshop instead.
   *
   * @return whether the direction can be reversed
   *
   * @since 1.1
   */
  protected boolean reversible() {
    return true;
  }

  protected boolean glazed() {
    String n = getBlockRegistryName();
    return n.contains("lite") || n.contains("fire") || n.contains("storefront")
        || n.contains("glass") || n.contains("trailer") || n.contains("smoke")
        || n.contains("lead") || n.contains("cottage") || n.contains("modern")
        || n.contains("windowed");
  }

  /**
   * Whether this kind of door shuts itself once opened by hand, with no closer fitted: a saloon
   * door's spring hinges.
   *
   * @return whether it shuts itself
   *
   * @since 1.4
   */
  public boolean shutsItself() {
    return false;
  }

  /**
   * How long the door stands open before it shuts itself, with a closer or on its own springs.
   *
   * @return the ticks
   *
   * @since 1.4
   */
  protected int closerTicks() {
    return CLOSER_TICKS;
  }

  /**
   * Whether a door closer can be fitted. Not to a narrow leaf (held by its bolts), a door that
   * shuts itself, or a Dutch door, whose top opens on its own.
   *
   * @return whether it takes a closer
   *
   * @since 1.4
   */
  public boolean takesCloser() {
    return !narrow() && !shutsItself();
  }

  /**
   * The {@link #REVERSED} value the door's shut models are looked up with, for the swing renderer.
   * A Dutch door keeps its open top in that bit, and has no reversed models.
   *
   * @param door the whole door's state
   *
   * @return the bit to draw with
   *
   * @since 1.4
   */
  boolean drawnReversed(IBlockState door) {
    return door.getValue(REVERSED);
  }

  // --- state --------------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmExtendedBlockState(this,
        new IProperty[]{HALF, FACING, OPEN, HINGE, CLOSER, SWING, REVERSED},
        new IUnlistedProperty[]{CENTRE});
  }

  /**
   * Adds {@link #CENTRE}: which way the door is moved to stand in line with the panes either side
   * of it, or nothing. Read from the neighbours each time a half is drawn, never stored.
   *
   * @since 1.3
   */
  @Override
  @Nonnull
  public IBlockState getExtendedState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    if (!(state instanceof IExtendedBlockState) || !centrable()
        || !((IExtendedBlockState) state).getUnlistedNames().contains(CENTRE)) {
      return state;
    }
    BlockPos lowerPos = lower(state, pos);
    IBlockState lowerState = world.getBlockState(lowerPos);
    if (lowerState.getBlock() != this || lowerState.getValue(HALF) != Half.LOWER
        || !centred(world, lowerPos, lowerState.getValue(FACING))) {
      return state;
    }
    EnumFacing facing = lowerState.getValue(FACING);
    // Toward the inside for a door hung on the outside face (it swings in), and back.
    EnumFacing way = outward(state) ? facing.getOpposite() : facing;
    return ((IExtendedBlockState) state).withProperty(CENTRE, way);
  }

  // --- centred in a wall of panes (#395) -------------------------------------------------------

  /**
   * Whether this kind of door centres itself between panes: the swinging doors. A sliding door
   * already stands in the middle of the wall, and a custom door's movement and drawing are its
   * own.
   *
   * @return whether it can be centred
   *
   * @since 1.3
   */
  public boolean centrable() {
    return getClass() == BlockBuildingDoor.class;
  }

  /**
   * Whether the door whose lower half is at {@code lowerPos} hangs on its cell's centre plane, in
   * line with thin centred walls -- glass panes, iron bars, CSM glazing, partitions -- on both
   * sides of it ({@link DoorCentring}).
   *
   * @param world    the world
   * @param lowerPos the door's lower half
   * @param facing   its facing
   *
   * @return whether it is centred
   *
   * @since 1.3
   */
  public boolean centred(IBlockAccess world, BlockPos lowerPos, EnumFacing facing) {
    return centrable() && DoorCentring.centred(
        sideMeetsPane(world, lowerPos, facing.rotateYCCW(), facing),
        sideMeetsPane(world, lowerPos, facing.rotateY(), facing));
  }

  /** Whether the door at {@code lowerPos} is centred, from either half's position. */
  boolean centredAt(IBlockAccess world, BlockPos pos) {
    IBlockState state = world.getBlockState(pos);
    if (state.getBlock() != this) {
      return false;
    }
    BlockPos lowerPos = lower(state, pos);
    IBlockState lowerState = world.getBlockState(lowerPos);
    return lowerState.getBlock() == this && lowerState.getValue(HALF) == Half.LOWER
        && centred(world, lowerPos, lowerState.getValue(FACING));
  }

  private static boolean sideMeetsPane(IBlockAccess world, BlockPos lowerPos, EnumFacing side,
      EnumFacing facing) {
    BlockPos next = lowerPos.offset(side);
    DoorCentring.Beside lower = beside(world, next, facing);
    DoorCentring.Beside upper = beside(world, next.up(), facing);
    DoorCentring.Beside farLower = DoorCentring.Beside.OTHER;
    DoorCentring.Beside farUpper = DoorCentring.Beside.OTHER;
    if (lower == DoorCentring.Beside.DOOR) {
      BlockPos far = next.offset(side);
      farLower = beside(world, far, facing);
      farUpper = beside(world, far.up(), facing);
    }
    return DoorCentring.sideMeetsPane(lower, upper, farLower, farUpper);
  }

  /**
   * What stands at {@code pos}, beside a door facing {@code facing}: a thin centred wall, a door
   * that centres facing the same way (its lower half), or something else. Only stored states and
   * the neighbouring door's other half are read, never a pane's own actual state, so a pane asking
   * whether to join a door ({@link #canBeConnectedTo}) cannot come back round to itself.
   */
  static DoorCentring.Beside beside(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    IBlockState state = world.getBlockState(pos);
    Block block = state.getBlock();
    if (block instanceof BlockPane || block instanceof ICsmCentredThinWall
        && ((ICsmCentredThinWall) block).isCentredThinWall(state, world, pos)) {
      return DoorCentring.Beside.PANE;
    }
    if (block instanceof BlockAutoSlidingDoor && ((BlockAutoSlidingDoor) block).fixed()) {
      // A sliding door's fixed sidelite: its glass stands near the middle of the wall.
      return DoorCentring.Beside.PANE;
    }
    if (block instanceof BlockBuildingDoor && ((BlockBuildingDoor) block).centrable()
        && state.getValue(HALF) == Half.LOWER && state.getValue(FACING) == facing) {
      return DoorCentring.Beside.DOOR;
    }
    return DoorCentring.Beside.OTHER;
  }

  /**
   * A centred door is joined by the panes beside it, so a pane runs on to the door's edge rather
   * than stopping short in the middle of its own cell. Only along the wall, and only while the door
   * is centred: a door at the end of a run of panes is left alone, as before.
   *
   * @since 1.3
   */
  @Override
  public boolean canBeConnectedTo(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    if (!centrable() || facing.getAxis() == EnumFacing.Axis.Y) {
      return false;
    }
    IBlockState state = world.getBlockState(pos);
    if (state.getBlock() != this) {
      return false;
    }
    BlockPos lowerPos = lower(state, pos);
    IBlockState lowerState = world.getBlockState(lowerPos);
    if (lowerState.getBlock() != this || lowerState.getValue(HALF) != Half.LOWER) {
      return false;
    }
    EnumFacing f = lowerState.getValue(FACING);
    return facing.getAxis() != f.getAxis() && centred(world, lowerPos, f);
  }

  /**
   * The upper half's bit 4 is {@link #REVERSED}; it said "swinging" before any door could be
   * reversed, and {@link TileEntityDoorSwing#update} puts right the rare door saved mid-swing by
   * that version. {@link #SWING} is never stored.
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    if (DoorSwingDirection.isUpper(meta)) {
      return getDefaultState().withProperty(HALF, Half.UPPER)
          .withProperty(HINGE, DoorSwingDirection.hingeRight(meta) ? Hinge.RIGHT : Hinge.LEFT)
          .withProperty(CLOSER, DoorSwingDirection.closer(meta) || builtInCloser())
          .withProperty(REVERSED, DoorSwingDirection.reversed(meta));
    }
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(OPEN, (meta & 4) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    if (state.getValue(HALF) == Half.UPPER) {
      return DoorSwingDirection.upperMeta(state.getValue(HINGE) == Hinge.RIGHT,
          state.getValue(CLOSER), state.getValue(REVERSED));
    }
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(OPEN) ? 4 : 0);
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess worldIn,
      @Nonnull BlockPos pos) {
    BlockPos upperPos = pos;
    if (state.getValue(HALF) == Half.LOWER) {
      upperPos = pos.up();
      IBlockState up = worldIn.getBlockState(upperPos);
      if (up.getBlock() == this && up.getValue(HALF) == Half.UPPER) {
        state = state.withProperty(HINGE, up.getValue(HINGE))
            .withProperty(CLOSER, up.getValue(CLOSER))
            .withProperty(REVERSED, up.getValue(REVERSED));
      }
    } else {
      IBlockState down = worldIn.getBlockState(pos.down());
      if (down.getBlock() == this && down.getValue(HALF) == Half.LOWER) {
        state = state.withProperty(FACING, down.getValue(FACING))
            .withProperty(OPEN, down.getValue(OPEN));
      }
    }
    // A chunk being built reads through a ChunkCache, whose getTileEntity only looks; a world's
    // would try to make one, which for a door is a no-op (createNewTileEntity makes none).
    return state.withProperty(SWING,
        BlockUtils.getTileEntitySafe(worldIn, upperPos) instanceof TileEntityDoorSwing);
  }

  /**
   * The whole door's state, read from wherever {@code pos} is in it. If there is no door at
   * {@code pos} -- the other half of one that has lost a half -- the default state: a shut door,
   * which nothing then finds to open.
   */
  protected IBlockState whole(IBlockAccess world, BlockPos pos) {
    IBlockState state = world.getBlockState(pos);
    return state.getBlock() == this ? getActualState(state, world, pos) : getDefaultState();
  }

  protected static BlockPos lower(IBlockState state, BlockPos pos) {
    return state.getValue(HALF) == Half.LOWER ? pos : pos.down();
  }

  // --- placing and breaking -------------------------------------------------------------------------

  @Override
  public boolean canPlaceBlockAt(World worldIn, @Nonnull BlockPos pos) {
    return pos.getY() < worldIn.getHeight() - 1 && super.canPlaceBlockAt(worldIn, pos)
        && worldIn.getBlockState(pos.up()).getBlock().isReplaceable(worldIn, pos.up());
  }

  /**
   * The lower half, facing the way the player looks -- a door is hung from outside, looking in.
   * The hinge and the swing are decided here and handed to {@link #onBlockPlacedBy}, which puts up
   * the upper half that stores them.
   *
   * <p>A door placed beside another facing the same way, not already one of a pair, makes a pair
   * with it: it hinges on its far side, so the two latches meet in the middle. A neighbour hinged
   * on the shared side is turned round to match, if it is shut -- otherwise the two would stand
   * hinge to hinge, opening apart, their handles on the outer edges. A neighbour already hinged on
   * its far side is preferred, since it needs no change. With no neighbour to pair with, the hinge
   * goes on the side of the opening the player clicked. The door swings its kind's way, or the
   * other way if the player is sneaking -- unless it makes a pair, when it swings the way its
   * partner does, since a pair opens together.</p>
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    EnumFacing f = placer.getHorizontalFacing();
    EnumFacing left = f.rotateYCCW();
    BlockPos onLeft = pos.offset(left);
    BlockPos onRight = pos.offset(left.getOpposite());
    Hinge hinge;
    boolean reversed = reversible() && placer.isSneaking();
    BlockPos flip = null;
    // A partner on the left leaves this door hinged right, and one on the right hinged left.
    BlockPos mate = pairable(worldIn, onLeft, f, Hinge.LEFT, false) ? onLeft
        : pairable(worldIn, onRight, f, Hinge.RIGHT, false) ? onRight
            : pairable(worldIn, onLeft, f, Hinge.LEFT, true) ? onLeft
                : pairable(worldIn, onRight, f, Hinge.RIGHT, true) ? onRight : null;
    if (mate != null) {
      hinge = mate == onLeft ? Hinge.RIGHT : Hinge.LEFT;
      IBlockState door = doorAt(worldIn, mate).whole(worldIn, mate);
      // A Dutch door's bit is its open top, not a swing: a new door never copies it.
      reversed = reversible() && door.getValue(REVERSED);
      if (door.getValue(HINGE) == hinge) {
        flip = mate;
      }
    } else {
      double along = (hitX - 0.5) * left.getXOffset() + (hitZ - 0.5) * left.getZOffset();
      hinge = along > 0 ? Hinge.LEFT : Hinge.RIGHT;
    }
    PENDING_HINGE.set(hinge);
    PENDING_REVERSED.set(reversed);
    PENDING_FLIP.set(flip);
    return getDefaultState().withProperty(FACING, f);
  }

  /**
   * Whether the door whose lower half is at {@code pos} could pair with one placed beside it.
   *
   * @param world     the world
   * @param pos       where a neighbour's lower half may be
   * @param f         the facing of the door being placed
   * @param farHinge  the neighbour's hinge that keeps it on the far side of the new door
   * @param allowFlip whether a neighbour hinged the other way counts, to be turned round
   *
   * @return whether it pairs
   */
  private boolean pairable(World world, BlockPos pos, EnumFacing f, Hinge farHinge,
      boolean allowFlip) {
    IBlockState state = world.getBlockState(pos);
    if (!pairsWith(state.getBlock()) || state.getValue(HALF) != Half.LOWER) {
      return false;
    }
    BlockBuildingDoor other = (BlockBuildingDoor) state.getBlock();
    IBlockState door = other.whole(world, pos);
    if (door.getValue(FACING) != f || other.partner(world, pos, door) != null) {
      return false;
    }
    return door.getValue(HINGE) == farHinge || allowFlip && !door.getValue(OPEN)
        && pairsWith(world.getBlockState(pos.up()).getBlock());
  }

  @Override
  public void onBlockPlacedBy(World worldIn, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    Hinge hinge = PENDING_HINGE.get();
    Boolean reversed = PENDING_REVERSED.get();
    BlockPos flip = PENDING_FLIP.get();
    PENDING_HINGE.remove();
    PENDING_REVERSED.remove();
    PENDING_FLIP.remove();
    worldIn.setBlockState(pos.up(), getDefaultState().withProperty(HALF, Half.UPPER)
        .withProperty(HINGE, hinge == null ? Hinge.LEFT : hinge)
        .withProperty(CLOSER, builtInCloser())
        .withProperty(REVERSED, reversed != null && reversed), 2);
    if (flip != null) {
      IBlockState upper = worldIn.getBlockState(flip.up());
      if (pairsWith(upper.getBlock()) && upper.getValue(HALF) == Half.UPPER) {
        // Flag 3: a client redraws round the change, so the lower half's model follows.
        worldIn.setBlockState(flip.up(), upper.withProperty(HINGE,
            upper.getValue(HINGE) == Hinge.LEFT ? Hinge.RIGHT : Hinge.LEFT), 3);
      }
    }
  }

  /**
   * Either half going takes the other with it; the item drops once, from the lower half.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (state.getValue(HALF) == Half.UPPER) {
      IBlockState down = worldIn.getBlockState(pos.down());
      if (down.getBlock() != this) {
        worldIn.setBlockToAir(pos);
      } else if (blockIn != this) {
        neighborChanged(down, worldIn, pos.down(), blockIn, fromPos);
      }
      return;
    }
    IBlockState up = worldIn.getBlockState(pos.up());
    if (up.getBlock() != this) {
      if (!worldIn.isRemote) {
        // While it still stands: a custom door's drop is read from its tile entity.
        dropBlockAsItem(worldIn, pos, state, 0);
      }
      worldIn.setBlockToAir(pos);
      return;
    }
    if (worldIn.isRemote) {
      return;
    }
    if (centrable() && fromPos.getY() - pos.getY() >= 0 && fromPos.getY() - pos.getY() <= 1
        && besideAlongWall(pos, fromPos, state.getValue(FACING))) {
      // Something beside the door changed: it may now be centred, or no longer, and so may the
      // other door of a pair and the panes joining them (#395).
      worldIn.addBlockEvent(pos.up(), this, EVENT_REDRAW, 0);
    }
    if (blockIn == this) {
      return;
    }
    boolean powered = powered(worldIn, pos);
    if (DoorPower.get(worldIn).set(pos, powered) && (powered || !redstoneHolds(worldIn, pos))) {
      onPower(worldIn, pos, powered);
    }
  }

  /** Whether either half of the leaf at {@code lowerPos} is powered; never loads a chunk to ask. */
  protected static boolean powered(World world, BlockPos lowerPos) {
    boolean last = DoorPower.get(world).wasPowered(lowerPos);
    return CsmChunks.isBlockPoweredIfLoaded(world, lowerPos, last)
        || CsmChunks.isBlockPoweredIfLoaded(world, lowerPos.up(), last);
  }

  /**
   * Whether redstone at this one leaf holds the door open.
   *
   * @param world    the server's world
   * @param lowerPos the leaf's lower half
   *
   * @return whether it does
   *
   * @since 2026.12
   */
  protected boolean leafHeldOpen(World world, BlockPos lowerPos) {
    return powered(world, lowerPos);
  }

  /** Whether redstone at any leaf of the door the one at {@code lowerPos} is in holds it open. */
  protected final boolean redstoneHolds(World world, BlockPos lowerPos) {
    for (BlockPos p : leaves(world, lowerPos)) {
      BlockBuildingDoor leaf = doorAt(world, p);
      if (leaf != null && leaf.leafHeldOpen(world, p)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The leaves that open and shut with the one at {@code lowerPos}, by their lower halves, itself
   * first.
   *
   * @param world    the server's world
   * @param lowerPos the leaf's lower half
   *
   * @return the leaves
   *
   * @since 2026.12
   */
  protected List<BlockPos> leaves(World world, BlockPos lowerPos) {
    List<BlockPos> out = new ArrayList<>(2);
    out.add(lowerPos);
    BlockPos p = partner(world, lowerPos, whole(world, lowerPos));
    if (p != null) {
      out.add(p);
    }
    return out;
  }

  /**
   * Whether a keypad's lock stops someone outside opening the leaf at {@code lowerPos}: its own
   * lock, or that of another leaf that would open with it. Clears a lock whose keypad has gone
   * ({@link DoorLocks#holds}).
   *
   * @param world    the server's world
   * @param lowerPos the leaf's lower half
   *
   * @return whether it is locked
   *
   * @since 2026.12
   */
  protected final boolean lockHolds(World world, BlockPos lowerPos) {
    for (BlockPos p : leaves(world, lowerPos)) {
      BlockBuildingDoor leaf = doorAt(world, p);
      if (leaf != null && leaf.narrow() && !narrow()) {
        continue; // a hand on the full leaf leaves the narrow one shut: see setOpen
      }
      if (DoorLocks.holds(world, p)) {
        return true;
      }
    }
    return false;
  }

  /** Whether {@code from} is the cell beside {@code pos}'s column along a wall facing {@code f}. */
  private static boolean besideAlongWall(BlockPos pos, BlockPos from, EnumFacing f) {
    EnumFacing side = f.rotateY();
    int dx = from.getX() - pos.getX();
    int dz = from.getZ() - pos.getZ();
    return dx == side.getXOffset() && dz == side.getZOffset()
        || dx == -side.getXOffset() && dz == -side.getZOffset();
  }

  /**
   * The redstone signal at a door changed: it opens while powered and shuts when the signal goes.
   * Not told of a signal that ends while another leaf of the door is still held open by its own.
   *
   * @param world    the world
   * @param lowerPos the door's lower half
   * @param powered  whether it is powered now
   *
   * @since 1.0
   */
  protected void onPower(World world, BlockPos lowerPos, boolean powered) {
    setOpen(world, lowerPos, powered, false);
  }

  /** Breaking the upper half in creative takes the lower away first, so nothing drops. */
  @Override
  public void onBlockHarvested(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer player) {
    if (state.getValue(HALF) == Half.UPPER && player.capabilities.isCreativeMode
        && worldIn.getBlockState(pos.down()).getBlock() == this) {
      worldIn.setBlockToAir(pos.down());
    }
  }

  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    if (state.getValue(HALF) == Half.LOWER && !worldIn.isRemote) {
      DoorLocks.get(worldIn).unlock(pos);
      DoorPower.forget(worldIn, pos);
    }
    if (state.getValue(HALF) == Half.UPPER && state.getValue(CLOSER) && !builtInCloser()
        && !worldIn.isRemote) {
      spawnAsEntity(worldIn, pos, new ItemStack(ItemDoorCloser.instance()));
    }
    super.breakBlock(worldIn, pos, state);
  }

  @Override
  @Nonnull
  public Item getItemDropped(IBlockState state, Random rand, int fortune) {
    return state.getValue(HALF) == Half.UPPER ? Items.AIR : super.getItemDropped(state, rand,
        fortune);
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public EnumPushReaction getPushReaction(IBlockState state) {
    return EnumPushReaction.DESTROY;
  }

  // --- opening and closing --------------------------------------------------------------------------

  protected SoundEvent sound(boolean open) {
    if (metal(getBlockRegistryName())) {
      return open ? SoundEvents.BLOCK_IRON_DOOR_OPEN : SoundEvents.BLOCK_IRON_DOOR_CLOSE;
    }
    return open ? SoundEvents.BLOCK_WOODEN_DOOR_OPEN : SoundEvents.BLOCK_WOODEN_DOOR_CLOSE;
  }

  /** The other door of a pair: beside this one on its latch side, hinged the other way. */
  @Nullable
  protected BlockPos partner(World world, BlockPos lowerPos, IBlockState door) {
    EnumFacing f = door.getValue(FACING);
    EnumFacing latch = door.getValue(HINGE) == Hinge.LEFT ? f.rotateY() : f.rotateYCCW();
    BlockPos p = lowerPos.offset(latch);
    IBlockState other = world.getBlockState(p);
    if (!pairsWith(other.getBlock()) || other.getValue(HALF) != Half.LOWER) {
      return null;
    }
    IBlockState whole = ((BlockBuildingDoor) other.getBlock()).whole(world, p);
    return whole.getValue(FACING) == f && whole.getValue(HINGE) != door.getValue(HINGE) ? p
        : null;
  }

  /**
   * Opens or shuts the door at {@code lowerPos}, and its pair.
   *
   * @param world    the world
   * @param lowerPos its lower half
   * @param open     whether to open it
   * @param byHand   whether a player or a keypad did it, which starts a fitted closer
   *
   * @since 1.0
   */
  void setOpen(World world, BlockPos lowerPos, boolean open, boolean byHand) {
    swing(world, lowerPos, open, byHand);
    BlockPos p = partner(world, lowerPos, whole(world, lowerPos));
    BlockBuildingDoor other = p == null ? null : doorAt(world, p);
    if (other != null) {
      // A 1.5 pair's narrow leaf is held shut by its bolts: a hand opening the full leaf leaves
      // it where it is. Redstone, and a click on the narrow leaf itself, open both.
      if (open && byHand && !narrow() && other.narrow()) {
        return;
      }
      other.swing(world, p, open, byHand);
    }
  }

  protected void swing(World world, BlockPos lowerPos, boolean open, boolean byHand) {
    IBlockState lower = world.getBlockState(lowerPos);
    IBlockState upper = world.getBlockState(lowerPos.up());
    if (lower.getBlock() != this || upper.getBlock() != this) {
      return;
    }
    if (lower.getValue(OPEN) != open) {
      world.setBlockState(lowerPos, lower.withProperty(OPEN, open), 10);
      startMove(world, lowerPos, open, MOVE_BOTH);
    }
    armOrDisarm(world, lowerPos, open, byHand, upper);
  }

  /**
   * A door opened by hand with a closer fitted, or one that shuts itself, is set to shut; a door
   * shut is forgotten.
   */
  protected void armOrDisarm(World world, BlockPos lowerPos, boolean open, boolean byHand,
      IBlockState upper) {
    if (open && byHand && (upper.getValue(CLOSER) || shutsItself())) {
      armClose(world, lowerPos, closerTicks());
    } else if (!open) {
      disarmClose(world, lowerPos);
    }
  }

  /**
   * Starts a move whose state has just been set: every client near enough to see it makes the
   * swing's tile entity itself ({@link #eventReceived}); the server keeps only a pending tick on
   * the upper half, so it knows the door is moving.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   * @param open     whether it is opening
   * @param parts    which halves move: {@link #MOVE_BOTH}, {@link #MOVE_LOWER} or
   *                 {@link #MOVE_UPPER}
   *
   * @since 1.4
   */
  protected void startMove(World world, BlockPos lowerPos, boolean open, int parts) {
    world.addBlockEvent(lowerPos.up(), this, EVENT_SWING, (open ? 1 : 0) | parts << 1);
    scheduleSettle(world, lowerPos.up(), this, motionTicks());
    world.playSound(null, lowerPos, sound(open), SoundCategory.BLOCKS, 1.0F,
        world.rand.nextFloat() * 0.1F + 0.9F);
  }

  /**
   * Sets a door to shut itself {@code ticks} from now, pushing back any earlier time: every
   * opening by hand restarts the count. The pending tick, if there is one, waits on for it.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   * @param ticks    how long it stays open
   *
   * @since 1.1
   */
  protected void armClose(World world, BlockPos lowerPos, int ticks) {
    CLOSE_AT.computeIfAbsent(world, w -> new HashMap<>())
        .put(lowerPos.toImmutable(), world.getTotalWorldTime() + ticks);
    world.scheduleUpdate(lowerPos, this, ticks);
  }

  /**
   * Forgets when a door was due to shut itself: it has been shut some other way.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   *
   * @since 1.1
   */
  protected void disarmClose(World world, BlockPos lowerPos) {
    Map<BlockPos, Long> due = CLOSE_AT.get(world);
    if (due != null) {
      due.remove(lowerPos);
    }
  }

  /**
   * Whether a door's time to shut itself has come, asked by its scheduled tick. If it was opened
   * again since the tick was scheduled, it is not, and the tick is scheduled again for the rest of
   * the latest opening's time -- this tick is off the pending list by now, so the new one is not
   * dropped. A door with no time recorded (the server restarted) is due.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   *
   * @return whether to shut it now
   *
   * @since 1.1
   */
  protected boolean closeDue(World world, BlockPos lowerPos) {
    Map<BlockPos, Long> due = CLOSE_AT.get(world);
    Long at = due == null ? null : due.get(lowerPos);
    long now = world.getTotalWorldTime();
    if (at != null && now < at) {
      world.scheduleUpdate(lowerPos, this, (int) (at - now));
      return false;
    }
    disarmClose(world, lowerPos);
    return true;
  }

  /**
   * A door has started to swing. On a client, the upper half gets a {@link TileEntityDoorSwing}
   * for the length of the swing, which draws it and then takes itself away; the server makes none.
   *
   * @since 1.1
   */
  @Override
  @SuppressWarnings("deprecation")
  public boolean eventReceived(IBlockState state, World worldIn, BlockPos pos, int id,
      int param) {
    if (id == EVENT_REDRAW) {
      if (worldIn.isRemote) {
        // Two cells either way along the wall: the pair's other door and the panes beyond.
        BlockPos lowerPos = pos.down();
        worldIn.markBlockRangeForRenderUpdate(lowerPos.add(-2, 0, -2), pos.add(2, 0, 2));
      }
      return true;
    }
    if (id == EVENT_SETTLE) {
      if (worldIn.isRemote) {
        TileEntity te = BlockUtils.getTileEntitySafe(worldIn, pos);
        if (te instanceof TileEntityDoorSwing && ((TileEntityDoorSwing) te).progress(0F) < 1.0) {
          return true; // a newer swing is still running, and redraws the door when it ends
        }
        if (te instanceof TileEntityDoorSwing) {
          worldIn.removeTileEntity(pos);
        }
        TileEntityDoorSwing.redraw(worldIn, pos);
      }
      return true;
    }
    if (id != EVENT_SWING) {
      return false;
    }
    if (worldIn.isRemote && state.getBlock() == this && state.getValue(HALF) == Half.UPPER) {
      TileEntityDoorSwing te = new TileEntityDoorSwing();
      te.begin((param & 1) == 1, worldIn.getTotalWorldTime(), motionTicks(), param >> 1);
      worldIn.setTileEntity(pos, te);
      TileEntityDoorSwing.redraw(worldIn, pos);
    }
    return true;
  }

  /**
   * A door's move is over, server side (#352): both halves are sent again to every player watching
   * the chunk, and the clients are told to redraw the door from its state now. A client whose
   * update was lost or overtaken, or whose redraw at the end of the swing was, put the door where
   * it was not -- shut on the screen and open on the server, so a click "shut" a shut door. Each
   * move now ends with the two in step. Costs two queued block changes and one block event a move.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   * @param eventPos the cell whose block takes the settle event: the upper half here
   *
   * @since 1.2
   */
  protected void settle(World world, BlockPos lowerPos, BlockPos eventPos) {
    resend(world, lowerPos);
    resend(world, lowerPos.up());
    world.addBlockEvent(eventPos, this, EVENT_SETTLE, 0);
  }

  /**
   * Schedules the tick that ends a move at {@code tickPos}, {@code ticks} from now, and records
   * that time as the latest move's end there.
   *
   * @since 1.2
   */
  static void scheduleSettle(World world, BlockPos tickPos, Block block, int ticks) {
    SETTLE_AT.computeIfAbsent(world, w -> new HashMap<>())
        .put(tickPos.toImmutable(), world.getTotalWorldTime() + ticks);
    world.scheduleUpdate(tickPos, block, ticks);
  }

  /**
   * Whether the latest move ended by the tick at {@code tickPos} is over. If it is still going (the
   * door was clicked again while it moved), the tick is scheduled again for the rest of it, so the
   * last move settles too. With no time recorded (the server restarted) it is over.
   *
   * @since 1.2
   */
  static boolean settleDue(World world, BlockPos tickPos, Block block) {
    Map<BlockPos, Long> due = SETTLE_AT.get(world);
    Long at = due == null ? null : due.get(tickPos);
    long now = world.getTotalWorldTime();
    if (at != null && now < at) {
      world.scheduleUpdate(tickPos, block, (int) (at - now));
      return false;
    }
    if (due != null) {
      due.remove(tickPos);
    }
    return true;
  }

  /**
   * Queues a block to be sent again, as it is now, to the players watching its chunk. The state is
   * unchanged on the server, so nothing else in the world hears of it.
   */
  static void resend(World world, BlockPos pos) {
    if (world instanceof WorldServer) {
      ((WorldServer) world).getPlayerChunkMap().markBlockForUpdate(pos);
    }
  }

  /**
   * Whether the door at {@code lowerPos} is still swinging, as the server sees it: its upper half's
   * end-of-swing tick has not come yet.
   */
  protected boolean swinging(World world, BlockPos lowerPos) {
    BlockBuildingDoor door = doorAt(world, lowerPos.up());
    return world.isUpdateScheduled(lowerPos.up(), door != null ? door : this);
  }

  /**
   * The upper half: the swing is over. The lower half: a fitted closer shuts the door, unless
   * something is holding it open with redstone.
   *
   * @since 1.0
   */
  @Override
  public void updateTick(World worldIn, BlockPos pos, IBlockState state, Random rand) {
    if (state.getValue(HALF) == Half.UPPER) {
      // Nothing to do: the pending tick was only there to say the door is moving. A world saved
      // mid-swing by a version where this tick ended the swing brings the tick back with it.
      TileEntityDoorSwing.putRightLegacySwing(worldIn, pos);
      if (settleDue(worldIn, pos, this)) {
        settle(worldIn, pos.down(), pos);
      }
      return;
    }
    if (!closeDue(worldIn, pos)) {
      return;
    }
    IBlockState door = whole(worldIn, pos);
    if (door.getValue(OPEN) && (door.getValue(CLOSER) || shutsItself())
        && !redstoneHolds(worldIn, pos)) {
      setOpen(worldIn, pos, false, false);
    }
  }

  /**
   * Whether a player is on the inside -- the side the door faces, where an inswing door swings to
   * and an outswing door swings from.
   */
  protected static boolean inside(EntityPlayer player, BlockPos pos, EnumFacing f) {
    return (player.posX - (pos.getX() + 0.5)) * f.getXOffset()
        + (player.posZ - (pos.getZ() + 0.5)) * f.getZOffset() > 0;
  }

  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    if (hand != EnumHand.MAIN_HAND) {
      return false;
    }
    ItemStack held = playerIn.getHeldItem(hand);
    if (takesCard() && held.getItem() instanceof ItemBlock
        && ((ItemBlock) held.getItem()).getBlock() instanceof ICsmDoorCard) {
      // A card (a flip OPEN/CLOSED sign) is being hung on the glass: the item places it.
      return false;
    }
    BlockPos lowerPos = lower(state, pos);
    IBlockState door = whole(worldIn, lowerPos);
    if (playerIn.isSneaking()) {
      // Linking a keypad or control to this door, or else taking off its closer.
      if (GarageDoorLinks.finish(playerIn, worldIn, lowerPos)) {
        return true;
      }
      if (door.getValue(CLOSER) && !builtInCloser()) {
        if (!worldIn.isRemote) {
          IBlockState upper = worldIn.getBlockState(lowerPos.up());
          worldIn.setBlockState(lowerPos.up(), upper.withProperty(CLOSER, false), 3);
          if (!playerIn.capabilities.isCreativeMode) {
            ItemStack item = new ItemStack(ItemDoorCloser.instance());
            if (!playerIn.inventory.addItemStackToInventory(item)) {
              spawnAsEntity(worldIn, pos, item);
            }
          }
        }
        return true;
      }
      return false;
    }
    if (!worldIn.isRemote) {
      // The lock is looked at last, and only here, since it may find its keypad gone and clear.
      if (!door.getValue(OPEN) && !inside(playerIn, lowerPos, door.getValue(FACING))
          && lockHolds(worldIn, lowerPos)) {
        playerIn.sendStatusMessage(new TextComponentTranslation("gui.csm.door.locked"), true);
        worldIn.playSound(null, lowerPos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,
            SoundCategory.BLOCKS, 0.4F, 1.6F);
        return true;
      }
      if (door.getValue(OPEN) && clickOnlyOpens(worldIn, lowerPos)) {
        // An automatic door its sensor has opened: a click does not shut it in your face.
        playerIn.sendStatusMessage(new TextComponentTranslation("gui.csm.door.automatic"), true);
        return true;
      }
      toggle(worldIn, lowerPos, door, pos, playerIn);
    }
    return true;
  }

  /**
   * A hand click that got past the lock: opens a shut door, shuts an open one, and its pair with
   * it. A Dutch door's top and a saloon door's way of swinging are decided here.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   * @param door     the whole door's state
   * @param clicked  the half that was clicked
   * @param player   who clicked
   *
   * @since 1.4
   */
  protected void toggle(World world, BlockPos lowerPos, IBlockState door, BlockPos clicked,
      EntityPlayer player) {
    setOpen(world, lowerPos, !door.getValue(OPEN), true);
  }

  /**
   * Whether a hand click on this door, when open, does nothing (#352). An automatic door is
   * opened by its sensor as someone walks up; a player who clicks it as well, thinking it a
   * manual door, used to shut it again in their own face -- which read as a door out of step with
   * the server. Its sensor alone shuts it; a click still opens one that is shut.
   *
   * @param world    the server's world
   * @param lowerPos the door's lower half
   *
   * @return whether a click only ever opens it
   *
   * @since 1.2
   */
  protected boolean clickOnlyOpens(World world, BlockPos lowerPos) {
    return false;
  }

  /**
   * Fits a door closer.
   *
   * @return whether one was fitted (there was none)
   *
   * @since 1.0
   */
  boolean fitCloser(World world, BlockPos pos) {
    IBlockState state = world.getBlockState(pos);
    BlockPos upperPos = lower(state, pos).up();
    IBlockState upper = world.getBlockState(upperPos);
    if (upper.getBlock() != this || upper.getValue(CLOSER) || !takesCloser()) {
      return false;
    }
    world.setBlockState(upperPos, upper.withProperty(CLOSER, true), 3);
    return true;
  }

  /** The outcome of {@link #flipSwing}. */
  enum FlipResult {
    /** Flipped; the door (and its pair) now swings out. */
    OUT,
    /** Flipped; the door (and its pair) now swings in. */
    IN,
    /** Not flipped: the door or its pair is open or still swinging. */
    BUSY,
    /** Not flipped: this door's movement is not a swing that can be reversed. */
    FIXED,
    /** Not flipped: a sliding door, which has no swing at all. */
    SLIDING,
    /** Not flipped: a Dutch door always swings in; its bit is its open top. */
    DUTCH,
    /** Not flipped: a saloon door swings away from whoever pushes it. */
    SALOON
  }

  /**
   * Makes a door swing the other way, and its pair with it, so a pair always swings the same way.
   * Only a shut door that is not moving: flipping one mid-swing or open would jump its leaf across
   * the cell.
   *
   * @param world the world
   * @param pos   either half of the door
   *
   * @return what happened
   *
   * @since 1.1
   */
  FlipResult flipSwing(World world, BlockPos pos) {
    if (!reversible()) {
      return this instanceof BlockAutoSlidingDoor ? FlipResult.SLIDING
          : this instanceof BlockDutchDoor ? FlipResult.DUTCH
              : this instanceof BlockSaloonDoor ? FlipResult.SALOON : FlipResult.FIXED;
    }
    BlockPos lowerPos = lower(world.getBlockState(pos), pos);
    IBlockState door = whole(world, lowerPos);
    BlockPos p = partner(world, lowerPos, door);
    if (door.getValue(OPEN) || swinging(world, lowerPos)
        || p != null && (doorAt(world, p).whole(world, p).getValue(OPEN)
        || swinging(world, p))) {
      return FlipResult.BUSY;
    }
    boolean reversed = !door.getValue(REVERSED);
    setReversed(world, lowerPos, reversed);
    if (p != null) {
      setReversed(world, p, reversed);
    }
    return DoorSwingDirection.outward(outswing(), reversed) ? FlipResult.OUT : FlipResult.IN;
  }

  void setReversed(World world, BlockPos lowerPos, boolean reversed) {
    IBlockState upper = world.getBlockState(lowerPos.up());
    if (pairsWith(upper.getBlock()) && upper.getValue(HALF) == Half.UPPER) {
      // A client redraws the blocks round a change, so the lower half's models follow.
      world.setBlockState(lowerPos.up(), upper.withProperty(REVERSED, reversed), 3);
    }
  }

  /**
   * A command from a linked control: a keypad's right code opens the door (lock or no lock), a
   * button toggles it, a station opens or closes it.
   *
   * @since 1.0
   */
  void command(World world, BlockPos pos, BlockGarageDoor.Command command) {
    BlockPos lowerPos = lower(world.getBlockState(pos), pos);
    boolean open = whole(world, lowerPos).getValue(OPEN);
    switch (command) {
      case OPEN:
        setOpen(world, lowerPos, true, true);
        break;
      case CLOSE:
        setOpen(world, lowerPos, false, false);
        break;
      case TOGGLE:
        setOpen(world, lowerPos, !open, true);
        break;
      default:
        break;
    }
  }

  // --- a card hung on the glass (#423) ---------------------------------------------------------

  /** SHARED with gen_doors.LEAF and PIVOT: the leaf's thickness and where it turns, in pixels. */
  private static final double LEAF_PX = 1.75;
  private static final double PIVOT_Z_PX = 15.125;

  /**
   * Whether a card can be hung on this door's glass: a glazed swinging door. A sliding door's
   * panel and a custom door's leaf move their own ways.
   *
   * @return whether it takes a card
   *
   * @since 2026.12
   */
  public boolean takesCard() {
    return centrable() && glazed();
  }

  /**
   * Where the leaf is: shut, open, or part way, from the swing's tile entity on a client. The
   * same pivot, turn and centring the swing renderer draws the leaf with.
   *
   * @since 2026.12
   */
  @Nullable
  @Override
  public DoorLeafPose leafPose(IBlockAccess world, BlockPos pos, float partialTicks) {
    IBlockState here = world.getBlockState(pos);
    if (!takesCard() || here.getBlock() != this) {
      return null;
    }
    BlockPos lowerPos = lower(here, pos);
    IBlockState door = whole(world, lowerPos);
    if (door.getBlock() != this) {
      return null;
    }
    EnumFacing facing = door.getValue(FACING);
    boolean left = door.getValue(HINGE) == Hinge.LEFT;
    boolean out = outward(door);
    double openness = door.getValue(OPEN) ? 1 : 0;
    TileEntity te = world.getTileEntity(lowerPos.up());
    if (te instanceof TileEntityDoorSwing) {
      TileEntityDoorSwing swing = (TileEntityDoorSwing) te;
      double p = CsmPerformance.doorAnimation() ? swing.progress(partialTicks) : 1.0;
      double eased = 1 - (1 - p) * (1 - p);
      openness = swing.isOpening() ? eased : 1 - eased;
    }
    float angle = (float) (90.0 * openness) * (left ? 1 : -1) * (out ? -1 : 1);
    double hinge = pivotX();
    double px = left ? hinge : 1 - hinge;
    double pz = (out ? 16 - PIVOT_Z_PX : PIVOT_Z_PX) / 16;
    double centreZ = pz * 16;
    double shift = centred(world, lowerPos, facing) ? DoorCentring.shiftZ(out) / 16 : 0;
    // A full leaf spans the cell; a narrow one runs from its hinge edge to the far side.
    double hingeEdge = pivotX() * 16 - 0.875;
    double centreX = (hingeEdge + 16) / 2 / 16;
    if (!left) {
      centreX = 1 - centreX;
    }
    return new DoorLeafPose(facing, -(facing.getHorizontalAngle() + 180F), shift, px, pz, angle,
        (centreZ - LEAF_PX / 2) / 16, (centreZ + LEAF_PX / 2) / 16, centreX);
  }

  // --- the swing's tile entity ----------------------------------------------------------------------

  /**
   * The upper half may hold a {@link TileEntityDoorSwing}, and must say so for every state: a chunk
   * refuses a tile entity whose block says it has none, and nothing in the stored state says the
   * door is swinging. But it never makes one itself ({@link #createNewTileEntity} makes none), so
   * a door at rest has none: only {@link #eventReceived} puts one there, on a client, for a swing.
   *
   * @since 1.0
   */
  @Override
  public boolean hasTileEntity(IBlockState state) {
    return state.getValue(HALF) == Half.UPPER;
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World worldIn, int meta) {
    return null;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityDoorSwing.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitydoorswing";
  }

  // --- shape ------------------------------------------------------------------------------------

  /** The leaf's box for a door that swings in (a custom door always does). */
  static AxisAlignedBB leafBox(IBlockState door) {
    return leafBox(door, false);
  }

  /**
   * The leaf's box: shut, along the outside face of the cell, or the inside face for a door that
   * swings out; open, along the hinge jamb either way.
   */
  static AxisAlignedBB leafBox(IBlockState door, boolean outswing) {
    return leafBox(door, outswing, 0);
  }

  /**
   * The leaf's box, moved {@code shiftZ} blocks along its depth in model space (a door centred
   * between panes, {@link DoorCentring#shiftZ}). An open centred leaf reaches past its cell into
   * the room, as the open model draws it.
   */
  static AxisAlignedBB leafBox(IBlockState door, boolean outswing, double shiftZ) {
    AxisAlignedBB north = !door.getValue(OPEN) ? (outswing ? CLOSED_OUT_NORTH : CLOSED_NORTH)
        : door.getValue(HINGE) == Hinge.LEFT ? OPEN_LEFT_NORTH : OPEN_RIGHT_NORTH;
    return BlockGarageDoor.turn(north.offset(0, 0, shiftZ), door.getValue(FACING));
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState door = getActualState(state, source, pos);
    boolean out = outward(door);
    double shift = centredAt(source, pos) ? DoorCentring.shiftZ(out) / 16 : 0;
    if (narrow() && door.getValue(OPEN)) {
      // The fixed sidelite on the leaf's plane and the narrow leaf standing open beside it.
      boolean left = door.getValue(HINGE) == Hinge.LEFT;
      AxisAlignedBB north = new AxisAlignedBB(left ? 0 : 6.25 / 16, 0, out ? 0 : 0.5,
          left ? 9.75 / 16 : 1, 1, out ? 0.5 : 1);
      return BlockGarageDoor.turn(north.offset(0, 0, shift), door.getValue(FACING));
    }
    return leafBox(door, out, shift);
  }

  @Override
  @Nonnull
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return glazed() ? BlockRenderLayer.TRANSLUCENT : BlockRenderLayer.CUTOUT;
  }

  /**
   * A glazed door draws in two passes: its glass in the translucent pass and everything solid --
   * edges, handles, push bar, a fitted closer -- in the cutout pass, where it writes depth
   * ({@link DoorLayerModel}). Drawn whole in the translucent pass, which writes none, the hardware
   * came out in whatever order that pass's sort left it: a closer's body painted over by the frame
   * behind it from some angles.
   *
   * @since 1.1
   */
  @Override
  public boolean canRenderInLayer(@Nonnull IBlockState state, @Nonnull BlockRenderLayer layer) {
    return layer == BlockRenderLayer.CUTOUT
        || glazed() && layer == BlockRenderLayer.TRANSLUCENT;
  }
}

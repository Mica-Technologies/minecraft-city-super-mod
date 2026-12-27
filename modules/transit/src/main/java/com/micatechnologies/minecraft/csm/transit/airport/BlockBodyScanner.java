package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.transit.PlacementRefunds;
import com.micatechnologies.minecraft.csm.transit.TransitSounds;
import com.micatechnologies.minecraft.csm.transit.platform.BlockPlatformFixture;
import java.util.List;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFlintAndSteel;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The airport's security body scanner (a millimetre-wave portal, issue #434): a glass-walled
 * booth two blocks wide and two deep that a passenger walks through, beside the walk-through
 * metal detector in a checkpoint lane.
 *
 * <p>It is four real blocks, one for each cell of its footprint, placed and broken as one: every
 * cell is this block, and which cell it is ({@link #CELL}) is stored in metadata beside the
 * facing, so the scanner needs no tile entity and four {@code /setblock}s build one. Each cell
 * draws and collides its own quarter, and stands up into the block above it, which must be left
 * empty.</p>
 *
 * <p>The facing is the way a passenger walks through. Looking that way, cell 0 is the near left
 * one (the block placed), 1 the near right, 2 the far left and 3 the far right:</p>
 *
 * <pre>
 *        walk
 *         ^
 *     [2] [3]
 *     [0] [1]
 * </pre>
 *
 * <p>Only the two side walls collide; the way through is open. A player who steps in is
 * scanned, once every two seconds at most: the lamp over the entry and any
 * {@link BlockBodyScannerMonitor} within {@link #MONITOR_REACH} blocks go green, or red when
 * the player carries a weapon, a tool or armour other than leather, in which case every cell
 * also gives a redstone pulse. A lit scanner is another block ({@link #scan} 1 clear, 2 alarm)
 * swapped in for {@link #HOLD_TICKS} ticks, as a lit redstone lamp is; only the idle one is in
 * the creative tab.</p>
 *
 * @since 2026.12
 */
public class BlockBodyScanner extends BlockPlatformFixture {

  /** Which cell of the footprint this block is. In metadata. */
  public static final PropertyInteger CELL = PropertyInteger.create("cell", 0, 3);

  /** The registry names of the three scanners, by {@link #scan}. */
  public static final String[] NAMES = {"airport_body_scanner", "airport_body_scanner_clear",
      "airport_body_scanner_alarm"};

  /** How long a scan's result shows, in ticks. */
  public static final int HOLD_TICKS = 40;
  /** How far from a scanner's cell 0 its operator monitors may stand, in blocks. */
  public static final int MONITOR_REACH = 5;

  private static final String LAST_SCAN_KEY = "csmBodyScannerScan";

  /** A left-hand cell's wall, facing north: its inner face 3/16 in from the footprint's edge. */
  private static final AxisAlignedBB WALL_LEFT = new AxisAlignedBB(0, 0, 0, 3 / 16.0, 2, 1);
  private static final AxisAlignedBB WALL_RIGHT = new AxisAlignedBB(13 / 16.0, 0, 0, 1, 2, 1);

  /** Set while a scanner takes itself down or changes its lamp, so no cell starts another. */
  private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

  /** The three scanners, by {@link #scan}; each puts itself here when it is built. */
  private static final BlockBodyScanner[] BY_SCAN = new BlockBodyScanner[3];

  /** 0 idle, 1 clear, 2 alarm. */
  private final int scan;

  /**
   * Constructs a body scanner.
   *
   * @param scan what its lamp shows: 0 idle, 1 clear, 2 alarm
   */
  public BlockBodyScanner(int scan) {
    super(NAMES[scan], new double[]{0, 0, 0, 16, 16, 16}, true, scan == 0 ? 0 : 5);
    this.scan = scan;
    BY_SCAN[scan] = this;
    setDefaultState(getDefaultState().withProperty(CELL, 0));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, CELL);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(CELL, (meta >> 2) & 3);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(CELL) << 2);
  }

  // --- the footprint ------------------------------------------------------------------------

  /** Where a cell is, from cell 0's place. */
  private static BlockPos cellPos(BlockPos origin, EnumFacing facing, int cell) {
    return origin.offset(facing.rotateY(), cell & 1).offset(facing, cell >> 1);
  }

  /** Cell 0's place, from any cell's. */
  private static BlockPos originOf(BlockPos pos, IBlockState state) {
    return pos.subtract(cellPos(BlockPos.ORIGIN, state.getValue(FACING), state.getValue(CELL)));
  }

  private static boolean isScanner(Block block) {
    return block instanceof BlockBodyScanner;
  }

  /** The scanner whose lamp shows {@code scan}, or null before the tab has built it. */
  @Nullable
  private static BlockBodyScanner scanner(int scan) {
    return BY_SCAN[scan];
  }

  // --- placing and breaking -----------------------------------------------------------------

  /** Faces the way the player looks: the way through. */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
  }

  /** Lays the other three cells out from the one placed, all of them or none. */
  @Override
  public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    if (world.isRemote) {
      return;
    }
    EnumFacing facing = state.getValue(FACING);
    EntityPlayer builder = placer instanceof EntityPlayer ? (EntityPlayer) placer : null;
    BlockPos blocked = null;
    for (int cell = 0; cell < 4 && blocked == null; cell++) {
      // each cell stands up into the block above it
      for (BlockPos p : new BlockPos[]{cellPos(pos, facing, cell),
          cellPos(pos, facing, cell).up()}) {
        if (!p.equals(pos) && (!world.getBlockState(p).getBlock().isReplaceable(world, p)
            || builder != null && !world.isBlockModifiable(builder, p))) {
          blocked = p;
          break;
        }
      }
    }
    if (blocked != null) {
      BUSY.set(true);
      try {
        world.setBlockToAir(pos);
      } finally {
        BUSY.set(false);
      }
      if (builder != null) {
        if (!builder.capabilities.isCreativeMode) {
          PlacementRefunds.giveOrDrop(builder, new ItemStack(this));
        }
        builder.sendStatusMessage(new TextComponentTranslation(
            "csm.transit.body_scanner.blocked", blocked.getX(), blocked.getY(),
            blocked.getZ()), true);
      }
      return;
    }
    for (int cell = 1; cell < 4; cell++) {
      world.setBlockState(cellPos(pos, facing, cell), state.withProperty(CELL, cell), 3);
    }
  }

  /** Breaking any cell takes the whole scanner; only the cell broken drops the item. */
  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
    if (!BUSY.get()) {
      BUSY.set(true);
      try {
        EnumFacing facing = state.getValue(FACING);
        BlockPos origin = originOf(pos, state);
        for (int cell = 0; cell < 4; cell++) {
          BlockPos p = cellPos(origin, facing, cell);
          IBlockState there = world.getBlockState(p);
          if (!p.equals(pos) && isScanner(there.getBlock())
              && there.getValue(CELL) == cell && there.getValue(FACING) == facing) {
            world.setBlockToAir(p);
          }
        }
      } finally {
        BUSY.set(false);
      }
    }
    super.breakBlock(world, pos, state);
  }

  /** A lit scanner is still the scanner: it drops and picks as the idle one. */
  @Override
  public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos, @Nonnull IBlockState state, int fortune) {
    Block idle = scanner(0);
    drops.add(new ItemStack(idle != null ? idle : this));
  }

  @Override
  @Nonnull
  public ItemStack getPickBlock(@Nonnull IBlockState state, RayTraceResult target,
      @Nonnull World world, @Nonnull BlockPos pos, EntityPlayer player) {
    Block idle = scanner(0);
    return new ItemStack(idle != null ? idle : this);
  }

  // --- the walls ----------------------------------------------------------------------------

  /** A box given facing north, turned to a facing about the block's middle. */
  private static AxisAlignedBB turn(AxisAlignedBB b, EnumFacing facing) {
    switch (facing) {
      case EAST:
        return new AxisAlignedBB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
      case SOUTH:
        return new AxisAlignedBB(1 - b.maxX, b.minY, 1 - b.maxZ, 1 - b.minX, b.maxY,
            1 - b.minZ);
      case WEST:
        return new AxisAlignedBB(b.minZ, b.minY, 1 - b.maxX, b.maxZ, b.maxY, 1 - b.minX);
      default:
        return b;
    }
  }

  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(@Nonnull IBlockState state, @Nonnull World world,
      @Nonnull BlockPos pos, @Nonnull AxisAlignedBB entityBox,
      @Nonnull List<AxisAlignedBB> collidingBoxes, @Nullable Entity entity, boolean actual) {
    AxisAlignedBB wall = (state.getValue(CELL) & 1) == 0 ? WALL_LEFT : WALL_RIGHT;
    addCollisionBoxToList(pos, entityBox, collidingBoxes, turn(wall, state.getValue(FACING)));
  }

  @Override
  public boolean isPassable(IBlockAccess world, BlockPos pos) {
    return true;
  }

  // --- the scan -----------------------------------------------------------------------------

  @Override
  public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
    if (world.isRemote || scan != 0 || !(entity instanceof EntityPlayer)) {
      return;
    }
    long now = world.getTotalWorldTime();
    long last = entity.getEntityData().getLong(LAST_SCAN_KEY);
    if (now >= last && now - last < HOLD_TICKS) {
      return;
    }
    entity.getEntityData().setLong(LAST_SCAN_KEY, now);
    boolean alarm = carriesThreat((EntityPlayer) entity);
    BlockPos origin = originOf(pos, state);
    show(world, origin, state.getValue(FACING), alarm ? 2 : 1);
    SoundEvent sound = (alarm ? TransitSounds.VALIDATOR_DENY : TransitSounds.VALIDATOR_ACCEPT)
        .getSoundEvent();
    if (sound != null) {
      world.playSound(null, pos, sound, SoundCategory.BLOCKS, 0.8F, 1.0F);
    }
  }

  /** Swaps every cell of the scanner at {@code origin} for the one whose lamp shows {@code to}. */
  private static void show(World world, BlockPos origin, EnumFacing facing, int to) {
    BlockBodyScanner target = scanner(to);
    if (target == null) {
      return;
    }
    BUSY.set(true);
    try {
      for (int cell = 0; cell < 4; cell++) {
        BlockPos p = cellPos(origin, facing, cell);
        IBlockState there = world.getBlockState(p);
        if (isScanner(there.getBlock()) && there.getBlock() != target
            && there.getValue(CELL) == cell && there.getValue(FACING) == facing) {
          world.setBlockState(p, target.getDefaultState().withProperty(FACING, facing)
              .withProperty(CELL, cell), 3);
        }
      }
    } finally {
      BUSY.set(false);
    }
    if (to != 0) {
      world.scheduleUpdate(origin, target, HOLD_TICKS);
    }
    BlockBodyScannerMonitor.showNear(world, origin, MONITOR_REACH, to);
  }

  /** A lit scanner goes back to idle; the tick is scheduled on its cell 0. */
  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    if (scan != 0) {
      show(world, originOf(pos, state), state.getValue(FACING), 0);
    }
  }

  /** Whether a player carries what a checkpoint stops: a weapon, a tool, or metal armour. */
  public static boolean carriesThreat(EntityPlayer player) {
    for (ItemStack stack : player.inventory.mainInventory) {
      if (isThreat(stack)) {
        return true;
      }
    }
    for (ItemStack stack : player.inventory.armorInventory) {
      if (isThreat(stack)) {
        return true;
      }
    }
    for (ItemStack stack : player.inventory.offHandInventory) {
      if (isThreat(stack)) {
        return true;
      }
    }
    return false;
  }

  private static boolean isThreat(ItemStack stack) {
    if (stack.isEmpty()) {
      return false;
    }
    Item item = stack.getItem();
    if (item instanceof ItemArmor) {
      return ((ItemArmor) item).getArmorMaterial() != ItemArmor.ArmorMaterial.LEATHER;
    }
    return item instanceof ItemSword || item instanceof ItemTool || item instanceof ItemHoe
        || item instanceof ItemShears || item instanceof ItemFlintAndSteel
        || item instanceof ItemBow;
  }

  // --- redstone -----------------------------------------------------------------------------

  @Override
  @SuppressWarnings("deprecation")
  public boolean canProvidePower(@Nonnull IBlockState state) {
    return scan == 2;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getWeakPower(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos, @Nonnull EnumFacing side) {
    return scan == 2 ? 15 : 0;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return true;
  }
}

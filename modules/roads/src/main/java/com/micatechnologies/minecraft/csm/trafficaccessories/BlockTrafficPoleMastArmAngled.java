package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmPoleFit;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.NotNull;

/**
 * A straight signal mast arm at one of the road paint's slants -- 1:2, 1:3, 1:4 or 1:8 -- for a
 * street that crosses at a skew (GitHub #415). The 45-degree arm is the existing
 * {@code trafficpolehorizontalangle*}.
 *
 * <p>Like a mast arm curve, an arm is a run of real blocks, one per row of the grid it crosses,
 * each drawing its own slice of one tube and growing mount hardware toward anything mountable
 * beside, above or below it (gen_mast_arm_angled.py). Unlike a curve, its length is the player's:
 *
 * <ul>
 *   <li><b>Place</b> it against a pole to start an arm. It reaches away from the face clicked,
 *   as every pole accessory does, and slants toward whichever half of that face was clicked.</li>
 *   <li><b>Right-click</b> any cell of an arm with the same item to add a cell at its tip; the
 *   next cell is often a diagonal neighbour, so the arm finds it rather than the player. Sneak
 *   to place a separate arm beside one instead.</li>
 *   <li><b>Break</b> a cell and it goes with every cell beyond it, each dropping its item where
 *   it stood (nothing in creative).</li>
 * </ul>
 *
 * <p>A cell stores its index along the arm in the curve's tile entity and which way the arm
 * drifts in its metadata ({@link #MIRROR}); its column, its slot of geometry and its root follow
 * from those and the facing ({@link AngledMastArmProfile}). The line passes through the pole's
 * axis rather than the road paint's phase, which at 1:2, 1:4 and 1:8 cannot pass through a
 * cell's centre.
 */
public class BlockTrafficPoleMastArmAngled extends BlockTrafficPoleMastArmCurve {

  /**
   * Whether the arm drifts toward its facing's counter-clockwise side (model west) rather than
   * clockwise (model east). Stored in metadata bit 2.
   */
  public static final PropertyBool MIRROR = PropertyBool.create("mirror");

  /**
   * The longest arm, in cells. Far past any real mast arm; it bounds the walk to the tip.
   */
  public static final int MAX_CELLS = 64;

  /**
   * Set while a creative player breaks a cell, so the cells beyond it go without dropping.
   * Every other removal (survival, an explosion, {@code /setblock ... destroy}) drops one item
   * where each cell beyond stood: vanilla calls a block's drops before or after it is removed
   * depending on the path, so they cannot be paid back through the broken cell's drops.
   */
  private static final ThreadLocal<Boolean> CREATIVE_BREAK = new ThreadLocal<>();

  private final AngledMastArmProfile angled;

  /**
   * Constructs an angled mast arm block.
   *
   * @param registryName the block's registry name
   * @param slope        the arm's slope
   */
  public BlockTrafficPoleMastArmAngled(String registryName, AngledMastArmProfile slope) {
    super(registryName, armProfile(slope));
    this.angled = slope;
    setDefaultState(getDefaultState().withProperty(MIRROR, false));
    setSoundType(SoundType.METAL);
  }

  /**
   * The slope as the base class's profile. Only the shape count matters to it: this block lays
   * out, demolishes and measures its own cells.
   */
  private static ICurvedArmProfile armProfile(AngledMastArmProfile slope) {
    return new ICurvedArmProfile() {
      @Override
      public int getCellCount() {
        return 1;
      }

      @Override
      public int[] getCellOffset(int index) {
        return new int[]{0, 0};
      }

      @Override
      public double[] getCellBox(int index) {
        return slope.getBox(0);
      }

      @Override
      public int getShapeCount() {
        return slope.getShapeCount();
      }

      @Override
      public int poleSide(int cell) {
        return 0;
      }

      @Override
      public int shapeIndex(int cell, int mountMask, CsmPoleFit fit) {
        return mountMask;
      }

      @Override
      public String describe() {
        return String.format("1:%d angled mast arm", slope.getRun());
      }
    };
  }

  /**
   * Gets the slope of this arm.
   *
   * @return the slope
   */
  public AngledMastArmProfile getSlope() {
    return angled;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, MIRROR,
        shapeProperty(pendingProfile().getShapeCount()));
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return super.getStateFromMeta(meta & 3).withProperty(MIRROR, (meta & 4) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return super.getMetaFromState(state) | (state.getValue(MIRROR) ? 4 : 0);
  }

  /**
   * Faces away from the clicked face (the pole family's rule) and slants toward the half of
   * that face the player clicked: the right half (looking at the face) drifts the arm right.
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    IBlockState state = super.getStateForPlacement(worldIn, pos, facing, hitX, hitY, hitZ, meta,
        placer);
    // Clicked on a pole's side, the arm reaches away from that face whichever way the player
    // stands; clicked on a top or bottom, toward the player, as the base class has it.
    if (facing.getAxis().isHorizontal()) {
      state = state.withProperty(FACING, facing);
    }
    EnumFacing armFacing = state.getValue(FACING);
    EnumFacing drift = armFacing.rotateY();
    float along;
    switch (drift) {
      case EAST:
        along = hitX;
        break;
      case WEST:
        along = 1.0F - hitX;
        break;
      case SOUTH:
        along = hitZ;
        break;
      default:
        along = 1.0F - hitZ;
        break;
    }
    return state.withProperty(MIRROR, along < 0.5F);
  }

  private EnumFacing driftOf(IBlockState state) {
    EnumFacing facing = state.getValue(FACING);
    return state.getValue(MIRROR) ? facing.rotateYCCW() : facing.rotateY();
  }

  /**
   * The world position of one cell of an arm.
   *
   * @param root  the arm's root, beside the pole
   * @param state any cell's state (facing and drift)
   * @param cell  the cell index
   *
   * @return the cell's position
   */
  public BlockPos cellPos(BlockPos root, IBlockState state, int cell) {
    return root.offset(state.getValue(FACING), cell).offset(driftOf(state), angled.column(cell));
  }

  /**
   * The root of the arm a cell belongs to.
   *
   * @param pos   the cell
   * @param state its state
   * @param cell  its index
   *
   * @return the root position
   */
  public BlockPos rootOf(BlockPos pos, IBlockState state, int cell) {
    return pos.offset(state.getValue(FACING), -cell).offset(driftOf(state), -angled.column(cell));
  }

  /**
   * The cell index stored at a position, or 0 if there is no tile entity yet.
   *
   * @param world the world
   * @param pos   the cell
   *
   * @return the index
   */
  public int cellIndex(IBlockAccess world, BlockPos pos) {
    TileEntity te = BlockUtils.getTileEntitySafe(world, pos);
    if (te instanceof TileEntityMastArmCurve) {
      return Math.max(0, Math.min(MAX_CELLS - 1, ((TileEntityMastArmCurve) te).getCellIndex()));
    }
    return 0;
  }

  private boolean sameArm(IBlockState a, IBlockState b) {
    return b.getBlock() == this && a.getValue(FACING) == b.getValue(FACING)
        && a.getValue(MIRROR) == b.getValue(MIRROR);
  }

  /**
   * Whether no cell of this arm follows the one at {@code pos}. Read off the next position's
   * block and its stored state alone, never its tile entity, so the previous tip re-draws its
   * cap away as soon as a cell is added, before the new cell's index reaches the client.
   */
  private boolean isTip(IBlockAccess world, BlockPos pos, IBlockState state, int cell) {
    if (cell >= MAX_CELLS - 1) {
      return true;
    }
    BlockPos next = cellPos(rootOf(pos, state, cell), state, cell + 1);
    return !sameArm(state, world.getBlockState(next));
  }

  @Override
  protected void layOutArm(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer) {
    setCellIndex(world, pos, 0);
  }

  /**
   * Adds a cell at the tip when the arm is right-clicked with its own item.
   */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    ItemStack held = player.getHeldItem(hand);
    if (held.isEmpty() || held.getItem() != Item.getItemFromBlock(this)) {
      return false;
    }
    if (world.isRemote) {
      return true;
    }
    int cell = cellIndex(world, pos);
    BlockPos root = rootOf(pos, state, cell);
    // Walk to the tip from here.
    while (cell < MAX_CELLS - 1 && sameArm(state, world.getBlockState(cellPos(root, state,
        cell + 1)))) {
      cell++;
    }
    if (cell >= MAX_CELLS - 1) {
      player.sendStatusMessage(new TextComponentString(
          "This arm is already " + MAX_CELLS + " blocks long"), true);
      return true;
    }
    BlockPos next = cellPos(root, state, cell + 1);
    if (!world.getBlockState(next).getBlock().isReplaceable(world, next)) {
      player.sendStatusMessage(new TextComponentString(String.format(
          "No room to extend the arm -- blocked at %d, %d, %d", next.getX(), next.getY(),
          next.getZ())), true);
      return true;
    }
    // The tip can be far from the cell clicked, so everything that guards an ordinary block
    // placement has to be asked about the tip itself: spawn protection, then claims and loggers
    // through the place event.
    if (!player.canPlayerEdit(next, facing, held) || !world.isBlockModifiable(player, next)) {
      refuseExtension(player);
      return true;
    }
    BlockSnapshot before = BlockSnapshot.getBlockSnapshot(world, next);
    world.setBlockState(next, getDefaultState().withProperty(FACING, state.getValue(FACING))
        .withProperty(MIRROR, state.getValue(MIRROR)), 3);
    if (ForgeEventFactory.onPlayerBlockPlace(player, before, facing, hand).isCanceled()) {
      undoPlacement(world, before);
      refuseExtension(player);
      return true;
    }
    setCellIndex(world, next, cell + 1);
    SoundType sound = getSoundType(state, world, next, player);
    world.playSound(null, next, sound.getPlaceSound(), SoundCategory.BLOCKS,
        (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
    if (!player.capabilities.isCreativeMode) {
      held.shrink(1);
    }
    return true;
  }

  private static void refuseExtension(EntityPlayer player) {
    player.sendStatusMessage(
        new TextComponentString("You cannot extend the arm there."), true);
  }

  /**
   * Takes every cell beyond the broken one with it: an arm with a gap in it would hang in the
   * air.
   */
  @Override
  protected void demolishArm(World world, BlockPos pos, IBlockState state) {
    int cell = cellIndex(world, pos);
    BlockPos root = rootOf(pos, state, cell);
    boolean drop = !Boolean.TRUE.equals(CREATIVE_BREAK.get());
    for (int i = cell + 1; i < MAX_CELLS; i++) {
      BlockPos next = cellPos(root, state, i);
      if (!sameArm(state, world.getBlockState(next))) {
        break;
      }
      world.setBlockToAir(next);
      if (drop) {
        spawnAsEntity(world, next, new ItemStack(this));
      }
    }
  }

  @Override
  public boolean removedByPlayer(@NotNull IBlockState state, @NotNull World world,
      @NotNull BlockPos pos, @NotNull EntityPlayer player, boolean willHarvest) {
    CREATIVE_BREAK.set(player.capabilities.isCreativeMode);
    try {
      return super.removedByPlayer(state, world, pos, player, willHarvest);
    } finally {
      CREATIVE_BREAK.remove();
    }
  }

  /**
   * Packs the cell's slot of geometry (from its index and whether it is the tip) and the sides
   * it has something mountable on into {@code shape}, as the curves do. The directions are in
   * model space, the arm facing north: model east is {@code facing.rotateY()} whichever way the
   * arm drifts.
   */
  @Override
  public @NotNull IBlockState getActualState(@NotNull IBlockState state,
      @NotNull IBlockAccess worldIn, @NotNull BlockPos pos) {
    EnumFacing facing = state.getValue(FACING);
    int cell = cellIndex(worldIn, pos);
    int slot = angled.slot(cell, isTip(worldIn, pos, state, cell),
        rootFit(worldIn, pos, state, cell));
    Class<?>[] ignore = AbstractBlockTrafficPole.IGNORE_BLOCK;
    int mask = 0;
    BlockPos down = pos.down();
    if (AbstractBlockTrafficPole.isMountableAdjacent(worldIn, down, ignore)
        || isHangingWireMount(worldIn, down)) {
      mask |= MastArmCurveProfile.MOUNT_DOWN;
    }
    if (AbstractBlockTrafficPole.isMountableAdjacent(worldIn, pos.up(), ignore)) {
      mask |= MastArmCurveProfile.MOUNT_UP;
    }
    if (AbstractBlockTrafficPole.isMountableAdjacent(worldIn, pos.offset(facing.rotateY()),
        ignore)) {
      mask |= MastArmCurveProfile.MOUNT_EAST;
    }
    if (AbstractBlockTrafficPole.isMountableAdjacent(worldIn, pos.offset(facing.rotateYCCW()),
        ignore)) {
      mask |= MastArmCurveProfile.MOUNT_WEST;
    }
    return state.withProperty(getShapeProperty(),
        slot * MastArmCurveProfile.SHAPE_STRIDE + mask);
  }

  private int slotAt(IBlockAccess world, BlockPos pos, IBlockState state) {
    int cell = cellIndex(world, pos);
    return angled.slot(cell, isTip(world, pos, state, cell), rootFit(world, pos, state, cell));
  }

  /**
   * How the root joins the pole behind it: a large pole hides the tube's end inside it, a thin or
   * pedestal pole gets a bolted bracket (as the mast arm curves' roots do). Anything else, and any
   * cell but the root, reads as large.
   */
  private static CsmPoleFit rootFit(IBlockAccess world, BlockPos pos, IBlockState state,
      int cell) {
    if (cell != 0) {
      return CsmPoleFit.LARGE;
    }
    Block pole = world.getBlockState(pos.offset(state.getValue(FACING).getOpposite())).getBlock();
    return pole instanceof AbstractBlockTrafficPole
        ? CsmPoleFit.forPoleRadius(((AbstractBlockTrafficPole) pole).getPoleRadius())
        : CsmPoleFit.LARGE;
  }

  /**
   * The tube's measured extent in this cell, unrotated (the base class turns it to the facing),
   * reflected for an arm drifting the other way.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    double[] b = angled.getBox(slotAt(source, pos, state));
    if (state.getValue(MIRROR)) {
      return new AxisAlignedBB(1.0 - b[3], b[1], b[2], 1.0 - b[0], b[4], b[5]);
    }
    return new AxisAlignedBB(b[0], b[1], b[2], b[3], b[4], b[5]);
  }

  @Nullable
  @Override
  public float[][] getWorldRails(IBlockAccess world, BlockPos pos, IBlockState state) {
    float[] r = angled.getRail(slotAt(world, pos, state));
    float x0 = r[0];
    float x1 = r[3];
    if (state.getValue(MIRROR)) {
      x0 = 16.0F - x0;
      x1 = 16.0F - x1;
    }
    EnumFacing facing = state.getValue(FACING);
    float[] a = turned(x0, r[2], facing);
    float[] b = turned(x1, r[5], facing);
    return new float[][]{{a[0], r[1], a[1], b[0], r[4], b[1], r[6]}};
  }

  @Override
  public boolean hangsHardwareBelow(IBlockAccess world, BlockPos pos) {
    return true;
  }
}

package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A kitchen cabinet that turns L and T corners by itself, as stairs do (#428): a base cabinet
 * (two doors, drawers, door and drawer, louvred, the sink base, the cooktop base), a wall
 * cabinet or open shelf, a bathroom vanity, an office desk. Its one {@link #SHAPE} property
 * (actual state, never stored, worked out by {@link CsmRunCorners}) says whether it is a straight
 * piece, where its run stops, and which corner it turns. A cabinet with another behind it facing
 * across it is an outside corner, its front wrapping round the outside of the L; one with another
 * in front facing across it is an inside corner, the two fronts meeting inside the L. Two
 * cabinets back to back, or side by side facing opposite ways, stay two runs.
 *
 * <p>It joins every cornering cabinet of its {@link KitchenLine} in any finish, whatever its
 * front: base cabinets with base cabinets, wall cabinets and shelves with each other, never a base
 * cabinet with a wall cabinet. A fitting standing in the run (the range, the dishwasher,
 * {@link IKitchenFitting}) never turns a corner itself, but a cabinet beside one that takes its
 * run counts that side as joined, so draws no end panel against it. So does a cabinet beside a
 * hand-placed corner block ({@link BlockKitchenCorner}, kept for the worlds that hold it) of its
 * own line and finish that takes its run, and the corner takes the cabinet's run in turn. Such a
 * side also counts as the run going on when the corner is worked out, so a cabinet between a
 * dishwasher and the end of a run behind it stays straight, the run behind butting against it.</p>
 *
 * <p>Only the facing is stored, as it was when these cabinets joined only left and right, so a
 * world saved then loads unchanged. A straight piece keeps the cabinet's box; an inside corner,
 * whose two runs fill the block between them, covers the block across, and an outside corner the
 * square where the two runs' depths cross.</p>
 *
 * @since 2026.12
 */
public class BlockKitchenRun extends BlockKitchenCabinet {

  /** The cabinet's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /**
   * Constructs a cabinet that turns corners.
   *
   * @param registryName its registry name, ending in its finish
   * @param box          its box facing north, in sixteenths
   * @param line         the run it joins
   * @param slots        how many slots it holds, a multiple of nine, or zero
   * @param front        what it opens with
   */
  public BlockKitchenRun(String registryName, int[] box, KitchenLine line, int slots,
      KitchenFront front) {
    super(registryName, box, line, slots, front);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, shape(world, pos, s.getValue(FACING)));
  }

  /**
   * The shape of the cabinet at {@code pos} facing {@code f}: its corner and joins among its
   * line's cornering cabinets, a fitting or a corner block that takes its run beside it counted
   * as its run going on ({@link ResidentialRunCorners}). So a cabinet with a dishwasher on one
   * side and another run behind it, facing across toward the dishwasher, is a straight piece the
   * run behind butts against (a T), not an outside corner wrapping into the dishwasher.
   *
   * @param world the world
   * @param pos   this cabinet
   * @param f     the way it faces
   *
   * @return its shape
   */
  protected CsmRunShape shape(IBlockAccess world, BlockPos pos, EnumFacing f) {
    return ResidentialRunCorners.shape(
        CsmRunCorners.runs(world, this, FACING, BlockKitchenRun::sameKind),
        (at, side, g) -> carriesOn(world, at, side, g), pos, f);
  }

  /**
   * Whether the block at {@code at}, past {@code side} of a cabinet of this line facing
   * {@code g}, is a fitting (the range, the dishwasher) or a corner block of this line and
   * finish that takes the cabinet's run. Neither is asked its own shape, so two cornering
   * cabinets never ask each other round in a circle.
   */
  private boolean carriesOn(IBlockAccess world, BlockPos at, EnumFacing side, EnumFacing g) {
    IBlockState s = world.getBlockState(at);
    Block b = s.getBlock();
    if (b instanceof IKitchenFitting) {
      return ((IKitchenFitting) b).fitsRun(s, side.getOpposite(), g, getLine());
    }
    if (b instanceof BlockKitchenCorner) {
      // The cabinet whose run it would carry is the one beside it, which is not always the one
      // asking: a cabinet also asks this about its neighbours' sides.
      Block run = world.getBlockState(at.offset(side.getOpposite())).getBlock();
      BlockKitchenCabinet owner = run instanceof BlockKitchenRun ? (BlockKitchenRun) run : this;
      BlockKitchenCorner corner = (BlockKitchenCorner) b;
      return corner.getLine() == owner.getLine() && corner.getFinish().equals(owner.getFinish())
          && corner.acceptsRun(world, at, s, side.getOpposite(), g);
    }
    return false;
  }

  /**
   * {@code shape} with its run joined on the left, the right or both where it would have ended
   * there ({@link ResidentialRunCorners#joinedTo}).
   *
   * @param shape the shape among its kind
   * @param left  whether the run goes on to the left
   * @param right whether it goes on to the right
   *
   * @return the shape
   */
  public static CsmRunShape joinedTo(CsmRunShape shape, boolean left, boolean right) {
    return ResidentialRunCorners.joinedTo(shape, left, right);
  }

  /**
   * Whether two blocks are one run: cornering cabinets of one line, in any finish.
   *
   * @param self  the cabinet asking
   * @param other its neighbour
   *
   * @return whether they join
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    return self instanceof BlockKitchenRun && other instanceof BlockKitchenRun
        && ((BlockKitchenRun) self).getLine() == ((BlockKitchenRun) other).getLine();
  }

  /**
   * Whether the cabinet in {@code state} (its actual state) stands at a corner.
   *
   * @param state the actual state
   *
   * @return whether it turns a corner
   */
  protected static boolean isCorner(IBlockState state) {
    return state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight();
  }

  /**
   * Takes a run (a corner block's) facing its own way on a side its shape is joined on: a
   * straight cabinet on either side, a corner only along its own run.
   */
  @Override
  public boolean acceptsRun(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side,
      EnumFacing runFacing) {
    if (!acceptsRun(state, side, runFacing)) {
      return false;
    }
    EnumFacing f = state.getValue(FACING);
    return shape(world, pos, f).joins(f, side);
  }

  /**
   * A straight piece keeps the cabinet's box. An inside corner covers the block across at the
   * cabinet's height; an outside corner covers the square where the two runs' depths cross, at
   * the back on the side its own run goes on. The state is the actual one, turned to the block's
   * facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return runBox(super.getBlockBoundingBox(state, source, pos), state);
  }

  /**
   * The box of a run block in {@code state} (its actual state): its straight box, or
   * {@link #cornerBox} where it turns a corner.
   *
   * @param box   the straight box, facing north
   * @param state the actual state
   *
   * @return the box, facing north
   */
  static AxisAlignedBB runBox(AxisAlignedBB box, IBlockState state) {
    return isCorner(state) ? cornerBox(box, state.getValue(SHAPE)) : box;
  }

  /**
   * The box of a run block turning a corner, from its straight box facing north: an inside corner
   * covers the block across at the straight box's height, an outside corner the square where the
   * two runs' depths cross, at the back on the side its own run goes on.
   *
   * @param box   the straight box, facing north
   * @param shape the corner it turns
   *
   * @return the corner's box, facing north
   */
  public static AxisAlignedBB cornerBox(AxisAlignedBB box, CsmRunShape shape) {
    if (shape.isInner()) {
      return new AxisAlignedBB(0, box.minY, 0, 1, box.maxY, 1);
    }
    // Facing north, its depth runs from minZ to the back; an outer corner turning right goes on
    // to the west, so its square is that depth wide from the west side, and the mirror for left.
    double depth = 1 - box.minZ;
    boolean right = shape == CsmRunShape.OUTER_RIGHT || shape == CsmRunShape.OUTER_RIGHT_END;
    return right ? new AxisAlignedBB(0, box.minY, box.minZ, depth, box.maxY, 1)
        : new AxisAlignedBB(1 - depth, box.minY, box.minZ, 1, box.maxY, 1);
  }
}

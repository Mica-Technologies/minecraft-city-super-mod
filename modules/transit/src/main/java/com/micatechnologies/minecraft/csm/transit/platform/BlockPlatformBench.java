package com.micatechnologies.minecraft.csm.transit.platform;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.codeutils.EntityCsmSeat;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Beam seating: the platform bench (perforated steel seats with armrests on a beam) and the
 * airport's gate seating, two seats a block. Benches side by side join into one row (an armrest
 * at every joint, the end armrests only at the ends) and turn L and T corners by themselves, as
 * stairs do (#428): where two rows meet at right angles the corner block is a corner table on the
 * meeting of the two beams, as beam seating turns a corner, with a length of beam out to each
 * side it joins. Its one {@link #SHAPE} property (actual state, never stored; Core's
 * {@link CsmRunCorners}) says which. A row joins its own kind in any colour
 * ({@link CsmJoinFamilies#same}: the black and blue gate seating are one row, the platform bench
 * joins only platform benches), and rows facing opposite ways, back to back or side by side,
 * never join.
 *
 * <p>Only the facing is stored, as it was when the row was left and right booleans, so a world
 * saved then loads unchanged. A click sits the player in the seat nearer where they clicked, as a
 * park bench does, through Core's {@link EntityCsmSeat}; each seat takes one person. A corner
 * table is not sat on, and its box covers the block across at the bench's height.</p>
 *
 * <p>The seats' places are the generator's ({@code gen_transit_platforms.py}, {@code SEATS}):
 * their middles are {@link #SEAT_SIDE} either side of the block's middle and {@link #SEAT_FORWARD}
 * in front of it.</p>
 *
 * @since 2026.9
 */
public class BlockPlatformBench extends BlockPlatformFixture {

  /** The row's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** How far each seat's middle is from the block's middle, sideways, in blocks. */
  private static final double SEAT_SIDE = 3.65 / 16.0;
  /** How far the seats' middles are in front of the block's middle, in blocks. */
  private static final double SEAT_FORWARD = 1.5 / 16.0;
  /** The seat's height above the block, and how far above that the rider sits. */
  private static final double SEAT_Y = 0.1;
  private static final double RIDER_OFFSET = 0.3;
  /** Half the width of the space another seat must not be in for this one to be free. */
  private static final double SEAT_ROOM = 0.15;

  /** Whether this piece has seats: the table piece of a row has none. */
  private final boolean seats;

  /**
   * Constructs a bench.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockPlatformBench(String registryName, double[] box) {
    this(registryName, box, true);
  }

  /**
   * Constructs a piece of a row, with or without seats. A piece without (the gate seating's
   * table) is the same class as the seats, so it joins their rows ({@link CsmJoinFamilies#same}
   * asks for one class and one family), and a click on it does nothing.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   * @param seats        whether it has seats to sit on
   */
  public BlockPlatformBench(String registryName, double[] box, boolean seats) {
    super(registryName, box);
    this.seats = seats;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return state.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING));
  }

  /**
   * A corner table covers the whole block across at the bench's height; a straight piece keeps
   * the bench's box. The state is the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    AxisAlignedBB box = super.getBlockBoundingBox(state, source, pos);
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return new AxisAlignedBB(0, box.minY, 0, 1, box.maxY, 1);
    }
    return box;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (!seats || player.isSneaking() || hand != EnumHand.MAIN_HAND) {
      return false;
    }
    if (!getActualState(state, world, pos).getValue(SHAPE).isStraight()) {
      return false;    // a corner table is not a seat
    }
    if (world.isRemote) {
      return true;
    }
    EnumFacing front = state.getValue(FACING);
    EnumFacing right = front.rotateY();
    double across = (hitX - 0.5) * right.getXOffset() + (hitZ - 0.5) * right.getZOffset();
    double sideways = across < 0 ? -SEAT_SIDE : SEAT_SIDE;
    double sx = pos.getX() + 0.5 + right.getXOffset() * sideways
        + front.getXOffset() * SEAT_FORWARD;
    double sz = pos.getZ() + 0.5 + right.getZOffset() * sideways
        + front.getZOffset() * SEAT_FORWARD;
    BlockPos out = pos.offset(front);
    AxisAlignedBB room = new AxisAlignedBB(sx - SEAT_ROOM, pos.getY(), sz - SEAT_ROOM,
        sx + SEAT_ROOM, pos.getY() + 1, sz + SEAT_ROOM);
    EntityCsmSeat.sit(world, pos, room, "gui.csm.seat.taken", sx, pos.getY() + SEAT_Y, sz,
        RIDER_OFFSET, front, out.getX() + 0.5, out.getY(), out.getZ() + 0.5, player);
    return true;
  }
}

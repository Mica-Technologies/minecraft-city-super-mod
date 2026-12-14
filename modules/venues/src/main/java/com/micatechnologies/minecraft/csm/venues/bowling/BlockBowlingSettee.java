package com.micatechnologies.minecraft.csm.venues.bowling;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.venues.BlockVenue;
import com.micatechnologies.minecraft.csm.venues.VenueRunCorners;
import com.micatechnologies.minecraft.csm.venues.seating.StadiumSeating;
import javax.annotation.Nonnull;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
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
 * The bowlers' settee: a padded vinyl bench with a high back on a chrome plinth. Straight pieces
 * join side by side into a run, draw an arm where it stops and turn square L and T corners by
 * themselves, as stairs do (#428): their one {@link #SHAPE} property (actual state, worked out by
 * {@link CsmRunCorners} among straight settees) says whether a piece is a straight, where its run
 * stops, and which corner it turns. One with another straight behind it facing across it is an
 * outside corner, the seat wrapping round the outside of the L and the backs meeting inside it;
 * one with another in front facing across it is an inside corner, the seats meeting inside the
 * L. Two back to back, or side by side facing opposite ways, stay two runs.
 *
 * <p>The corner piece ({@code bowling_settee_corner}) stays: it turns the run a quarter round a
 * curve, so straights and corners make the horseshoe a pair of lanes sits in. A straight beside
 * a corner piece that turns into it counts that side joined and draws no arm against it. A click
 * sits on either (Core's seat entity).</p>
 *
 * <p><b>Metadata</b>: the facing (S 0, W 1, N 2, E 3), the way a sitter faces. A corner facing
 * north joins a straight to its east (facing north) and one to its north (facing east): the
 * curve's inside is the block's north-east corner. Only the facing is stored, so worlds saved
 * before the straights turned corners load unchanged.</p>
 *
 * @since 2026.10
 */
public class BlockBowlingSettee extends BlockVenue {

  /** A straight's shape (actual state); the corner piece has none. */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private static final ThreadLocal<Boolean> PENDING = new ThreadLocal<>();
  private static final double SEAT_TOP = 7.5 / 16.0;
  private static final AxisAlignedBB STRAIGHT = new AxisAlignedBB(0, 0, 3 / 16.0, 1, 16 / 16.0,
      1);
  private static final AxisAlignedBB CORNER = new AxisAlignedBB(0, 0, 0, 1, 16 / 16.0, 1);

  private final boolean corner;

  /**
   * Constructs a settee piece.
   *
   * @param registryName its registry name
   * @param corner       the corner rather than a straight
   */
  public BlockBowlingSettee(String registryName, boolean corner) {
    super(stash(registryName, corner), Material.CLOTH, SoundType.CLOTH, 1.0F);
    this.corner = corner;
    PENDING.remove();
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
  }

  private static String stash(String registryName, boolean corner) {
    PENDING.set(corner);
    return registryName;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    if (Boolean.TRUE.equals(PENDING.get())) {
      return new CsmBlockStateContainer(this, FACING);
    }
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex();
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    if (corner) {
      return state;
    }
    EnumFacing f = state.getValue(FACING);
    CsmRunShape shape = VenueRunCorners.shape(world, pos, this, FACING);
    return state.withProperty(SHAPE, VenueRunCorners.joinedTo(shape,
        cornerTurnsInto(world, pos, f, f.rotateYCCW()),
        cornerTurnsInto(world, pos, f, f.rotateY())));
  }

  /**
   * Whether the block on {@code side} of a straight facing {@code f} is a corner piece whose
   * curve carries the straight's run on: a corner facing C takes a straight on its side a
   * quarter clockwise of C facing C, and one on its side C facing a quarter clockwise of C.
   */
  private static boolean cornerTurnsInto(IBlockAccess world, BlockPos pos, EnumFacing f,
      EnumFacing side) {
    IBlockState s = world.getBlockState(pos.offset(side));
    if (!(s.getBlock() instanceof BlockBowlingSettee)
        || !((BlockBowlingSettee) s.getBlock()).corner) {
      return false;
    }
    EnumFacing c = s.getValue(FACING);
    EnumFacing from = side.getOpposite();
    return (from == c.rotateY() && f == c) || (from == c && f == c.rotateY());
  }

  /**
   * A corner piece fills the block; a straight's corner covers the block across too, and a
   * straight piece keeps the settee's box. The state is the actual one, turned to the block's
   * facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (corner) {
      return CORNER;
    }
    if (state.getPropertyKeys().contains(SHAPE) && !state.getValue(SHAPE).isStraight()) {
      return CORNER;
    }
    return STRAIGHT;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (player.isSneaking()) {
      return false;
    }
    if (!world.isRemote) {
      EnumFacing f = state.getValue(FACING);
      StadiumSeating.sit(world, pos, f, SEAT_TOP, 0.0, player);
    }
    return true;
  }
}

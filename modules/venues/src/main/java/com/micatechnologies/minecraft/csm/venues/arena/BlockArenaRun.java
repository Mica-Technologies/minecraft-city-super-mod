package com.micatechnologies.minecraft.csm.venues.arena;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.venues.BlockVenue;
import com.micatechnologies.minecraft.csm.venues.VenueRunCorners;
import com.micatechnologies.minecraft.csm.venues.seating.StadiumSeating;
import javax.annotation.Nonnull;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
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
 * An event floor piece that joins side by side into a run: the player bench (a padded seat on
 * a steel frame, no back: the boards behind the players are the back), the penalty box bench (a
 * padded seat and back) and the scorer's table (a counter whose front is an LED panel, an
 * animated texture, so nothing ticks); and a ballpark's dugout bench, dugout rail and dugout
 * canopy; a football team bench and a soccer substitutes' shelter; a bowling centre's house ball
 * rack and shoe counter; a pool's backstroke flags; a golf bench; a skate park's grind rail and
 * ledge. Each block draws its own length; where the run stops it draws an end frame or end
 * panel.
 *
 * <p>The benches, the scorer's table, the dugout's rail and canopy, the substitutes' shelter and
 * the shoe counter ({@link Kind#turns}) also turn L and T corners by themselves, as stairs do
 * (#428): their one {@link #SHAPE} property (actual state, never stored, worked out by
 * {@link CsmRunCorners} among blocks of the same piece) says whether a block is a straight
 * piece, where its run stops, and which corner it turns. One with another of its piece behind it
 * facing across it is an outside corner, its front wrapping round the outside of the L; one with
 * another in front facing across it is an inside corner, the fronts meeting inside the L. Two
 * back to back, or side by side facing opposite ways, stay two runs. A corner's box covers the
 * whole block across at the piece's height. The ball rack, the backstroke flags, the golf bench
 * and the skate park's rail and ledge keep left and right ends only ({@code end_l},
 * {@code end_r}, actual state): a rack of balls, a line of pennants over a lane, a bench on a
 * course and a grind rail run straight.</p>
 *
 * <p><b>Metadata</b>: the facing (S 0, W 1, N 2, E 3), the way a sitter or scorer faces: the
 * ice or court. Only the facing is stored, so worlds saved before the corners load unchanged. A
 * bench is sat on with a click (Core's seat entity, one sitter a block).</p>
 *
 * @since 2026.10
 */
public class BlockArenaRun extends BlockVenue {

  /** Which piece. */
  public enum Kind {
    /** The player bench: a seat, no back. */
    PLAYER_BENCH(BlockVenueBox.of(0, 0, 3, 16, 9, 13), 9.0 / 16.0, true),
    /** The penalty box bench: a seat and back. */
    PENALTY_BENCH(BlockVenueBox.of(0, 0, 3, 16, 17.5, 15.5), 9.0 / 16.0, true),
    /** The scorer's table. */
    SCORERS_TABLE(BlockVenueBox.of(0, 0, 0.5, 16, 14, 15), -1, true),
    /** A ballpark's dugout bench: aluminium slats on a green frame, with a back. */
    DUGOUT_BENCH(BlockVenueBox.of(0, 0, 3, 16, 18, 15.5), 9.25 / 16.0, true),
    /** The dugout's front rail: a padded top rail on posts, to lean on. */
    DUGOUT_RAIL(BlockVenueBox.of(0, 0, 6, 16, 18, 10), -1, true),
    /** The dugout's canopy: a roof deck at the top of its cell with a padded front fascia. */
    DUGOUT_CANOPY(BlockVenueBox.of(0, 11, 0, 16, 16, 16), -1, true),
    /** A football sideline's team bench: aluminium planks and a backrest. */
    TEAM_BENCH(BlockVenueBox.of(0, 0, 4, 16, 17, 14.75), 8.5 / 16.0, true),
    /** A soccer substitutes' shelter: seats against a back panel under a clear roof, two blocks
     * tall (the roof has no collision). */
    SUB_SHELTER(BlockVenueBox.of(0, 0, 6, 16, 16, 16), 9.0 / 16.0, true),
    /** A bowling centre's house ball rack: three sloped shelves of balls. */
    BALL_RACK(BlockVenueBox.of(0, 0, 2, 16, 16, 14), -1, false),
    /** A bowling centre's shoe counter, its top at a metre. */
    SHOE_COUNTER(BlockVenueBox.of(0, 0, 0, 16, 16, 16), -1, true),
    /** A court's players' bench: slats and a backrest on a green frame. */
    COURT_BENCH(BlockVenueBox.of(0, 0, 4, 16, 16, 14.5), 8.0 / 16.0, true),
    /** A pool's backstroke flags: pennants on a line 1.8 m over the water, a pole at each end
     * reaching down to the deck below. */
    BACKSTROKE_FLAGS(BlockVenueBox.of(0, 8, 7, 16, 14, 9), -1, false),
    /** A golf course's bench: slats on cast ends. */
    GOLF_BENCH(BlockVenueBox.of(0, 0, 3, 16, 15, 14), 7.5 / 16.0, false),
    /** A skate park's grind rail: a round rail on posts, its ends flared to the ground. */
    GRIND_RAIL(BlockVenueBox.of(0, 0, 7, 16, 5.5, 9), -1, false),
    /** A skate park's ledge: a concrete block with a steel angle on its top front edge. */
    SKATE_LEDGE(BlockVenueBox.of(0, 0, 0, 16, 7, 9), -1, false);

    final AxisAlignedBB box;
    final double seatTop;
    /** Whether the piece turns corners by itself (a {@link #SHAPE}) rather than ending left and
     * right only. */
    public final boolean turns;

    Kind(AxisAlignedBB box, double seatTop, boolean turns) {
      this.box = box;
      this.seatTop = seatTop;
      this.turns = turns;
    }
  }

  /** The run stops on the left (the sitter's). Actual; pieces that turn no corner. */
  public static final PropertyBool END_L = PropertyBool.create("end_l");
  /** The run stops on the right. Actual; pieces that turn no corner. */
  public static final PropertyBool END_R = PropertyBool.create("end_r");
  /** The run's shape (actual state); pieces that turn corners. */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** The piece, for {@link #createBlockState}, which the base constructor calls before fields
   * are set. */
  private static final ThreadLocal<Kind> PENDING = new ThreadLocal<>();

  private final Kind kind;

  /**
   * Constructs a run piece.
   *
   * @param registryName its registry name
   * @param kind         which piece
   */
  public BlockArenaRun(String registryName, Kind kind) {
    super(registryName, stash(kind), wooden(kind) ? SoundType.WOOD : SoundType.METAL, 1.5F);
    this.kind = kind;
    PENDING.remove();
    IBlockState s = blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH);
    if (!kind.turns) {
      s = s.withProperty(END_L, true).withProperty(END_R, true);
    }
    setDefaultState(s);
  }

  private static Material stash(Kind kind) {
    PENDING.set(kind);
    return wooden(kind) ? Material.WOOD : Material.IRON;
  }

  private static boolean wooden(Kind kind) {
    return kind == Kind.SCORERS_TABLE || kind == Kind.SHOE_COUNTER || kind == Kind.GOLF_BENCH;
  }

  private Kind kind() {
    return kind != null ? kind : PENDING.get();
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    if (kind().turns) {
      return new CsmBlockStateContainer(this, FACING, SHAPE);
    }
    return new CsmBlockStateContainer(this, FACING, END_L, END_R);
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
    if (kind.turns) {
      return state.withProperty(SHAPE, VenueRunCorners.shape(world, pos, this, FACING));
    }
    EnumFacing f = state.getValue(FACING);
    return state.withProperty(END_L, !same(world, pos.offset(f.rotateYCCW()), f))
        .withProperty(END_R, !same(world, pos.offset(f.rotateY()), f));
  }

  private boolean same(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    IBlockState s = world.getBlockState(pos);
    return s.getBlock() == this && s.getValue(FACING) == facing;
  }

  /**
   * The piece's box; a corner covers the whole block across at the piece's height. The state is
   * the actual one, turned to the block's facing by the caller.
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    if (state.getPropertyKeys().contains(SHAPE)) {
      return VenueRunCorners.box(kind.box, state.getValue(SHAPE));
    }
    return kind.box;
  }

  @Override
  @javax.annotation.Nullable
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return kind == Kind.BACKSTROKE_FLAGS ? NULL_AABB
        : super.getCollisionBoundingBox(state, source, pos);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (kind.seatTop < 0 || player.isSneaking()) {
      return false;
    }
    if (!world.isRemote) {
      StadiumSeating.sit(world, pos, state.getValue(FACING), kind.seatTop, 0.0, player);
    }
    return true;
  }

  /** Box helpers in pixels. */
  static final class BlockVenueBox {

    private BlockVenueBox() {
    }

    static AxisAlignedBB of(double x0, double y0, double z0, double x1, double y1, double z1) {
      return new AxisAlignedBB(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, y1 / 16.0, z1 / 16.0);
    }
  }
}

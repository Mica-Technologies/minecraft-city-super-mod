package com.micatechnologies.minecraft.csm.healthcare.clinical;

import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.healthcare.BlockHealthcare;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareMaterial;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A nurses' station counter ({@code nurse_station_counter}, and the counter with monitors): a
 * transaction ledge over a front panel facing the corridor, a work surface behind it at desk
 * height. Counters side by side join into one counter, with an end panel only where the run
 * stops, and turn L and T corners by themselves as stairs do (#428): the ledge and front wrap
 * round the outside of an L, or meet inside one.
 *
 * <p><b>Metadata</b>: bits 0-1 the facing (S 0, W 1, N 2, E 3), the way the front faces, towards
 * the corridor. Its one {@link #SHAPE} property (actual state, never stored) comes from
 * {@link CsmRunCorners}: a counter joins any station piece that faces the same way beside it or
 * turns a corner into it, and never one facing the other way, so two counters back to back stay
 * two counters. Only the facing is stored, as it was when the ends were left and right booleans,
 * so a world saved then loads unchanged.</p>
 *
 * <p>The hand-placed corner ({@code nurse_station_corner}, {@link BlockNurseStationCorner}) is a
 * station piece too: counters read its facing as any other's, so a counter facing the same way
 * joins it on its east side (model space) and one facing its {@code rotateYCCW()} joins it on its
 * south side, as before.</p>
 *
 * @since 2026.10
 */
public class BlockNurseStation extends BlockHealthcare {

  /** The counter's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private static final IProperty<?>[] ACTUAL = {SHAPE};

  /**
   * Constructs a station counter.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockNurseStation(String registryName, int[] box) {
    super(registryName, box, HealthcareMaterial.WOOD, Mount.FLOOR, true);
  }

  @Override
  protected IProperty<?>[] actualProperties() {
    return ACTUAL;
  }

  @Override
  protected IBlockState defaultExtras(IBlockState state) {
    return state.getPropertyKeys().contains(SHAPE)
        ? state.withProperty(SHAPE, CsmRunShape.SINGLE) : state;
  }

  /**
   * Whether a neighbouring block is a station piece: the counters, the counter with monitors and
   * the hand-placed corner all join one another.
   *
   * @param self  the piece asking
   * @param other its neighbour
   *
   * @return whether they join
   *
   * @since 2026.12
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    return other instanceof BlockNurseStation;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos) {
    IBlockState s = super.getActualState(state, world, pos);
    if (!s.getPropertyKeys().contains(SHAPE)) {
      return s;
    }
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockNurseStation::sameKind));
  }
}

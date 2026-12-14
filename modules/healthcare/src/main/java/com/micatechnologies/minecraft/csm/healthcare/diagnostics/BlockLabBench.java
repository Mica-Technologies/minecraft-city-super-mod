package com.micatechnologies.minecraft.csm.healthcare.diagnostics;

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
 * A laboratory bench ({@code lab_bench}, {@code lab_bench_sink}): cabinets under a black epoxy
 * worktop a block high, with a reagent shelf over the back of it. Benches side by side join into
 * one bench, with an end panel only where the run stops, and turn L and T corners by themselves
 * as stairs do (#428): the cabinets wrap round the outside of an L or meet in a blind corner
 * inside one, and the reagent shelf follows the backs round the corner.
 *
 * <p><b>Metadata</b>: bits 0-1 the facing (S 0, W 1, N 2, E 3), the way the front faces. Its one
 * {@link #SHAPE} property (actual state, never stored) comes from {@link CsmRunCorners}: a bench
 * joins any lab bench, the plain one and the sink alike, that faces the same way beside it or
 * turns a corner into it. A bench facing the other way is never joined, beside it or behind it,
 * so two rows of benches back to back stay two rows. Only the facing is stored, as it was when
 * the ends were left and right booleans, so a world saved then loads unchanged. The worktop is at
 * the top of the cell, so a bench-top instrument (centrifuge, microscope, haematology analyser)
 * is set in the cell above.</p>
 *
 * @since 2026.10
 */
public class BlockLabBench extends BlockHealthcare {

  /** The bench's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private static final IProperty<?>[] ACTUAL = {SHAPE};

  /**
   * Constructs a bench.
   *
   * @param registryName its registry name
   */
  public BlockLabBench(String registryName) {
    super(registryName, new int[]{0, 0, 0, 16, 16, 16}, HealthcareMaterial.WOOD, Mount.FLOOR,
        true);
  }

  @Override
  protected IProperty<?>[] actualProperties() {
    return ACTUAL;
  }

  @Override
  protected IBlockState defaultExtras(IBlockState state) {
    return state.withProperty(SHAPE, CsmRunShape.SINGLE);
  }

  /**
   * Whether a neighbouring block is a lab bench: every bench joins every other, sink or not.
   *
   * @param self  the bench asking
   * @param other its neighbour
   *
   * @return whether they join
   *
   * @since 2026.12
   */
  public static boolean sameKind(Block self, @Nullable Block other) {
    return other instanceof BlockLabBench;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos) {
    IBlockState s = super.getActualState(state, world, pos);
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING,
        BlockLabBench::sameKind));
  }
}

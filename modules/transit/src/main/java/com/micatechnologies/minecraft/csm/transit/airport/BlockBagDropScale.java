package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The bag drop scale, set between check-in desks: a piece of the {@code "checkin"} run, so the
 * desks beside it, facing its way, join it and draw no end panel against it, and a desk with one
 * behind it facing across turns its corner round it. The scale itself is drawn the same wherever
 * it stands (a low weighing belt into the wall behind), so it keeps no shape: four states, the
 * facing only, which is all that was ever stored.
 *
 * @since 2026.12
 */
public class BlockBagDropScale extends BlockAirportCounter {

  /**
   * Constructs the scale.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockBagDropScale(String registryName, double[] box) {
    super(registryName, "checkin", box);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return state;
  }
}

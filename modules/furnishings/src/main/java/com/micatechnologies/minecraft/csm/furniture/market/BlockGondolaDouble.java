package com.micatechnologies.minecraft.csm.furniture.market;

import net.minecraft.util.EnumFacing;

/**
 * Double-sided gondola shelving: the pegboard down the middle of the block and the same stock on
 * both faces, so an island row is one block thick where two one-sided gondolas back to back are
 * two (#459). Drawn by {@code gen_furniture_market.py}, which draws one half twice.
 *
 * <p>It joins and stacks as {@link BlockGondola} does, but only with its own kind: a one-sided
 * gondola's back is at the edge of its block, not the middle. Turned half round it looks the same,
 * so two that face opposite ways still join.</p>
 *
 * @since 2027.1
 */
public class BlockGondolaDouble extends BlockGondola {

  /**
   * Constructs a double-sided gondola.
   *
   * @param registryName its registry name, ending in what it is stocked with
   */
  public BlockGondolaDouble(String registryName) {
    super(registryName, new int[]{0, 0, 0, 16, 16, 16});
  }

  @Override
  public boolean joins(EnumFacing mine, EnumFacing other, boolean otherDouble) {
    return otherDouble && mine.getAxis() == other.getAxis();
  }
}

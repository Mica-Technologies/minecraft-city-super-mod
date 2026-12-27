package com.micatechnologies.minecraft.csm.lifesafety;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Sprinklers that differ only in registry name and box: the wall and ceiling heads and the older
 * designs. A head that joins an exposed pipe is a
 * {@link com.micatechnologies.minecraft.csm.lifesafety.fireprotection.BlockSprinklerHead}.
 *
 * @since 2026.12
 */
public class BlockFireSprinklerFactory extends AbstractBlockFireSprinkler {

  private final AxisAlignedBB boundingBox;

  public BlockFireSprinklerFactory(String registryName, AxisAlignedBB boundingBox) {
    super(registryName);
    this.boundingBox = boundingBox;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }
}

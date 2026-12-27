package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.ICsmPostTopFixture;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * Factory for creating {@link AbstractBrightLightPoleColored} blocks that only differ in registry
 * name, bounding box, and X offset. Eliminates the need for a separate class file per post light.
 *
 * <p>Every post light sits on a pole top, so every one is an {@link ICsmPostTopFixture}: a
 * concrete pole under it shows its collar and tenon.
 *
 * @since 2026.4
 */
public class BlockBrightLightPoleColoredFactory extends AbstractBrightLightPoleColored
    implements ICsmPostTopFixture {

  private final AxisAlignedBB boundingBox;
  private final int brightLightXOffset;

  public BlockBrightLightPoleColoredFactory(String registryName, AxisAlignedBB boundingBox,
      int brightLightXOffset) {
    super(registryName);
    this.boundingBox = boundingBox;
    this.brightLightXOffset = brightLightXOffset;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return boundingBox;
  }

  @Override
  public int getBrightLightXOffset() {
    return brightLightXOffset;
  }
}

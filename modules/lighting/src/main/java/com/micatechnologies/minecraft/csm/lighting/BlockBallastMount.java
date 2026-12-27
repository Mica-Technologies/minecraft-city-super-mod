package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A mount whose ballast hangs below its own block. The outline shows all of it, but it collides
 * only from the bottom of its block up: a collision box reaching below makes it needlessly hard to
 * place a fixture in the block under it.
 *
 * @since 2026.12
 */
public class BlockBallastMount extends BlockRotatableNSEWFactory {

  public BlockBallastMount(String registryName, CsmBlockSettings settings) {
    super(registryName, settings);
  }

  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    AxisAlignedBB bb = getBoundingBox(state, source, pos);
    return new AxisAlignedBB(bb.minX, Math.max(0.0, bb.minY), bb.minZ, bb.maxX, bb.maxY, bb.maxZ);
  }
}

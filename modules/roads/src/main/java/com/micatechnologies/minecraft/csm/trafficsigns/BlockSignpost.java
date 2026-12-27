package com.micatechnologies.minecraft.csm.trafficsigns;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.jetbrains.annotations.NotNull;

/** A bare sign post, or the mount on one: the post's box, reaching down onto a slab below. */
public class BlockSignpost extends AbstractBlockSign {

  private static final AxisAlignedBB BOX =
      new AxisAlignedBB(0.406250, 0.000000, 0.031250, 0.593750, 1.000000, 0.218750);
  private static final AxisAlignedBB BOX_ON_SLAB =
      new AxisAlignedBB(0.406250, -0.500000, 0.031250, 0.593750, 1.000000, 0.218750);

  public BlockSignpost(String registryName) {
    super(registryName);
  }

  @Override
  public @NotNull AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return getBlockBelowIsSlab(source, pos) ? BOX_ON_SLAB : BOX;
  }
}

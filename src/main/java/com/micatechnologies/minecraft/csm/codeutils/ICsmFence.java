package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A CSM fence, railing or anything else a fence runs a panel up to: every fence in the mod joins
 * every other one, vanilla's fences, fence gates, walls and solid faces through one rule,
 * {@link CsmFenceJoins}. A block says it is one of these so the others (and vanilla's fences and
 * walls, through {@link CsmFenceJoins#canBeConnectedTo}) know to join it.
 *
 * @since 2026.12
 */
public interface ICsmFence {

  /**
   * Whether a fence beside this block runs a panel to it.
   *
   * @param world the world
   * @param pos   this block's position
   * @param state this block's state
   * @param side  the side of this block the fence is on
   *
   * @return true to be joined (the default)
   */
  default boolean acceptsFenceJoin(IBlockAccess world, BlockPos pos, IBlockState state,
      EnumFacing side) {
    return true;
  }

  /**
   * The fences this one stacks with: a block of the same group above or below is the same fence
   * going on up, so a post runs through and the top rail is only on the top course. Blocks that
   * look alike (Building's chain-link, Venues' court fence) share a group.
   *
   * @return the group, or null if it does not stack
   */
  @Nullable
  default String getFenceStackGroup() {
    return null;
  }
}

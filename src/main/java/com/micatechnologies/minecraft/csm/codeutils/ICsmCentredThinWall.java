package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A block that stands as a thin wall on its cell's centre plane, as a glass pane does: glazing
 * panes, centred windows, office partitions.
 *
 * <p>A Building Materials door hung between two of these draws its leaf on the same centre plane,
 * in line with them, rather than at the edge of its cell as a door in a solid wall hangs
 * ({@code DOORS.md}, "Centred in a thin wall"). Vanilla's glass panes and iron bars count without
 * this interface; this is how a CSM block in any module says it is one.</p>
 *
 * <p>The answer is read while a chunk is being built and while a door works out its boxes, so it
 * must be cheap and must not read the block's own actual state: look at the stored state only.</p>
 *
 * @since 2026.12
 */
public interface ICsmCentredThinWall {

  /**
   * Whether the block at {@code pos} stands on its cell's centre plane. A class whose blocks may
   * stand elsewhere (a window set flush with the wall's face) answers for each state.
   *
   * @param state the block's stored state
   * @param world the world
   * @param pos   where it is
   *
   * @return whether it is a centred thin wall
   */
  default boolean isCentredThinWall(IBlockState state, IBlockAccess world, BlockPos pos) {
    return true;
  }
}

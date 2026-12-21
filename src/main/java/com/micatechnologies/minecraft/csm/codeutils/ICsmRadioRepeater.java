package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A block that is a two-way radio repeater: it carries the handheld radios' repeater channels
 * across its range, linked to every other repeater in the dimension. See
 * {@link CsmRadioRepeaters}, which a repeater block keeps itself in.
 *
 * @since 2026.12
 */
public interface ICsmRadioRepeater {

  /**
   * How far the repeater reaches, in blocks.
   *
   * @param world the world it stands in
   * @param pos   where it stands
   *
   * @return its range
   */
  int getRepeaterRange(World world, BlockPos pos);

  /**
   * Puts the repeater at a position in {@link CsmRadioRepeaters}, at its range. Call from the
   * block's {@code onBlockAdded} and {@code onBlockActivated}. A position taken off the air
   * ({@link CsmRadioRepeaters#setOffAir}) is refused.
   *
   * @return whether it is in the list now
   */
  default boolean registerRepeater(World world, BlockPos pos) {
    return CsmRadioRepeaters.put(world, pos, getRepeaterRange(world, pos));
  }
}

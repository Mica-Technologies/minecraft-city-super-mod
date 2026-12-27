package com.micatechnologies.minecraft.csm.furniture.residential;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/**
 * A dining table: one block of table, 0.75 m high, that joins on all four sides into a table of
 * any rectangle. {@link #NORTH}, {@link #EAST}, {@link #SOUTH} and {@link #WEST} say whether the
 * same block is on that side, in world directions; the multipart blockstate draws the top
 * always, an apron only on an open side, and a leg only at a corner whose two sides are both
 * open, so blocks placed 2 x 3 are one table with four legs. A table does not face anywhere,
 * and nothing is stored in metadata.
 *
 * @since 2026.9
 */
public class BlockDiningTable extends BlockFourWayJoined {

  /**
   * Constructs a dining table.
   *
   * @param registryName its registry name
   */
  public BlockDiningTable(String registryName) {
    super(registryName, Material.WOOD, SoundType.WOOD, "axe", 0, 1.5F, 3.0F, 12);
  }
}

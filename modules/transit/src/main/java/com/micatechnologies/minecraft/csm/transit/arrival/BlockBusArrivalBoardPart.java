package com.micatechnologies.minecraft.csm.transit.arrival;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockUnitTowardPart;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.EnumFacing;

/**
 * An invisible cell of an arrival board or info totem ({@link BlockBusArrivalBoard}),
 * {@code bus_arrival_board_part}, in Transit's hidden tab. (The pattern of the venue unit's part,
 * which this module may not name.)
 *
 * <p>Its metadata is the {@link EnumFacing} index of the step towards its master, which the master
 * writes when it fills its cells, so a part finds the master in a few lookups. Everything else
 * comes from the master: this cell's box, the whole board's outline, the board's item when picked,
 * a click (the editor), and the board itself when broken. It draws nothing.</p>
 *
 * @since 2026.11
 */
public class BlockBusArrivalBoardPart extends AbstractBlockUnitTowardPart {

  /** The one registry name every part shares. */
  public static final String REGISTRY_NAME = "bus_arrival_board_part";

  /** Constructs the part block. */
  public BlockBusArrivalBoardPart() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 2F, 6F, BlockBusArrivalBoard.class);
  }

  /**
   * {@link #REGISTRY_NAME}, spelled out: the source-reading tools find a block's registry name
   * from a literal returned here.
   */
  @Override
  public String getBlockRegistryName() {
    return "bus_arrival_board_part";
  }
}

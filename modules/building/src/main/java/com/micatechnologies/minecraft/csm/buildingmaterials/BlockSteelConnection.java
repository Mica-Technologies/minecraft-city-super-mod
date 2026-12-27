package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;

/**
 * A bolted connection: a gusset plate on the column flange, with its bolt group.
 *
 * <p>The plate sits just outside the flange rather than in it, so no two surfaces share
 * a plane.</p>
 *
 * <p>Shipped in two finishes, which differ only in their texture: red oxide shop primer, and
 * galvanized.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class BlockSteelConnection extends BlockFramingSpan {

  /**
   * Constructs a {@link BlockSteelConnection}.
   *
   * @param registryName its registry name
   * @param settings     its material and box
   *
   * @since 1.0
   */
  public BlockSteelConnection(String registryName, CsmBlockSettings settings) {
    super(registryName, settings);
  }
}

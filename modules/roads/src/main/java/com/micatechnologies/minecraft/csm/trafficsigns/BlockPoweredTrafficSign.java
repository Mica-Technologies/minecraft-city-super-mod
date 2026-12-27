package com.micatechnologies.minecraft.csm.trafficsigns;

/**
 * A concrete, parameterized redstone-powered two-state traffic sign block. Mirrors
 * {@link BlockTrafficSign} but for {@link AbstractBlockPoweredSign}: the on/off face swap is
 * expressed entirely in the blockstate JSON, so a single class covers every powered sign and
 * instances differ only by their registry name.
 */
public class BlockPoweredTrafficSign extends AbstractBlockPoweredSign {

  public BlockPoweredTrafficSign(String registryName) {
    super(registryName);
  }
}

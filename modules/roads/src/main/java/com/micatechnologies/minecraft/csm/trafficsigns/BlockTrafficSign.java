package com.micatechnologies.minecraft.csm.trafficsigns;

/**
 * A concrete, parameterized traffic sign block. Replaces the hundreds of single-method subclasses
 * that previously only overrode {@link #getBlockRegistryName()}.
 */
public class BlockTrafficSign extends AbstractBlockSign {

  public BlockTrafficSign(String registryName) {
    super(registryName);
  }
}

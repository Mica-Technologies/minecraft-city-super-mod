package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalTickableRequester;
import net.minecraft.block.material.Material;
import net.minecraft.tileentity.TileEntity;

public abstract class AbstractBlockTrafficSignalTickableRequester
    extends AbstractBlockTrafficSignalRequester {

  public AbstractBlockTrafficSignalTickableRequester(String registryName, Material material) {
    super(registryName, material);
  }

  /**
   * Gets the tile entity class for the block.
   *
   * @return the tile entity class for the block
   *
   * @since 1.0
   */
  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityTrafficSignalTickableRequester.class;
  }

  /**
   * Gets the tile entity name for the block.
   *
   * @return the tile entity name for the block
   *
   * @since 1.0
   */
  @Override
  public String getTileEntityName() {
    return "tileentitytrafficsignaltickablerequester";
  }
}

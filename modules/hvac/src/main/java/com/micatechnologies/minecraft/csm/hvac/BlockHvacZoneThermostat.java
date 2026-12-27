package com.micatechnologies.minecraft.csm.hvac;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * The HVAC zone thermostat. Links to a primary thermostat and manages its own set of vent relays
 * for independent temperature control in a separate room or zone.
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class BlockHvacZoneThermostat extends AbstractBlockHvacThermostat {

  public BlockHvacZoneThermostat() {
    super(7);
  }

  @Override
  public String getBlockRegistryName() {
    return "hvac_zone_thermostat";
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityHvacZoneThermostat.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityhvaczonethermostat";
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityHvacZoneThermostat();
  }
}

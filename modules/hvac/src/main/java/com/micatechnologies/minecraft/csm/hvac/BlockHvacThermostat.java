package com.micatechnologies.minecraft.csm.hvac;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * The primary HVAC thermostat: the central controller for linked heaters, coolers, vents, and zone
 * thermostats.
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class BlockHvacThermostat extends AbstractBlockHvacThermostat {

  public BlockHvacThermostat() {
    super(6);
  }

  @Override
  public String getBlockRegistryName() {
    return "hvac_thermostat";
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityHvacThermostat.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityhvacthermostat";
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityHvacThermostat();
  }
}

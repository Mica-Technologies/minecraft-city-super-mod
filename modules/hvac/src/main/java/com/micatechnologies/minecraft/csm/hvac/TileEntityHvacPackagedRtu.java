package com.micatechnologies.minecraft.csm.hvac;

/**
 * A large packaged rooftop unit's master cell ({@link BlockHvacPackagedRtu}): a combination unit
 * of 3,000 /s, two and a half rooftop units, delivered only through vents, which may be up to 100
 * blocks away.
 *
 * @author Mica Technologies
 * @since 2026.11
 */
public class TileEntityHvacPackagedRtu extends TileEntityHvacComboUnit {

  @Override
  public float getHeatCapacity() {
    return BlockHvacPackagedRtu.CAPACITY;
  }

  @Override
  public boolean isDuctedOnly() {
    return true;
  }

  @Override
  public int getMaxVentLinkDistance() {
    return 100;
  }
}

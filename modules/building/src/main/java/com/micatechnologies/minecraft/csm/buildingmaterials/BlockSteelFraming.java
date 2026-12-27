package com.micatechnologies.minecraft.csm.buildingmaterials;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/**
 * A light-gauge steel framing member: galvanised sections in galvanised track.
 *
 * <p>Exists so the members share one set of material properties rather than repeating them. It
 * decides nothing about what joins what — framing joins framing, wood included, which is what the
 * photograph this family was built from actually shows.</p>
 *
 * @version 1.0
 * @see ICsmFramingMember
 * @since 2026.9
 */
public class BlockSteelFraming extends BlockFramingWall {

  /**
   * Constructs a {@link BlockSteelFraming}.
   *
   * @param registryName its registry name
   * @param member       what part of a wall it is
   *
   * @since 1.0
   */
  public BlockSteelFraming(String registryName, FramingMember member) {
    super(registryName, Material.IRON, SoundType.METAL, "pickaxe", 1, 1.5F, 8F, member);
  }
}

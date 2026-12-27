package com.micatechnologies.minecraft.csm.healthcare;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockUnitTowardPart;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.EnumFacing;

/**
 * An invisible cell of a {@link BlockHealthcareUnit} ({@code healthcare_unit_part}, hidden).
 *
 * <p>Its metadata is the {@link EnumFacing} index (D 0, U 1, N 2, S 3, W 4, E 5) of the step
 * towards its master; the master writes it when it fills its footprint. Everything else comes
 * from the master: this cell's share of the unit's boxes for collision, the whole unit's outline,
 * the unit's item when picked, and the unit itself when broken. The master draws the whole unit,
 * so this draws nothing.</p>
 *
 * @since 2026.10
 */
public class BlockHealthcareUnitPart extends AbstractBlockUnitTowardPart {

  /** The one registry name every part shares. */
  public static final String REGISTRY_NAME = "healthcare_unit_part";

  /** Constructs the part block. */
  public BlockHealthcareUnitPart() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 0, 2F, 4F, BlockHealthcareUnit.class);
  }

  /**
   * {@link #REGISTRY_NAME}, spelled out: the source-reading tools find a block's registry name
   * from a literal returned here.
   */
  @Override
  public String getBlockRegistryName() {
    return "healthcare_unit_part";
  }
}

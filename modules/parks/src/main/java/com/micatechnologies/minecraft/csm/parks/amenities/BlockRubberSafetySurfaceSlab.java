package com.micatechnologies.minecraft.csm.parks.amenities;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockSlab;
import com.micatechnologies.minecraft.csm.codeutils.CsmPending;

/**
 * A slab of the full-block rubber safety surface ({@link BlockRubberSafetySurface}, #365), for the
 * edge of a play area or a step down to the path, one per colour
 * ({@code ground_rubber_safety_<colour>_slab}). Top and bottom halves place as any slab does, and
 * two make {@code <name>_double}, which {@link AbstractBlockSlab} creates.
 *
 * @since 2026.11
 */
public class BlockRubberSafetySurfaceSlab extends AbstractBlockSlab {

  private static final CsmPending<String> NAME = new CsmPending<>();

  private final String registryName;

  /**
   * Constructs one colour of the slab.
   *
   * @param registryName {@code ground_rubber_safety_<colour>_slab}
   */
  public BlockRubberSafetySurfaceSlab(String registryName) {
    super(BlockRubberSafetySurface.MATERIAL,
        NAME.stash(registryName, BlockRubberSafetySurface.SOUND), null, 0,
        BlockRubberSafetySurface.HARDNESS, BlockRubberSafetySurface.RESISTANCE, 0F, 255);
    this.registryName = registryName;
    NAME.clear();
  }

  @Override
  public String getBlockRegistryName() {
    return NAME.resolve(registryName);
  }
}

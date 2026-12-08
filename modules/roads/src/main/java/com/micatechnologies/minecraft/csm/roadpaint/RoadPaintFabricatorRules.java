package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import com.micatechnologies.minecraft.csm.materials.CsmParts;
import com.micatechnologies.minecraft.csm.materials.FabricatorIngredient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;

/**
 * Prices the Road Markings tab in the Fabricator. Road paint is retroreflective marking, the same
 * material the parking stall paint is priced in: one sheet of reflective sheeting a cell.
 *
 * @version 1.0
 * @since 2026.12
 */
public final class RoadPaintFabricatorRules {

  /** The tab this rule prices. */
  public static final String TAB_ID = "tabroadmarkings";

  private RoadPaintFabricatorRules() {
  }

  /**
   * Prices a block on the Road Markings tab.
   *
   * @param block        the block
   * @param registryName its registry name
   *
   * @return its cost, or {@code null} for the generic cost
   */
  @Nullable
  public static List<FabricatorIngredient> price(Block block, String registryName) {
    if (block instanceof AbstractBlockRoadMarking) {
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.REFLECTIVE_SHEETING, 1));
    }
    return null;
  }
}

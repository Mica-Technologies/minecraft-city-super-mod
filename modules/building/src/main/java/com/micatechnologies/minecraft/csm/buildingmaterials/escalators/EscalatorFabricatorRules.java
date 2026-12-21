package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import com.micatechnologies.minecraft.csm.materials.CsmParts;
import com.micatechnologies.minecraft.csm.materials.FabricatorIngredient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;

/**
 * Fabricator costs for the Escalators &amp; Walkways tab. Its one fabricable block is the Escalator
 * Module, a run's cost a cell: a truss section in sheet metal with its fixings and a share of the
 * drive's wiring. A one-person escalator rising four blocks is 12 to 18 modules.
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorFabricatorRules {

  public static final String TAB_ID = "tabescalators";

  private EscalatorFabricatorRules() {
  }

  @Nullable
  public static List<FabricatorIngredient> price(Block block, String registryName) {
    if (BlockEscalatorModule.REGISTRY_NAME.equals(registryName)) {
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 2),
          FabricatorIngredient.part(CsmParts.FASTENER_KIT, 1),
          FabricatorIngredient.part(CsmParts.WIRING_HARNESS, 1));
    }
    return null;
  }
}

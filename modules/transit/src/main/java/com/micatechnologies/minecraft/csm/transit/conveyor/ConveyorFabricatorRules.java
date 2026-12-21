package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import com.micatechnologies.minecraft.csm.materials.CsmParts;
import com.micatechnologies.minecraft.csm.materials.FabricatorIngredient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;

/**
 * What the Fabricator charges for the Baggage &amp; Conveyors tab.
 *
 * <p>A belt is sheet metal for its frame and fixings, with leather for the belt itself; a wide
 * piece is two of each. A routing piece (merge, splitter, diverter) adds a control board, the
 * screening machine an optical sensor, a board and a second sheet for its tunnel. A lift or an
 * incline is a belt and a pole section's worth of frame. The carousels and feed heads are two
 * sheets and a board. A warning device is an LED module or a sounder driver with its board, the
 * combined unit both. Gravity rollers and the drop chute have no belt: sheet metal and fixings.
 * An accumulation zone is a belt with an optical sensor, as is the photo-eye with its board; an
 * emergency stop is a sheet and a board. The animated diverters and the transfer are two sheets,
 * the belt and a control board; the tag printer and reader a belt with an optical sensor and a
 * board; the status panel an LED module and a board. A bag is leather and a fastener kit, the box and the
 * tote bin paper.</p>
 *
 * @since 2026.12
 */
public final class ConveyorFabricatorRules {

  /** The Baggage &amp; Conveyors tab. */
  public static final String TAB_ID = "tabtransitconveyors";

  private ConveyorFabricatorRules() {
  }

  /**
   * Prices a block in the Baggage &amp; Conveyors tab.
   *
   * @param block        the block
   * @param registryName its registry name
   *
   * @return the cost, or null for the generic cost
   */
  @Nullable
  public static List<FabricatorIngredient> price(Block block, String registryName) {
    if (block instanceof BlockConveyorWarning) {
      BlockConveyorWarning.Kind kind = ((BlockConveyorWarning) block).getKind();
      if (kind == BlockConveyorWarning.Kind.BEACON) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.LED_MODULE, 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      }
      if (kind == BlockConveyorWarning.Kind.BUZZER) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SOUNDER_DRIVER, 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      }
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.LED_MODULE, 1),
          FabricatorIngredient.part(CsmParts.SOUNDER_DRIVER, 1),
          FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
    }
    if (block instanceof BlockConveyorPhotoEye) {
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.OPTICAL_SENSOR, 1),
          FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
    }
    if (block instanceof BlockConveyorStatusPanel) {
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.LED_MODULE, 1),
          FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
    }
    if (block instanceof BlockConveyorEStop) {
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 1),
          FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
    }
    if (block instanceof BlockBagProp) {
      if (registryName.contains("box") || registryName.contains("tote")) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.any("minecraft:paper", 3));
      }
      return CsmFabricatorCosts.cost(FabricatorIngredient.any("minecraft:leather", 2),
          FabricatorIngredient.part(CsmParts.FASTENER_KIT, 1));
    }
    if (block instanceof BlockConveyor) {
      ConveyorType type = ((BlockConveyor) block).getType();
      int n = type.isWide() ? 2 : 1;
      if (type == ConveyorType.SCREENING) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 3),
            FabricatorIngredient.part(CsmParts.OPTICAL_SENSOR, 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1),
            FabricatorIngredient.any("minecraft:leather", 1));
      }
      if (type == ConveyorType.FEED) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 2),
            FabricatorIngredient.any("minecraft:leather", 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      }
      if (type.isGate()) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 2),
            FabricatorIngredient.any("minecraft:leather", 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      }
      if (type == ConveyorType.TAG_PRINTER || type == ConveyorType.TAG_READER) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 1),
            FabricatorIngredient.any("minecraft:leather", 1),
            FabricatorIngredient.part(CsmParts.OPTICAL_SENSOR, 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      }
      if (type.isRouter() || type == ConveyorType.MERGE) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 1),
            FabricatorIngredient.any("minecraft:leather", 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      }
      if (type.isUnpowered()) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 2),
            FabricatorIngredient.part(CsmParts.FASTENER_KIT, 1));
      }
      if (type == ConveyorType.ACCUMULATION) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 1),
            FabricatorIngredient.any("minecraft:leather", 1),
            FabricatorIngredient.part(CsmParts.OPTICAL_SENSOR, 1));
      }
      if (type.ramp || type.isLift()) {
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, n),
            FabricatorIngredient.any("minecraft:leather", n),
            FabricatorIngredient.part(CsmParts.POLE_SECTION, 1));
      }
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, n),
          FabricatorIngredient.any("minecraft:leather", n),
          FabricatorIngredient.part(CsmParts.FASTENER_KIT, 1));
    }
    if (registryName.startsWith("conveyor_")) {
      // the carousels
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 2),
          FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
    }
    return null;
  }
}

package com.micatechnologies.minecraft.csm.powergrid;

import com.micatechnologies.minecraft.csm.materials.CsmFabricatorCosts;
import com.micatechnologies.minecraft.csm.materials.CsmParts;
import com.micatechnologies.minecraft.csm.materials.FabricatorIngredient;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;

/**
 * What the Fabricator charges for the Utilities tab, by registry name.
 *
 * <p>Meters and panels are an enclosure shell with what is inside it: a control board for a
 * meter that counts electronically, glass for the analog meter's cover, a wiring harness for
 * anything that carries a building's supply. Gas and water fittings are iron pipe and a fastener
 * kit, a label a sign blank. The water system is steel by the plate: a tank (one item for the
 * whole bowl, or one layer of a ground tank) is sheet metal and fasteners by its size, a tower
 * leg or riser a pole section, the bracing, pipe and fittings iron, a pump iron and a wiring
 * harness, anything that measures or controls a control board. Sewer and stormwater pieces are
 * concrete by their size (a pipe or a frame adds iron), the hatches and the sidewalk doors sheet
 * metal (a door a sheet a cell), the lift station's panel and generator what is in them, riprap
 * cobblestone. The gas yard is iron pipe
 * and fittings (a regulator adds its sheet metal diaphragm case, the meter a control board), the
 * line heater and odorant tank sheet metal vessels with their controls, a sign a sign blank; the
 * telecom cabinets are enclosure shells with what is in them, the monopole a pole section a
 * section, its array, the small cell and the GPS antenna the radios and boards they carry.
 * Anything this does not know takes the generic cost.</p>
 *
 * <p>Mirrored in {@code dev-env-utils/scripts/audit_fabricator_costs.py}.</p>
 *
 * @since 2026.9
 */
public final class UtilitiesFabricatorRules {

  /** The Utilities tab, priced by {@link #price}. */
  public static final String TAB_ID = "tabutilities";

  private static final String MC_IRON_INGOT = "minecraft:iron_ingot";
  private static final String MC_GLASS_PANE = "minecraft:glass_pane";
  private static final String MC_COBBLESTONE = "minecraft:cobblestone";

  private static FabricatorIngredient sheet(int n) {
    return FabricatorIngredient.part(CsmParts.SHEET_METAL, n);
  }

  private static FabricatorIngredient iron(int n) {
    return FabricatorIngredient.any(MC_IRON_INGOT, n);
  }

  private static FabricatorIngredient part(String id, int n) {
    return FabricatorIngredient.part(id, n);
  }

  private UtilitiesFabricatorRules() {
  }

  /**
   * Prices a block in the Utilities tab.
   *
   * @param block        the block
   * @param registryName its registry name
   *
   * @return the cost, or null for the generic cost
   */
  @Nullable
  public static List<FabricatorIngredient> price(Block block, String registryName) {
    if (registryName.startsWith("utility_label_")) {
      return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SIGN_BLANK, 1));
    }
    switch (registryName) {
      case "electric_meter_digital":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.ENCLOSURE_SHELL, 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1));
      case "electric_meter_analog":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.ENCLOSURE_SHELL, 1),
            FabricatorIngredient.any(MC_GLASS_PANE, 1));
      case "electric_meter_bank":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.ENCLOSURE_SHELL, 1),
            FabricatorIngredient.part(CsmParts.CONTROL_BOARD, 1),
            FabricatorIngredient.part(CsmParts.WIRING_HARNESS, 1));
      case "electric_meter_socket":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 1),
            FabricatorIngredient.part(CsmParts.WIRING_HARNESS, 1));
      case "service_disconnect":
      case "main_panel":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.ENCLOSURE_SHELL, 1),
            FabricatorIngredient.part(CsmParts.WIRING_HARNESS, 1));
      case "electric_switchboard":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.ENCLOSURE_SHELL, 2),
            FabricatorIngredient.part(CsmParts.WIRING_HARNESS, 2));
      case "gas_meter":
      case "gas_meter_bank":
        return CsmFabricatorCosts.cost(FabricatorIngredient.part(CsmParts.SHEET_METAL, 1),
            FabricatorIngredient.any(MC_IRON_INGOT, 2));
      case "water_meter_setter":
        return CsmFabricatorCosts.cost(FabricatorIngredient.any(MC_IRON_INGOT, 2),
            FabricatorIngredient.part(CsmParts.FASTENER_KIT, 1));
      default:
        return water(registryName);
    }
  }

  /** The water system: the tower, the tanks, the pump station and its fittings. */
  @Nullable
  private static List<FabricatorIngredient> water(String registryName) {
    switch (registryName) {
      case "water_tower_leg":
      case "water_tower_riser":
        return CsmFabricatorCosts.cost(part(CsmParts.POLE_SECTION, 1));
      case "water_tower_brace":
      case "water_tower_strut":
      case "caged_ladder":
      case "water_pipe":
      case "water_pipe_support":
        return CsmFabricatorCosts.cost(iron(1));
      case "water_tower_pedestal":
        return CsmFabricatorCosts.cost(sheet(2));
      case "water_tower_bowl_small":
      case "water_tower_spheroid_small":
        return CsmFabricatorCosts.cost(sheet(8), part(CsmParts.FASTENER_KIT, 2));
      case "water_tower_bowl_medium":
      case "water_tower_spheroid_medium":
        return CsmFabricatorCosts.cost(sheet(16), part(CsmParts.FASTENER_KIT, 4));
      case "ground_tank_small":
        return CsmFabricatorCosts.cost(sheet(6), part(CsmParts.CONCRETE_MIX, 1));
      case "ground_tank_large":
        return CsmFabricatorCosts.cost(sheet(12), part(CsmParts.CONCRETE_MIX, 2));
      case "water_gate_valve":
      case "water_butterfly_valve":
      case "water_check_valve":
        return CsmFabricatorCosts.cost(iron(2), part(CsmParts.FASTENER_KIT, 1));
      case "water_air_release_valve":
        return CsmFabricatorCosts.cost(iron(1), part(CsmParts.FASTENER_KIT, 1));
      case "water_flow_meter":
        return CsmFabricatorCosts.cost(iron(1), part(CsmParts.CONTROL_BOARD, 1));
      case "pump_split_case":
        return CsmFabricatorCosts.cost(iron(4), part(CsmParts.WIRING_HARNESS, 1));
      case "pump_vertical_inline":
        return CsmFabricatorCosts.cost(iron(3), part(CsmParts.WIRING_HARNESS, 1));
      case "water_hydropneumatic_tank":
        return CsmFabricatorCosts.cost(sheet(3));
      case "pump_control_panel":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 2),
            part(CsmParts.CONTROL_BOARD, 1), part(CsmParts.WIRING_HARNESS, 1));
      case "air_release_enclosure":
        return CsmFabricatorCosts.cost(sheet(1), iron(1));
      case "air_release_vault":
        return CsmFabricatorCosts.cost(part(CsmParts.CONCRETE_MIX, 2), iron(1));
      case "backflow_enclosure":
        return CsmFabricatorCosts.cost(sheet(2));
      case "chemical_feed_skid":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 1),
            part(CsmParts.CONTROL_BOARD, 1), sheet(1));
      case "chlorine_cylinder_scale":
        return CsmFabricatorCosts.cost(iron(4), part(CsmParts.CONTROL_BOARD, 1));
      default:
        return sewer(registryName);
    }
  }

  /** Sewer and stormwater: the lift station, the precast pieces and riprap. */
  @Nullable
  private static List<FabricatorIngredient> sewer(String registryName) {
    if (registryName.startsWith("sidewalk_door_")) {
      // A sheet a cell, as the access hatch's leaves; the size ends the name, as in "_3x4"
      String size = registryName.substring(registryName.lastIndexOf('_') + 1);
      int cells = (size.charAt(0) - '0') * (size.charAt(2) - '0');
      return CsmFabricatorCosts.cost(sheet(cells), part(CsmParts.FASTENER_KIT, 1));
    }
    switch (registryName) {
      case "wet_well_hatch":
      case "valve_vault_hatch":
        return CsmFabricatorCosts.cost(sheet(2), part(CsmParts.FASTENER_KIT, 1));
      case "lift_station_control_panel":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 1),
            part(CsmParts.CONTROL_BOARD, 1), part(CsmParts.WIRING_HARNESS, 1));
      case "lift_station_generator":
        return CsmFabricatorCosts.cost(iron(4), sheet(2), part(CsmParts.WIRING_HARNESS, 2));
      case "curb_inlet":
        return CsmFabricatorCosts.cost(part(CsmParts.CONCRETE_MIX, 2), iron(1));
      case "outfall_headwall":
      case "outfall_wingwall":
      case "emergency_spillway":
      case "manhole_riser":
      case "manhole_riser_cutaway":
        return CsmFabricatorCosts.cost(part(CsmParts.CONCRETE_MIX, 2));
      case "outfall_headwall_pipe":
        return CsmFabricatorCosts.cost(part(CsmParts.CONCRETE_MIX, 3));
      case "outfall_headwall_flap_gate":
        return CsmFabricatorCosts.cost(part(CsmParts.CONCRETE_MIX, 3), iron(2));
      case "outlet_riser":
      case "manhole_cone":
      case "manhole_cone_cutaway":
        return CsmFabricatorCosts.cost(part(CsmParts.CONCRETE_MIX, 2), iron(1));
      case "riprap":
        return CsmFabricatorCosts.cost(FabricatorIngredient.any(MC_COBBLESTONE, 2));
      default:
        return gasAndTelecom(registryName);
    }
  }

  /** The gas yard and telecom: pipe and fittings, the vessels, signs, cabinets and towers. */
  @Nullable
  private static List<FabricatorIngredient> gasAndTelecom(String registryName) {
    if (registryName.startsWith("gas_sign_") || "cell_site_sign".equals(registryName)) {
      return CsmFabricatorCosts.cost(part(CsmParts.SIGN_BLANK, 1));
    }
    switch (registryName) {
      case "gas_pipe":
      case "gas_vent_stack":
      case "ice_bridge_stanchion":
        return CsmFabricatorCosts.cost(iron(1));
      case "gas_ball_valve":
        return CsmFabricatorCosts.cost(iron(2), part(CsmParts.FASTENER_KIT, 1));
      case "gas_pressure_regulator":
        return CsmFabricatorCosts.cost(iron(2), sheet(1), part(CsmParts.FASTENER_KIT, 1));
      case "gas_turbine_meter":
        return CsmFabricatorCosts.cost(iron(1), part(CsmParts.CONTROL_BOARD, 1));
      case "gas_station_skid":
      case "ice_bridge":
        return CsmFabricatorCosts.cost(sheet(1), iron(1));
      case "gas_line_heater":
        return CsmFabricatorCosts.cost(sheet(4), iron(2), part(CsmParts.CONTROL_BOARD, 1));
      case "gas_odorant_tank":
        return CsmFabricatorCosts.cost(sheet(3), part(CsmParts.CONTROL_BOARD, 1));
      case "fiber_distribution_cabinet":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 2),
            part(CsmParts.FASTENER_KIT, 1), part(CsmParts.CONCRETE_MIX, 1));
      case "cell_equipment_cabinet":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 2),
            part(CsmParts.CONTROL_BOARD, 1), part(CsmParts.WIRING_HARNESS, 1));
      case "cell_battery_cabinet":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 2),
            part(CsmParts.WIRING_HARNESS, 1));
      case "gps_antenna":
        return CsmFabricatorCosts.cost(part(CsmParts.CONTROL_BOARD, 1));
      case "monopole_section":
        return CsmFabricatorCosts.cost(part(CsmParts.POLE_SECTION, 1));
      case "monopole_antenna_array":
        return CsmFabricatorCosts.cost(sheet(2), part(CsmParts.CONTROL_BOARD, 2),
            part(CsmParts.WIRING_HARNESS, 1));
      case "monopole_antenna_array_large":
        return CsmFabricatorCosts.cost(sheet(4), part(CsmParts.CONTROL_BOARD, 3),
            part(CsmParts.WIRING_HARNESS, 2));
      case "monopole_antenna_array_xl":
        return CsmFabricatorCosts.cost(sheet(6), part(CsmParts.CONTROL_BOARD, 4),
            part(CsmParts.WIRING_HARNESS, 3), part(CsmParts.POLE_SECTION, 1));
      case "small_cell_antenna":
        return CsmFabricatorCosts.cost(sheet(1), part(CsmParts.CONTROL_BOARD, 1));
      case "small_cell_radio":
        return CsmFabricatorCosts.cost(part(CsmParts.ENCLOSURE_SHELL, 1),
            part(CsmParts.CONTROL_BOARD, 1));
      default:
        return null;
    }
  }
}

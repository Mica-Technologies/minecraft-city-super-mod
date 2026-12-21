package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.BlockEscalatorModule;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.ItemEscalatorPlanner;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * Escalators and moving walkways, for malls, stations and airport concourses: the Escalator
 * Planner, which builds a whole run between two landings, and the Escalator Module a run is built
 * from in survival. The run's own cells are in the hidden tab ({@code CsmTabBuildingHidden}):
 * nobody places them by hand.
 *
 * @since 2026.12
 */
@CsmTab.Load(order = 43)
public class CsmTabEscalators extends CsmTab {

  @Override
  public boolean getTabHidden() {
    return false;
  }

  @Override
  public String getTabId() {
    return "tabescalators";
  }

  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock(BlockEscalatorModule.REGISTRY_NAME);
  }

  @Override
  public ItemStack getTabIconStack() {
    Item planner = CsmRegistry.getItem(ItemEscalatorPlanner.REGISTRY_NAME);
    return planner != null ? new ItemStack(planner) : super.getTabIconStack();
  }

  @Override
  public boolean getTabSearchable() {
    return false;
  }

  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    initTabItem(new ItemEscalatorPlanner());
    initTabBlock(new BlockEscalatorModule());
  }
}

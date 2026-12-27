package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.furniture.BlockBarbedWire;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for furniture and household blocks. (The produce crates moved to the Market &amp;
 * Store tab.)
 *
 * @version 1.0
 */
@CsmTab.Load(order = 12)
public class CsmTabFurniture extends CsmTab {

  /** A plain decorative piece. */
  private static final CsmBlockSettings DECOR =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F);

  @Override
  public String getTabId() {
    return "tabfurniture";
  }

  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("grandpiano");
  }

  @Override
  public boolean getTabSearchable() {
    return true;
  }

  @Override
  public boolean getTabHidden() {
    return false;
  }

  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    // Furniture & Household
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("coatrack",
        DECOR.box(4, 0, 4, 12, 29.44, 12))); // Coat Rack
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("csmjukebox",
        DECOR.box(0.6, 0, 3.2, 15.4, 24, 13.4))); // Jukebox
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("csmradiator",
        DECOR.box(0.8, 0, 12, 15.92, 10.8, 15.2))); // Radiator
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("grandpiano",
        DECOR.box(-4, 0, -8, 20.264, 30.5216, 25))); // Grand Piano
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("grandfatherclock",
        DECOR.box(3.6, 0, 9.4, 12.4, 34.7008, 15.8))); // Grandfather Clock
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("hottub",
        DECOR.box(-9.7, 0, -9.7, 25.7, 14.6, 25.7))); // Hot Tub
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("officechair",
        DECOR.box(2.8, 0, 2.8, 13.2, 16.8, 13.3))); // Office Chair
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("swingchair",
        DECOR.box(-14.1408, 0, -3.8624, 30.1408, 33, 19.8624))); // Swing Chair
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("tallwallmirror",
        DECOR.box(2, 1, 14.8, 14, 30.6, 16))); // Tall Wall Mirror

    // Kitchen & Dining
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("beerrack",
        DECOR.box(-8, 0, 9, 24, 32, 16))); // Beer Rack
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("beertap",
        DECOR.box(3.5, 0, 5, 12.5, 10.2, 10))); // Beer Tap
    initTabBlock(new BlockRotatableNSEWUDFactory("woodenbarrel", Material.WOOD, SoundType.WOOD, "axe", 0, 2F, 5F, 0F, 0, new AxisAlignedBB(0.200000, 0.000000, 0.000000, 0.800000, 0.800000, 1.000000), false, false, false, BlockRenderLayer.SOLID, false, false)); // Wooden Barrel
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("winerack",
        DECOR.box(0, 0, 8, 16, 16, 16))); // Wine Rack

    // Outdoor & Garden
    initTabBlock(BlockBarbedWire.class, fmlPreInitializationEvent); // Barbed Wire
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("birdhouse",
        DECOR.box(3.939088, 0, 3.8, 12.060912, 26.324272, 11.9))); // Birdhouse
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("doghouse",
        DECOR.box(0.303136, 0, 0.1, 15.696864, 17.648528, 15.9))); // Doghouse
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("waterpump",
        DECOR.box(3, 0, 3, 13, 20.11544, 16.71544))); // Water Pump

    // Miscellaneous
    initTabBlock(new BlockRotatableNSEWUDFactory("boardedwoodplanks",
        DECOR.box(-2.2, 1, 14.4, 18.2, 29.4, 16))); // Boarded Wood Planks
    initTabBlock(new BlockRotatableNSEWUDFactory("chains", DECOR.box(7, 0, 7, 9, 16, 9))); // Chains
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("restroomsignfemale",
        DECOR.box(5, 4, 15.4, 11, 13, 16))); // Restroom Sign (Female)
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("restroomsignmale",
        DECOR.box(5, 4, 15.4, 11, 13, 16))); // Restroom Sign (Male)
  }
}

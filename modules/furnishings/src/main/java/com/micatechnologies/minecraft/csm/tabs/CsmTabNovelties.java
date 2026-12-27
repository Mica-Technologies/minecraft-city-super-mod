package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.novelties.BlockHd;
import com.micatechnologies.minecraft.csm.novelties.BlockOldRecordPlayer;
import com.micatechnologies.minecraft.csm.novelties.BlockSoundNovelty;
import com.micatechnologies.minecraft.csm.novelties.BlockWaterDispenser;
import com.micatechnologies.minecraft.csm.novelties.BlockXylophone;
import com.micatechnologies.minecraft.csm.novelties.FurnishingsSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for novelty blocks.
 *
 * @version 1.0
 */
@CsmTab.Load(order = 5)
public class CsmTabNovelties extends CsmTab {

  /** A plain decorative piece. */
  private static final CsmBlockSettings DECOR =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F);
  /** A player statue: a full cube, so torches stand on it and signs hang on it. */
  private static final CsmBlockSettings STATUE =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F)
          .box(4, 0, 5.9, 12, 16, 10).fullCube();
  /** The clock radio. */
  private static final CsmBlockSettings RADIO =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F)
          .box(2.5, 0, 4, 13.5, 11, 12.5).layer(BlockRenderLayer.SOLID);

  @Override
  public String getTabId() {
    return "tabnovelties";
  }

  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("nutcracker");
  }

  @Override
  public boolean getTabSearchable() {
    return false;
  }

  @Override
  public boolean getTabHidden() {
    return false;
  }

  @Override
  public void initTabElements(FMLPreInitializationEvent fmlPreInitializationEvent) {
    // Seasonal / Holiday
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("barberpole",
        DECOR.box(5.4, 0, 9, 10.6, 15.95, 16))); // Barber Pole
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("cmastree",
        DECOR.box(-4.528, 0, -4.528, 20.528, 36, 20.528))); // Christmas Tree
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("cmaswreath",
        DECOR.box(1.952976, 0, 12.1, 14.142256, 14.579808, 16))); // Christmas Wreath
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("cookies",
        DECOR.box(5, 0, 5, 11, 1, 11))); // Cookies
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("pumpkins",
        DECOR.box(2.8104, 0, 3.21104, 13.848048, 6.121856, 13.048048))); // Pumpkins
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("scarecrow",
        DECOR.box(-4, 0, 5, 20, 27.8, 12.2))); // Scarecrow
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("snowman",
        DECOR.box(-0.939744, 0, 2, 16.939744, 27.2, 14))); // Snowman

    // Collectibles / Figurines
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("gardenflamingo",
        DECOR.box(6.55, 0, 3.452288, 9.45, 15.4, 13.208448))); // Garden Flamingo
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("nutcracker",
        DECOR.box(4.85, 0, 6.1, 11.15, 14.9, 9.8))); // Nutcracker

    // Decorative / Misc
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("coffeecup",
        DECOR.box(6.05, 0, 6.05, 9.95, 1.74, 9.95))); // Coffee Cup
    initTabBlock(BlockHd.class, fmlPreInitializationEvent); // Hand Dryer
    initTabBlock(BlockOldRecordPlayer.class, fmlPreInitializationEvent); // Old Record Player
    initTabBlock(new BlockSoundNovelty("sony_dream_machine", RADIO,
        FurnishingsSounds.SONY_DREAM_MACHINE_1980S)); // Sony Dream Machine
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("picnicbasket",
        DECOR.box(3.8, 0, 4.6, 12.2, 8.2, 11.2))); // Picnic Basket
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("pshawka97",
        STATUE)); // Player Statue HawkA97
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("pspapaginos",
        STATUE)); // Player Statue PapaGinos
    initTabBlock(new BlockRotatableNSEWUDFactory.Bystander("psthatcrazypandog",
        STATUE)); // Player Statue ThatCrazyPandog
    initTabBlock(BlockWaterDispenser.class, fmlPreInitializationEvent); // Water Dispenser
    initTabBlock(BlockXylophone.class, fmlPreInitializationEvent); // Xylophone
  }
}

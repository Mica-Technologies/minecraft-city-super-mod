package com.micatechnologies.minecraft.csm.tabs;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.CsmTab;
import com.micatechnologies.minecraft.csm.novelties.BlockArcadeMultiGame;
import com.micatechnologies.minecraft.csm.novelties.BlockSoundNovelty;
import com.micatechnologies.minecraft.csm.novelties.FurnishingsSounds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * The tab for games, toys, and entertainment blocks.
 *
 * @version 1.0
 */
@CsmTab.Load(order = 13)
public class CsmTabGaming extends CsmTab {

  /** A plain decorative piece. */
  private static final CsmBlockSettings DECOR =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F);
  /** The air hockey and ping pong tables. */
  private static final CsmBlockSettings TABLE =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F);
  /**
   * An arcade cabinet: one column, two blocks tall. The box must not reach into the block in
   * front, where the player stands to use it.
   */
  private static final CsmBlockSettings CABINET =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F)
          .light(1F, 0).box(0, 0, 0, 16, 32, 16).layer(BlockRenderLayer.SOLID);

  @Override
  public String getTabId() {
    return "tabgaming";
  }

  @Override
  public Block getTabIcon() {
    return CsmRegistry.getBlock("airhockeytable");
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
    // Arcade Cabinets
    initTabBlock(new BlockSoundNovelty("acasteroids", CABINET,
        FurnishingsSounds.ASTEROIDS_CABINET)); // AC Asteroids
    initTabBlock(new BlockSoundNovelty("acbattlezone", CABINET,
        FurnishingsSounds.BZ_CABINET)); // AC Battle Zone
    initTabBlock(new BlockSoundNovelty("accentipede", CABINET,
        FurnishingsSounds.CP_CABINET)); // AC Centipede
    initTabBlock(new BlockSoundNovelty("acgalaga", CABINET,
        FurnishingsSounds.GALAGA_CABINET)); // AC Galaga
    initTabBlock(new BlockSoundNovelty("acmiscmd", CABINET,
        FurnishingsSounds.MISCMD_CABINET)); // AC Missile Command
    initTabBlock(new BlockSoundNovelty("acpacman", CABINET,
        FurnishingsSounds.PACMAN_CABINET)); // AC PacMan
    initTabBlock(new BlockSoundNovelty("actempest", CABINET,
        FurnishingsSounds.TEMPEST_CABINET)); // AC Tempest

    // Playable Cabinets
    initTabBlock(BlockArcadeMultiGame.class,
        fmlPreInitializationEvent); // Multi-Game Arcade Cabinet

    // Game Tables
    initTabBlock(new BlockRotatableNSEWFactory.Bystander("airhockeytable",
        TABLE.box(-16, 0, -6, 32, 19, 22.01))); // Air Hockey Table
    initTabBlock(new BlockRotatableNSEWFactory.Bystander("billardtable",
        DECOR.box(-14, 0, -4, 30, 13, 20))); // Billiard Table
    initTabBlock(new BlockRotatableNSEWFactory.Bystander("pingpongtable",
        TABLE.box(-16, 0, -6, 32, 22, 22.01))); // Ping Pong Table

    // Games & Toys
    initTabBlock(new BlockRotatableNSEWFactory.Bystander("carddeck",
        DECOR.box(5, 0, 5, 13, 1, 13))); // Card Deck
    initTabBlock(new BlockRotatableNSEWFactory.Bystander("dartboard",
        DECOR.box(2.4, 2.9, 12.8, 13.6, 14.1, 16))); // Dart Board
  }
}

package com.micatechnologies.minecraft.csm.buildingmaterials;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A custom door's materials read from a tag, which a modified client can fill as it likes. */
class CustomDoorSettingsTest {

  @BeforeAll
  static void setUp() {
    Bootstrap.register();
  }

  private static CustomDoorSettings withFrame(Block block, int meta) {
    NBTTagCompound tag = new NBTTagCompound();
    CustomDoorSettings.DEFAULT.write(tag);
    NBTTagCompound door = tag.getCompoundTag(tag.getKeySet().iterator().next());
    door.setString("f", block.getRegistryName().toString());
    door.setByte("fm", (byte) meta);
    return CustomDoorSettings.read(tag);
  }

  @Test
  void metadataABlockNeverHasFallsBackToTheDefault() {
    for (Block block : new Block[]{Blocks.CAULDRON, Blocks.PLANKS, Blocks.STONE}) {
      assertEquals(CustomDoorSettings.DEFAULT.frame(), withFrame(block, 15).frame());
    }
  }

  @Test
  void everyStateOfABlockIsReadBack() {
    for (int meta = 0; meta < 16; meta++) {
      assertEquals(meta, Blocks.WOOL.getMetaFromState(withFrame(Blocks.WOOL, meta).frame()));
      assertEquals(Blocks.WOOL, withFrame(Blocks.WOOL, meta).frame().getBlock());
    }
  }
}

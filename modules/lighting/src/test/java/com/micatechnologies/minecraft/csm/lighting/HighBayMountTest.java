package com.micatechnologies.minecraft.csm.lighting;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.block.Block;
import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The slim high bay mounts do not suffocate a player who stands in their cell. */
class HighBayMountTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  @Test
  void mountsLeaveRoomInTheirCell() {
    for (Block block : new Block[]{new BlockHBM(), new BlockHBM2(), new BlockHighbayMount()}) {
      String name = String.valueOf(block.getRegistryName());
      assertFalse(block.getDefaultState().causesSuffocation(), name);
      assertFalse(block.getDefaultState().isBlockNormalCube(), name);
      assertTrue(block.isFullCube(block.getDefaultState()), name);
    }
  }
}

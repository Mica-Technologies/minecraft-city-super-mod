package com.micatechnologies.minecraft.csm.novelties;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The bar under a click is the one drawn there, whichever way the xylophone faces. */
class BlockXylophoneTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  @Test
  void barsFollowTheModelRound() {
    // The same bar, near the low end, as the model is turned.
    assertEquals(0, BlockXylophone.barAt(EnumFacing.NORTH, 0.05F, 0.5F));
    assertEquals(0, BlockXylophone.barAt(EnumFacing.SOUTH, 0.95F, 0.5F));
    assertEquals(0, BlockXylophone.barAt(EnumFacing.EAST, 0.5F, 0.05F));
    assertEquals(0, BlockXylophone.barAt(EnumFacing.WEST, 0.5F, 0.95F));
    assertEquals(5, BlockXylophone.barAt(EnumFacing.SOUTH, 0.0F, 0.5F));
    assertEquals(5, BlockXylophone.barAt(EnumFacing.WEST, 0.5F, 0.0F));
    assertEquals(5, BlockXylophone.barAt(EnumFacing.NORTH, 1.0F, 0.5F));
  }
}

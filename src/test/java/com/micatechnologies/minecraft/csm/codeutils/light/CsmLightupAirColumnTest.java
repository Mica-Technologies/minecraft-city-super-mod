package com.micatechnologies.minecraft.csm.codeutils.light;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The column a fixture lights below it: what turning it off may and may not take away. */
class CsmLightupAirColumnTest {

  private static final int FLOOR = 60;
  private static final BlockPos LAMP = new BlockPos(8, FLOOR + 10, 8);
  private static final BlockPos LIT = new BlockPos(8, FLOOR + 1, 8);

  private static Block air;

  @BeforeAll
  static void setUp() {
    Bootstrap.register();
    air = BlockLightupAir.get() != null ? BlockLightupAir.get() : new BlockLightupAir();
  }

  private static World world() {
    return new LightTestWorld(-1, -1, 1, 1, FLOOR);
  }

  @Test
  void offTakesAwayWhatOnPlaced() {
    World world = world();
    assertTrue(CsmLightupAir.projectColumn(true, world, LAMP, 0, 0));
    assertEquals(air, world.getBlockState(LIT).getBlock());
    CsmLightupAir.projectColumn(false, world, LAMP, 0, 0);
    assertTrue(world.isAirBlock(LIT));
  }

  @Test
  void offLeavesTheStoreyBelowAlone() {
    World world = world();
    assertTrue(CsmLightupAir.projectColumn(true, world, LAMP.down(5), 0, 0));
    // a floor between the two storeys
    world.setBlockState(LAMP.down(4), Blocks.STONE.getDefaultState(), 2);
    CsmLightupAir.projectColumn(false, world, LAMP, 0, 0);
    assertEquals(air, world.getBlockState(LIT).getBlock());
  }

  @Test
  void nothingButLightIsThere() {
    Material material = air.getDefaultState().getMaterial();
    assertFalse(material.isSolid());
    assertFalse(material.blocksMovement());
    assertFalse(material.blocksLight());
    assertTrue(material.isReplaceable());
    assertFalse(material == Material.AIR);
    assertEquals(0, air.quantityDropped(new java.util.Random(0)));
  }
}

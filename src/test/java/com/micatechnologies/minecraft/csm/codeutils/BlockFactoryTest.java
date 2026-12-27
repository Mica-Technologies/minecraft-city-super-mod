package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The factories hand their settings on, and have them in time for {@code Block}'s constructor. */
class BlockFactoryTest {

  private static CsmBlockSettings stone;

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
    stone = CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F);
  }

  @Test
  void aCopyLeavesItsOriginalAlone() {
    CsmBlockSettings lit = stone.light(1F, 3).fullCube().noCollision();
    assertEquals(0F, stone.getLightLevel());
    assertFalse(stone.isFullCube());
    assertTrue(stone.hasCollision());
    assertEquals(3, lit.getLightOpacity());
    assertTrue(lit.isFullCube());
    assertFalse(lit.hasCollision());
  }

  @Test
  @SuppressWarnings("deprecation")
  void anOpaqueBlockIsKnownToBeOneInTheConstructor() {
    Block opaque = new BlockFactory("test_factory_opaque",
        stone.opaqueCube().fullCube().light(0F, 255).layer(BlockRenderLayer.SOLID));
    Block clear = new BlockFactory("test_factory_clear", stone);
    // Block's constructor asks once and keeps the answer.
    assertTrue(opaque.isFullBlock(opaque.getDefaultState()));
    assertFalse(clear.isFullBlock(clear.getDefaultState()));
    assertEquals("test_factory_opaque", ((AbstractBlock) opaque).getBlockRegistryName());
    assertEquals("tile.test_factory_opaque", opaque.getTranslationKey());
    assertEquals(255, opaque.getLightOpacity(opaque.getDefaultState()));
  }

  @Test
  void aThinFullCubeLeavesRoomUnlessToldNotTo() {
    CsmBlockSettings thin = stone.fullCube().box(0, 0, 8, 16, 16, 16);
    assertTrue(leavesRoom(new BlockRotatableNSEWUDFactory("test_factory_thin", thin)));
    assertFalse(leavesRoom(new BlockRotatableNSEWUDFactory("test_factory_solid",
        stone.solidCell().box(0, 0, 8, 16, 16, 16))));
    assertFalse(leavesRoom(new BlockRotatableNSEWFactory("test_factory_full", stone.fullCube())));
  }

  private static boolean leavesRoom(AbstractBlock block) {
    return block.leavesRoomInCell(block.getDefaultState());
  }

  @Test
  @SuppressWarnings("deprecation")
  void aBlockWithoutCollisionHasNoCollisionBox() {
    Block ghost = new BlockFactory("test_factory_ghost", stone.noCollision());
    IBlockState state = ghost.getDefaultState();
    assertNull(ghost.getCollisionBoundingBox(state, null, BlockPos.ORIGIN));
  }

  @Test
  void aSetHasItsFourBlocks() {
    new BlockSetFactory("test_factory_set", stone.opaqueCube().fullCube());
    for (String suffix : new String[]{"", "_fence", "_slab", "_slab_double", "_stairs"}) {
      assertNotNull(CsmRegistry.getBlock("test_factory_set" + suffix), suffix);
    }
  }

  @Test
  void aPendingValueLastsUntilCleared() {
    CsmPending<String> pending = new CsmPending<>();
    assertEquals("argument", pending.stash("kept", "argument"));
    assertEquals("kept", pending.resolve(null));
    assertEquals("field", pending.resolve("field"));
    pending.clear();
    assertNull(pending.resolve(null));
  }

  @Test
  void boxesAreInSixteenths() {
    assertEquals(new AxisAlignedBB(0, 0, 0.5, 1, 1, 1), stone.box(0, 0, 8, 16, 16, 16).getBox());
  }
}

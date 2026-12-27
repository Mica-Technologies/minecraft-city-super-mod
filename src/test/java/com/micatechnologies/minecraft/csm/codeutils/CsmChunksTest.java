package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The redstone test that never loads a chunk, in a world of one chunk (x and z 0 to 15) that throws
 * when a block outside it is read. The positions are inside its stone floor, where power is looked
 * for through the solid neighbours.
 */
class CsmChunksTest {

  private static final int Y = 5;

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  private static World world() {
    return new LightTestWorld(0, 0, 0, 0, 10);
  }

  @Test
  void answersAsVanillaWhereEverythingIsLoaded() {
    World world = world();
    assertFalse(CsmChunks.isBlockPoweredIfLoaded(world, new BlockPos(8, Y, 8)));
    assertFalse(CsmChunks.isBlockPoweredIfLoaded(world, new BlockPos(13, Y, 13), true));
    BlockPos source = new BlockPos(8, Y, 9);
    world.getChunk(source).setBlockState(source, Blocks.REDSTONE_BLOCK.getDefaultState());
    assertTrue(CsmChunks.isBlockPoweredIfLoaded(world, new BlockPos(8, Y, 8)));
  }

  @Test
  void doesNotReadPastTheLoadedChunks() {
    World world = world();
    for (int x = 14; x <= 15; x++) {
      BlockPos pos = new BlockPos(x, Y, 8);
      // one block in from the edge vanilla still reads the next chunk, through the neighbour
      assertThrows(IllegalStateException.class, () -> world.isBlockPowered(pos));
      assertFalse(CsmChunks.isBlockPoweredIfLoaded(world, pos));
      assertTrue(CsmChunks.isBlockPoweredIfLoaded(world, pos, true));
    }
  }
}

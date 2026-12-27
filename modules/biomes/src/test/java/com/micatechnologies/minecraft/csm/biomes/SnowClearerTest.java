package com.micatechnologies.minecraft.csm.biomes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What {@code clearsnow} takes and keeps, in the chunk by chunk order a paint works in. */
class SnowClearerTest {

  private static final int FLOOR = 63;

  @BeforeAll
  static void setUp() {
    Bootstrap.register();
  }

  /** A stone plain with a flat layer of snow blocks over {@code x0..x1}, {@code z0..z1}. */
  private static LightTestWorld snow(int x0, int z0, int x1, int z1) {
    LightTestWorld world = new LightTestWorld(-1, -1, 4, 4, FLOOR);
    for (int x = x0; x <= x1; x++) {
      for (int z = z0; z <= z1; z++) {
        world.setBlockState(new BlockPos(x, FLOOR + 1, z), Blocks.SNOW.getDefaultState(), 2);
      }
    }
    return world;
  }

  private static SnowClearer.Result clear(LightTestWorld world, int chunks) {
    SnowClearer.Result result = new SnowClearer.Result();
    SnowClearer.Cleared cleared = new SnowClearer.Cleared();
    for (int cx = 0; cx < chunks; cx++) {
      cleared.forgetWestOf(cx - 1);
      for (int cz = 0; cz < chunks; cz++) {
        for (int x = cx << 4; x < (cx + 1) << 4; x++) {
          for (int z = cz << 4; z < (cz + 1) << 4; z++) {
            SnowClearer.clearColumn(world, world.getChunk(cx, cz), x, z, result, cleared);
          }
        }
      }
    }
    return result;
  }

  @Test
  void clearsAWholeSquareField() {
    SnowClearer.Result result = clear(snow(8, 8, 39, 39), 3);
    assertEquals(32 * 32, result.blocksCleared);
    assertEquals(0, result.blocksKept);
  }

  @Test
  void keepsAPaintedLine() {
    SnowClearer.Result result = clear(snow(2, 5, 40, 7), 3);
    assertEquals(0, result.blocksCleared);
    assertEquals(39 * 3, result.blocksKept);
  }

  @Test
  void keepsSnowTouchingSomethingBuilt() {
    LightTestWorld world = snow(4, 4, 8, 8);
    world.setBlockState(new BlockPos(3, FLOOR + 1, 6), Blocks.BRICK_BLOCK.getDefaultState(), 2);
    SnowClearer.Result result = clear(world, 1);
    assertEquals(3, result.blocksKept);
    assertEquals(22, result.blocksCleared);
  }
}

package com.micatechnologies.minecraft.csm.codeutils.wayfinding;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.micatechnologies.minecraft.csm.codeutils.light.LightTestWorld;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Finding a panel's controller, and staying out of chunks that are not loaded. */
class WayfindingPanelsTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  /** The controller found one cell at a time: down the column, then along the row. */
  private static BlockPos walked(Set<BlockPos> cells, BlockPos cell, EnumFacing left) {
    BlockPos at = cell;
    while (cells.contains(at.down())) {
      at = at.down();
    }
    while (cells.contains(at.offset(left))) {
      at = at.offset(left);
    }
    return at;
  }

  @Test
  void rememberedWalksFindTheSameControllers() {
    Random random = new Random(5);
    for (int build = 0; build < 50; build++) {
      EnumFacing left = EnumFacing.byHorizontalIndex(build);
      Set<BlockPos> cells = new HashSet<>();
      for (int col = 0; col < 16; col++) {
        for (int row = 0; row < 6; row++) {
          if (random.nextInt(5) > 0) {
            cells.add(new BlockPos(0, 64 + row, 0).offset(left, col));
          }
        }
      }
      WayfindingPanels.ControllerFinder finder =
          new WayfindingPanels.ControllerFinder(left, cells::contains);
      for (BlockPos cell : cells) {
        assertEquals(walked(cells, cell, left), finder.find(cell));
      }
    }
  }

  @Test
  void aLongRowDoesNotEndTooEarlyForTheCellsNearItsStart() {
    Set<BlockPos> cells = new HashSet<>();
    for (int x = 0; x < 100; x++) {
      cells.add(new BlockPos(x, 64, 0));
    }
    WayfindingPanels.ControllerFinder finder =
        new WayfindingPanels.ControllerFinder(EnumFacing.WEST, cells::contains);
    finder.find(new BlockPos(99, 64, 0));
    assertEquals(new BlockPos(0, 64, 0), finder.find(new BlockPos(36, 64, 0)));
    assertEquals(new BlockPos(0, 64, 0), finder.find(new BlockPos(0, 64, 0)));
  }

  @Test
  void aCellInAnUnloadedChunkIsNotReadAndDoesNotJoin() {
    // one chunk, x and z 0 to 15; reading outside it throws
    World world = new LightTestWorld(0, 0, 0, 0, 10);
    assertFalse(WayfindingPanels.joins(world, new BlockPos(16, 5, 8), Blocks.STONE,
        EnumFacing.NORTH));
    assertEquals(WayfindingMount.HUNG, WayfindingPanels.resolveMount(world,
        new BlockPos(15, 5, 8), EnumFacing.WEST, WayfindingMount.AUTO));
    assertEquals(WayfindingMount.WALL, WayfindingPanels.resolveMount(world,
        new BlockPos(8, 5, 8), EnumFacing.WEST, WayfindingMount.AUTO));
  }
}

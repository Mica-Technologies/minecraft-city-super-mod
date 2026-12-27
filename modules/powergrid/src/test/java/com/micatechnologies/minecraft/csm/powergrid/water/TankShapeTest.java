package com.micatechnologies.minecraft.csm.powergrid.water;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TankShapeTest {

  private static TankShape shape(int grid, int layers, boolean stackable) {
    char[] row = new char[3 * grid];
    Arrays.fill(row, TankShape.SOLID);
    String[] rows = new String[3 * layers * 3 * grid];
    Arrays.fill(rows, new String(row));
    return new TankShape("test_tank", grid, layers, stackable, -1, new int[0], rows);
  }

  private static boolean has(List<int[]> cells, int x, int y, int z) {
    return cells.stream().anyMatch(c -> Arrays.equals(c, new int[]{x, y, z}));
  }

  /** A second tank set flush against the first would have a tile at one of these. */
  @Test
  void aTankTouchingAnySideIsMiscounted() {
    List<int[]> cells = shape(3, 2, false).miscountedCells();
    // Its tiles are at 1, 4 and 7 in its own grid, which starts nine blocks away.
    assertTrue(has(cells, 9 + 1, 1, 4));
    assertTrue(has(cells, -9 + 7, 4, 1));
    assertTrue(has(cells, 4, 1, 9 + 1));
    assertTrue(has(cells, 7, 4, -9 + 7));
    assertTrue(has(cells, 1, 6 + 1, 7));
    assertTrue(has(cells, 1, -6 + 4, 7));
    assertFalse(has(cells, 9 + 2, 1, 4), "a block between them is enough");
    for (int[] c : cells) {
      assertFalse(c[0] >= 0 && c[0] < 9 && c[1] >= 0 && c[1] < 6 && c[2] >= 0 && c[2] < 9);
    }
  }

  @Test
  void aGroundTanksLayersMayStack() {
    List<int[]> cells = shape(3, 1, true).miscountedCells();
    assertEquals(12, cells.size());
    assertTrue(cells.stream().allMatch(c -> c[1] == 1));
  }

  @Test
  void aPartsKindComesFromTheMap() {
    assertEquals(-1, TankShape.partKind(TankShape.NONE));
    assertEquals(0, TankShape.partKind(TankShape.SOLID));
    assertEquals(1, TankShape.partKind('a'));
    assertEquals(15, TankShape.partKind('o'));
    assertEquals(TankShape.NONE, shape(1, 1, true).cell(3, 0, 0));
  }
}

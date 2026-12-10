package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmPoleFit;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The angled mast arms' layout (GitHub #415): which column each cell of an arm is in, which slot
 * of geometry it draws, and that the generated rails join up cell to cell, so the block's
 * placement and the generator's geometry agree.
 */
class AngledMastArmProfileTest {

  @ParameterizedTest
  @EnumSource(AngledMastArmProfile.class)
  void columnIsTheNearestToTheLineTiesGoingBack(AngledMastArmProfile slope) {
    int n = slope.getRun();
    assertEquals(0, slope.column(0), "the root is in the pole's column");
    int previous = 0;
    for (int cell = 0; cell < 4 * n; cell++) {
      int expected = (int) Math.ceil((cell + 1) / (double) n - 0.5 - 1e-12);
      int column = slope.column(cell);
      assertEquals(expected, column, "1:" + n + " cell " + cell);
      int step = column - previous;
      assertTrue(step == 0 || step == 1, "1:" + n + " cell " + cell + " steps " + step);
      previous = column;
    }
    assertEquals(4, slope.column(4 * n - 1), "four periods drift four columns");
  }

  @ParameterizedTest
  @EnumSource(AngledMastArmProfile.class)
  void slotsAreDistinctAndInRange(AngledMastArmProfile slope) {
    int n = slope.getRun();
    Set<Integer> seen = new HashSet<>();
    for (CsmPoleFit fit : CsmPoleFit.values()) {
      seen.add(slope.slot(0, false, fit));
      seen.add(slope.slot(0, true, fit));
    }
    for (int cell = 1; cell <= n; cell++) {
      seen.add(slope.slot(cell, false, CsmPoleFit.LARGE));
      seen.add(slope.slot(cell, true, CsmPoleFit.LARGE));
      assertEquals(slope.slot(cell, false, CsmPoleFit.LARGE),
          slope.slot(cell, false, CsmPoleFit.PEDESTAL), "only the root reads the pole");
    }
    assertEquals(slope.getSlotCount(), seen.size());
    for (int s : seen) {
      assertTrue(s >= 0 && s < slope.getSlotCount());
    }
    assertEquals(slope.getSlotCount() * MastArmCurveProfile.SHAPE_STRIDE,
        slope.getShapeCount());
  }

  /**
   * Facing north and drifting east, cell {@code i} sits {@code i} blocks north and
   * {@code column(i)} east of the root, and its rail runs from the pole's side (+Z) outward. The
   * end of each cell's rail must be the start of the next one's, in world space.
   */
  @ParameterizedTest
  @EnumSource(AngledMastArmProfile.class)
  void railsJoinCellToCell(AngledMastArmProfile slope) {
    int n = slope.getRun();
    for (int cell = 0; cell < 3 * n; cell++) {
      float[] a = slope.getRail(slope.slot(cell, false, CsmPoleFit.LARGE));
      float[] b = slope.getRail(slope.slot(cell + 1, false, CsmPoleFit.LARGE));
      float ax = a[3] + 16 * slope.column(cell);
      float az = a[5] - 16 * cell;
      float bx = b[0] + 16 * slope.column(cell + 1);
      float bz = b[2] - 16 * (cell + 1);
      assertEquals(ax, bx, 1e-3, "1:" + n + " x between cells " + cell + " and " + (cell + 1));
      assertEquals(az, bz, 1e-3, "1:" + n + " z between cells " + cell + " and " + (cell + 1));
    }
  }

  @ParameterizedTest
  @EnumSource(AngledMastArmProfile.class)
  void railRunsAtTheSlope(AngledMastArmProfile slope) {
    float[] r = slope.getRail(slope.slot(2, false, CsmPoleFit.LARGE));
    float dx = r[3] - r[0];
    float dz = r[2] - r[5];
    assertEquals(1.0 / slope.getRun(), dx / dz, 1e-4);
  }

  @Test
  void boxesLieInTheBlock() {
    for (AngledMastArmProfile slope : AngledMastArmProfile.values()) {
      for (int s = 0; s < slope.getSlotCount(); s++) {
        double[] b = slope.getBox(s);
        for (double v : b) {
          assertTrue(v >= 0.0 && v <= 1.0, slope + " slot " + s);
        }
        assertTrue(b[0] < b[3] && b[1] < b[4] && b[2] < b[5], slope + " slot " + s);
      }
    }
  }
}

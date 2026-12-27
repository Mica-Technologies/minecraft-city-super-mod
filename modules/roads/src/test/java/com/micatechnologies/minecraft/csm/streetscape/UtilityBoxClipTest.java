package com.micatechnologies.minecraft.csm.streetscape;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

/** A unit's box is cut to the cell it is asked about. */
class UtilityBoxClipTest {

  @Test
  void aBoxPastTheCellIsCutToIt() {
    assertEquals(new AxisAlignedBB(0, 0.25, 0, 1, 1, 0.5),
        UtilityBoxSpec.clipToCell(new AxisAlignedBB(-1, 0.25, -0.5, 2, 1.75, 0.5)));
  }

  @Test
  void aBoxInsideTheCellIsKept() {
    AxisAlignedBB inside = new AxisAlignedBB(0.1, 0, 0.2, 0.9, 0.8, 0.7);
    assertEquals(inside, UtilityBoxSpec.clipToCell(inside));
  }
}

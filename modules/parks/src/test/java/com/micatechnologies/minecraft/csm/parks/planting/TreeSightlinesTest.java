package com.micatechnologies.minecraft.csm.parks.planting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class TreeSightlinesTest {

  @Test
  void theShorthandAndRulesParse() {
    assertTrue(TreeSightlines.parse(null).isEmpty());
    assertTrue(TreeSightlines.parse("").isEmpty());
    assertFalse(TreeSightlines.parse("sightlines").isEmpty());
    assertEquals(14, TreeSightlines.parse("sightlines").reach());
    assertEquals(7, TreeSightlines.parse("csm:*lamp*:5:both").reach());
    assertThrows(IllegalArgumentException.class, () -> TreeSightlines.parse("csm:sign"));
    assertThrows(IllegalArgumentException.class, () -> TreeSightlines.parse("csm:sign*:0"));
    assertThrows(IllegalArgumentException.class, () -> TreeSightlines.parse("csm:sign*:99"));
  }

  @Test
  void aBlockWithNoFacingKeepsOnlyItsShell() {
    Set<BlockPos> out = new HashSet<>();
    TreeSightlines.keepClear(BlockPos.ORIGIN, null, 12, false, out);
    assertEquals(26, out.size());
    assertFalse(out.contains(BlockPos.ORIGIN));
  }

  @Test
  void theConeRunsAlongTheFacingAndWidens() {
    Set<BlockPos> out = new HashSet<>();
    TreeSightlines.cone(BlockPos.ORIGIN, EnumFacing.NORTH, 8, out);
    // 1 + 1 one wide, four blocks three wide, two blocks five wide
    assertEquals(2 + 4 * 9 + 2 * 25, out.size());
    for (BlockPos p : out) {
      assertTrue(p.getZ() < 0 && p.getZ() >= -8, "cone runs north only: " + p);
    }
    assertTrue(out.contains(new BlockPos(0, 0, -1)));
    assertFalse(out.contains(new BlockPos(1, 0, -2)));
    assertTrue(out.contains(new BlockPos(1, -1, -3)));
    assertTrue(out.contains(new BlockPos(-2, 2, -8)));
  }

  @Test
  void bothKeepsTheBackClearToo() {
    Set<BlockPos> front = new HashSet<>();
    TreeSightlines.keepClear(BlockPos.ORIGIN, EnumFacing.EAST, 4, false, front);
    Set<BlockPos> both = new HashSet<>();
    TreeSightlines.keepClear(BlockPos.ORIGIN, EnumFacing.EAST, 4, true, both);
    assertFalse(front.contains(new BlockPos(-4, 0, 0)));
    assertTrue(both.contains(new BlockPos(-4, 0, 0)));
    assertTrue(both.contains(new BlockPos(4, 0, 0)));
  }

  @Test
  void aLampFacingDownKeepsTheConeBelowIt() {
    Set<BlockPos> out = new HashSet<>();
    TreeSightlines.cone(BlockPos.ORIGIN, EnumFacing.DOWN, 3, out);
    assertTrue(out.contains(new BlockPos(0, -3, 0)));
    assertTrue(out.contains(new BlockPos(1, -3, 1)));
    for (BlockPos p : out) {
      assertTrue(p.getY() < 0);
    }
  }
}

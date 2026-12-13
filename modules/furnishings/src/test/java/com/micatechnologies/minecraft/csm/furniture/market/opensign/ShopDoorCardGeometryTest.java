package com.micatechnologies.minecraft.csm.furniture.market.opensign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.ICsmDoorLeaf.DoorLeafPose;
import net.minecraft.util.EnumFacing;
import org.junit.jupiter.api.Test;

/**
 * A card hung on a door's glass (#423) lies just off the leaf, on the side it was hung from, and
 * goes where the leaf goes: a door facing another way, a door swung open, a door centred between
 * panes.
 */
class ShopDoorCardGeometryTest {

  private static final double E = 1e-6;

  /** An inswing door's leaf (the swing renderer's pivot and leaf), shut or turned. */
  private static DoorLeafPose door(EnumFacing facing, float angle, double shift) {
    double pz = 15.125 / 16;
    return new DoorLeafPose(facing, -(facing.getHorizontalAngle() + 180F), shift, 0.875 / 16, pz,
        angle, (15.125 - 0.875) / 16, 16.0 / 16, 0.5);
  }

  /** Where a point of the card's against-glass model ends up in the door's cell. */
  private static double[] at(DoorLeafPose pose, EnumFacing toward, double x, double y,
      double z) {
    double[] m = BlockShopSign.onLeaf(pose, toward, x, y, z);
    return pose.apply(m[0], m[1], m[2]);
  }

  @Test
  void aCardOnTheInsideLiesJustInsideTheShutLeaf() {
    // A door facing north: its inside is north, the card's cell is north of it, so the door is
    // south of the card.
    DoorLeafPose pose = door(EnumFacing.NORTH, 0, 0);
    assertTrue(BlockShopSign.inside(pose, EnumFacing.SOUTH));
    double[] glass = at(pose, EnumFacing.SOUTH, 0.5, 0.5, 0);
    double[] card = at(pose, EnumFacing.SOUTH, 0.5, 0.5, 0.5 / 16);
    assertEquals(14.25 / 16, glass[2], E);
    assertTrue(card[2] < glass[2], "the card stands north of the leaf, toward the inside");
    assertEquals(0.5, card[0], E);
  }

  @Test
  void aCardOnTheOutsideLiesJustOutsideTheShutLeaf() {
    DoorLeafPose pose = door(EnumFacing.NORTH, 0, 0);
    assertTrue(!BlockShopSign.inside(pose, EnumFacing.NORTH));
    double[] glass = at(pose, EnumFacing.NORTH, 0.5, 0.5, 0);
    double[] card = at(pose, EnumFacing.NORTH, 0.5, 0.5, 0.5 / 16);
    assertEquals(1.0, glass[2], E);
    assertTrue(card[2] > 1.0, "the card stands south of the leaf, in the next cell");
  }

  @Test
  void theCardTurnsWithTheDoorsFacing() {
    // A door facing east: its inside is east, so an inside card is east of the shut leaf.
    DoorLeafPose pose = door(EnumFacing.EAST, 0, 0);
    double[] glass = at(pose, EnumFacing.WEST, 0.5, 0.5, 0);
    double[] card = at(pose, EnumFacing.WEST, 0.5, 0.5, 0.5 / 16);
    assertEquals(1 - 14.25 / 16, glass[0], E);
    assertTrue(card[0] > glass[0]);
    assertEquals(0.5, card[2], E);
  }

  @Test
  void theCardSwingsWithTheLeafAndKeepsItsDistance() {
    DoorLeafPose shut = door(EnumFacing.NORTH, 0, 0);
    DoorLeafPose open = door(EnumFacing.NORTH, 90, 0);
    double[] pivot = {shut.pivotX, 0, shut.pivotZ};
    for (double z : new double[]{0, 0.5 / 16}) {
      double[] a = at(shut, EnumFacing.SOUTH, 0.5, 0.5, z);
      double[] b = at(open, EnumFacing.SOUTH, 0.5, 0.5, z);
      double ra = Math.hypot(a[0] - pivot[0], a[2] - pivot[2]);
      double rb = Math.hypot(b[0] - pivot[0], b[2] - pivot[2]);
      assertEquals(ra, rb, E, "turned about the hinge, not moved");
    }
    // Open, the leaf lies along the jamb: the card's middle is near the hinge side's edge.
    double[] mid = at(open, EnumFacing.SOUTH, 0.5, 0.5, 0);
    assertTrue(mid[0] < 0.2, "the open leaf lies along its hinge-side jamb");
  }

  @Test
  void aCentredDoorCarriesTheCardWithIt() {
    double shift = -7.125 / 16;
    double[] flush = at(door(EnumFacing.NORTH, 0, 0), EnumFacing.SOUTH, 0.5, 0.5, 0);
    double[] centred = at(door(EnumFacing.NORTH, 0, shift), EnumFacing.SOUTH, 0.5, 0.5, 0);
    assertEquals(flush[2] + shift, centred[2], E);
  }
}

package com.micatechnologies.minecraft.csm.transit.conveyor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import org.junit.jupiter.api.Test;

/**
 * Items and bags ridden over the pieces' real collision boxes ({@link ConveyorCollision}): at no
 * tick may the box of anything a belt carries overlap a collision box, its own cell's or a
 * neighbour's, or a block's at the end of the belt. Vanilla pushes a dropped item whose box is
 * inside a collision box out with no clipping, so it falls through the belt and is lost under
 * it; a slope's step a little too tall under an item's front edge, or a belt's end letting an
 * item's front into the chest ahead, did exactly that in game.
 *
 * <p>The loop owns each item by the cell its position is in at the start of the tick
 * ({@code floor(prevPos)}, as {@code ConveyorTransport} does), and checks every tick that one
 * cell does own it, that the step neither ignores nor drops it, and that it rides its belt's
 * surface.</p>
 */
class ConveyorCollisionTest {

  /** A vanilla item's box, and a bag's ({@link EntityBaggage}). */
  private static final double[][] SIZES = {{0.25, 0.25},
      {EntityBaggage.WIDTH, EntityBaggage.HEIGHT}};

  @Test
  void onlyAnItemsOrABagsBoxIsLeftToTheConveyor() {
    for (double[] size : SIZES) {
      assertTrue(ConveyorItemCollision.isItemBox(size[0], size[1], size[0]));
      assertTrue(ConveyorItemCollision.isItemBox(size[0] + 1e-6, size[1] - 1e-6, size[0]));
    }
    assertFalse(ConveyorItemCollision.isItemBox(0.5, 0.5, 0.5), "an experience orb");
    assertFalse(ConveyorItemCollision.isItemBox(0.3, 0.3, 0.3));
    assertFalse(ConveyorItemCollision.isItemBox(0.25, EntityBaggage.HEIGHT, 0.45));
    assertFalse(ConveyorItemCollision.isItemBox(0.0625, 0.0625, 0.0625));
  }

  /** A chest's collision box, in its block. */
  private static final AxisAlignedBB CHEST = new AxisAlignedBB(0.0625, 0, 0.0625, 0.9375, 0.875,
      0.9375);
  private static final AxisAlignedBB FULL = new AxisAlignedBB(0, 0, 0, 1, 1, 1);

  /** A grid that knows each cell's piece and facing, for its collision boxes. */
  private static final class Line extends ConveyorMotionTest.MapGrid {

    final Map<Long, AxisAlignedBB[]> world = new HashMap<>();
    final List<AxisAlignedBB> others = new ArrayList<>();

    void piece(int x, int y, int z, ConveyorType type, int dir) {
      cell(x, y, z, type.describe(dir, false, false, ConveyorDirs.opposite(dir), null));
      List<AxisAlignedBB> boxes = ConveyorCollision.boxes(type,
          EnumFacing.byHorizontalIndex(dir));
      AxisAlignedBB[] at = new AxisAlignedBB[boxes.size()];
      for (int i = 0; i < at.length; i++) {
        at[i] = boxes.get(i).offset(x, y, z);
      }
      world.put(BeltItem.pack(x, y, z), at);
    }

    void block(int x, int y, int z, AxisAlignedBB box) {
      others.add(box.offset(x, y, z));
    }

    /** The first collision box the item's box is inside, or null. */
    AxisAlignedBB inside(AxisAlignedBB item) {
      for (AxisAlignedBB[] boxes : world.values()) {
        for (AxisAlignedBB b : boxes) {
          if (isInside(b, item)) {
            return b;
          }
        }
      }
      for (AxisAlignedBB b : others) {
        if (isInside(b, item)) {
          return b;
        }
      }
      return null;
    }
  }

  private static BeltItem item(double x, double y, double z, double width) {
    BeltItem it = new BeltItem(x, y, z, 1,
        () -> new ConveyorItemKey("minecraft:iron_ingot", 0, Collections.emptySet()));
    it.half = width / 2;
    return it;
  }

  private static AxisAlignedBB box(BeltItem it, double[] size) {
    double h = size[0] / 2;
    return new AxisAlignedBB(it.x - h, it.y, it.z - h, it.x + h, it.y + size[1], it.z + h);
  }

  /**
   * Rides one item from the middle of the line's first cell until it is held or consumed, and
   * fails on any tick it is unowned, ignored, dropped, off its belt's surface or inside a box.
   *
   * @return the last step's outcome
   */
  private static ConveyorMotion.Outcome ride(Line line, BeltItem it, double[] size, String what) {
    ConveyorMotion.Outcome o = null;
    int held = 0;
    for (int t = 0; t < 400 && held < 20; t++) {
      int cx = (int) Math.floor(it.x);
      int cy = (int) Math.floor(it.y);
      int cz = (int) Math.floor(it.z);
      ConveyorCell cell = line.cellAt(cx, cy, cz);
      assertNotNull(cell, what + ": no cell owns the item at tick " + t + " (" + it.x + ", "
          + it.y + ", " + it.z + ")");
      o = ConveyorMotion.step(it, line, cx, cy, cz, cell, true);
      assertNotEquals(ConveyorMotion.Outcome.IGNORED, o, what + ": ignored at tick " + t);
      assertNotEquals(ConveyorMotion.Outcome.DROPPED, o, what + ": dropped at tick " + t);
      if (o == ConveyorMotion.Outcome.CONSUMED) {
        return o;
      }
      AxisAlignedBB inside = line.inside(box(it, size));
      assertFalse(inside != null, what + ": at tick " + t + " the item's box "
          + box(it, size) + " is inside " + inside);
      // on its surface: the cell it is now in, at the height that cell gives where it is
      int nx = (int) Math.floor(it.x);
      int ny = (int) Math.floor(it.y);
      int nz = (int) Math.floor(it.z);
      ConveyorCell now = line.cellAt(nx, ny, nz);
      assertNotNull(now, what + ": handed to no cell at tick " + t);
      double along = ConveyorMotion.along(it.x - nx, it.z - nz, now.exit);
      assertEquals(now.rideAt(along, it.half), it.y - ny, 1e-6,
          what + ": off the surface at tick " + t);
      held = o == ConveyorMotion.Outcome.HELD ? held + 1 : 0;
    }
    return o;
  }

  /** Lays {@code types} one after another going {@code dir}, from a flat cell at the origin. */
  private static int[] lay(Line line, int dir, ConveyorType flat, ConveyorType... types) {
    int dx = ConveyorDirs.dx(dir);
    int dz = ConveyorDirs.dz(dir);
    int y = 0;
    line.piece(0, 0, 0, flat, dir);
    int k = 1;
    for (ConveyorType t : types) {
      line.piece(k * dx, y, k * dz, t, dir);
      y += t.ramp ? t.rampNextDy() : 0;
      k++;
    }
    line.piece(k * dx, y, k * dz, flat, dir);
    k++;
    return new int[]{k * dx, y, k * dz};
  }

  private static void rideRamps(ConveyorType flat, ConveyorType a, ConveyorType b, int startY) {
    for (int dir = 0; dir < 4; dir++) {
      for (double[] size : SIZES) {
        Line line = new Line();
        int[] end = lay(line, dir, flat, a, b);
        line.solid.add(BeltItem.pack(end[0], end[1], end[2]));
        line.block(end[0], end[1], end[2], FULL);
        BeltItem it = item(0.5, startY + ConveyorCell.BELT, 0.5, size[0]);
        String what = a + "+" + b + " going " + EnumFacing.byHorizontalIndex(dir) + ", "
            + size[0] + " wide";
        // the line starts at y 0, and a decline's first piece is level with it
        ConveyorMotion.Outcome o = ride(line, it, size, what);
        assertEquals(ConveyorMotion.Outcome.HELD, o, what + ": not held at the end");
        int last = ConveyorDirs.dx(dir) != 0 ? (int) Math.floor(it.x) : (int) Math.floor(it.z);
        int endAlong = ConveyorDirs.dx(dir) != 0 ? end[0] : end[2];
        assertEquals(endAlong - (ConveyorDirs.dx(dir) + ConveyorDirs.dz(dir)), last,
            what + ": held short of the last cell");
        assertEquals(end[1] + ConveyorCell.BELT, it.y, 1e-9, what + ": at the wrong height");
      }
    }
  }

  @Test
  void itemsAndBagsClimbANarrowInclineInEveryDirection() {
    rideRamps(ConveyorType.BELT, ConveyorType.INCLINE_A, ConveyorType.INCLINE_B, 0);
  }

  @Test
  void itemsAndBagsRunDownANarrowDeclineInEveryDirection() {
    rideRamps(ConveyorType.BELT, ConveyorType.DECLINE_A, ConveyorType.DECLINE_B, 0);
  }

  @Test
  void itemsAndBagsClimbAWideInclineInEveryDirection() {
    rideRamps(ConveyorType.WIDE_BELT, ConveyorType.WIDE_INCLINE_A, ConveyorType.WIDE_INCLINE_B,
        0);
  }

  @Test
  void itemsAndBagsRunDownAWideDeclineInEveryDirection() {
    rideRamps(ConveyorType.WIDE_BELT, ConveyorType.WIDE_DECLINE_A, ConveyorType.WIDE_DECLINE_B,
        0);
  }

  @Test
  void aHeadRollerPutsItemsAndBagsIntoTheChestAheadInEveryDirection() {
    for (ConveyorType head : new ConveyorType[]{ConveyorType.HEAD_ROLLER,
        ConveyorType.WIDE_HEAD_ROLLER}) {
      ConveyorType flat = head.isWide() ? ConveyorType.WIDE_BELT : ConveyorType.BELT;
      for (int dir = 0; dir < 4; dir++) {
        for (double[] size : SIZES) {
          Line line = new Line();
          int[] end = lay(line, dir, flat, head);
          // the head roller is the last piece: put the chest where lay's closing belt is
          int hx = end[0] - ConveyorDirs.dx(dir);
          int hz = end[2] - ConveyorDirs.dz(dir);
          line.cells.remove(BeltItem.pack(hx, 0, hz));
          line.world.remove(BeltItem.pack(hx, 0, hz));
          line.inventory(hx, 0, hz, 64);
          line.block(hx, 0, hz, CHEST);
          String what = head + " going " + EnumFacing.byHorizontalIndex(dir) + ", " + size[0]
              + " wide";
          BeltItem it = item(0.5, ConveyorCell.BELT, 0.5, size[0]);
          assertEquals(ConveyorMotion.Outcome.CONSUMED, ride(line, it, size, what),
              what + ": never went into the chest");
          assertEquals(1, line.held(hx, 0, hz), what);
        }
      }
    }
  }

  @Test
  void aFullChestKeepsTheItemWaitingClearOfIt() {
    for (int dir = 0; dir < 4; dir++) {
      for (double[] size : SIZES) {
        Line line = new Line();
        int[] end = lay(line, dir, ConveyorType.BELT, ConveyorType.HEAD_ROLLER);
        int hx = end[0] - ConveyorDirs.dx(dir);
        int hz = end[2] - ConveyorDirs.dz(dir);
        line.cells.remove(BeltItem.pack(hx, 0, hz));
        line.world.remove(BeltItem.pack(hx, 0, hz));
        line.inventory(hx, 0, hz, 0);
        line.block(hx, 0, hz, CHEST);
        BeltItem it = item(0.5, ConveyorCell.BELT, 0.5, size[0]);
        assertEquals(ConveyorMotion.Outcome.HELD, ride(line, it, size,
            "full chest going " + EnumFacing.byHorizontalIndex(dir) + ", " + size[0] + " wide"));
      }
    }
  }

  @Test
  void itemsAndBagsRideThroughTheScreeningMachine() {
    for (int dir = 0; dir < 4; dir++) {
      for (double[] size : SIZES) {
        Line line = new Line();
        int[] end = lay(line, dir, ConveyorType.BELT, ConveyorType.SCREENING);
        line.solid.add(BeltItem.pack(end[0], end[1], end[2]));
        line.block(end[0], end[1], end[2], FULL);
        BeltItem it = item(0.5, ConveyorCell.BELT, 0.5, size[0]);
        assertEquals(ConveyorMotion.Outcome.HELD, ride(line, it, size,
            "screening going " + EnumFacing.byHorizontalIndex(dir) + ", " + size[0] + " wide"));
      }
    }
  }

  @Test
  void whatTheScreeningMachineRejectsLeavesThroughItsSide() {
    for (EnumFacing facing : EnumFacing.HORIZONTALS) {
      for (AxisAlignedBB b : ConveyorCollision.boxes(ConveyorType.SCREENING, facing)) {
        // nothing solid from the belt to the top of a bag tipped by the slope behind it
        assertTrue(b.maxY <= ConveyorCell.BELT || b.minY >= ConveyorCell.BELT + 0.5,
            facing + ": " + b);
      }
    }
  }

  @Test
  void bagsRideOffASlopeStraightIntoTheScreeningMachine() {
    for (int dir = 0; dir < 4; dir++) {
      for (double[] size : SIZES) {
        Line line = new Line();
        int[] end = lay(line, dir, ConveyorType.BELT, ConveyorType.DECLINE_A,
            ConveyorType.DECLINE_B, ConveyorType.SCREENING);
        line.solid.add(BeltItem.pack(end[0], end[1], end[2]));
        line.block(end[0], end[1], end[2], FULL);
        BeltItem it = item(0.5, ConveyorCell.BELT, 0.5, size[0]);
        assertEquals(ConveyorMotion.Outcome.HELD, ride(line, it, size, "slope into screening going "
            + EnumFacing.byHorizontalIndex(dir) + ", " + size[0] + " wide"));
      }
    }
  }

  @Test
  void bagsRideOffAFeedHeadOntoACarousel() {
    for (int dir = 0; dir < 4; dir++) {
      for (double[] size : SIZES) {
        Line line = new Line();
        int[] end = lay(line, dir, ConveyorType.BELT, ConveyorType.FEED, ConveyorType.BELT);
        for (int k = 2; k <= 3; k++) {   // the last two pieces are the carousel's
          int x = k * ConveyorDirs.dx(dir);
          int z = k * ConveyorDirs.dz(dir);
          line.cell(x, 0, z, ConveyorCell.carousel(dir, false));
          line.world.put(BeltItem.pack(x, 0, z), new AxisAlignedBB[]{
              new AxisAlignedBB(x, 0, z, x + 1, ConveyorCell.CAROUSEL_TOP, z + 1)});
        }
        line.solid.add(BeltItem.pack(end[0], end[1], end[2]));
        line.block(end[0], end[1], end[2], FULL);
        BeltItem it = item(0.5, ConveyorCell.BELT, 0.5, size[0]);
        assertEquals(ConveyorMotion.Outcome.HELD, ride(line, it, size, "onto a carousel going "
            + EnumFacing.byHorizontalIndex(dir) + ", " + size[0] + " wide"));
      }
    }
  }

  /** Whether an item is inside a box, more than the hair by which it lies on one in a slope. */
  private static boolean isInside(AxisAlignedBB box, AxisAlignedBB item) {
    return box.intersects(item) && box.maxY - item.minY > 2.0E-4;
  }

  @Test
  void aBeltHasHoldOfWhatIsOnItAndNotOfWhatIsUnderOrOverIt() {
    ConveyorCell belt = ConveyorCell.belt(1, false);
    assertTrue(ConveyorMotion.carries(belt, 0.5, ConveyorCell.BELT, 0.5));
    assertFalse(ConveyorMotion.carries(belt, 0.5, 0.95, 0.5));
    assertFalse(ConveyorMotion.carries(belt, 0.5, 0.0, 0.5));
    assertTrue(ConveyorMotion.carries(ConveyorCell.carousel(
        ConveyorDirs.NONE, false), 0.5,
        ConveyorCell.CAROUSEL, 0.5));
  }

  @Test
  void aBagClimbingFromUnderItsHopperStaysBelowWhatTheHopperTakes() {
    // it is under the hopper until its back is past the slope's first cell
    double half = 0.225;
    double clear = ConveyorType.INCLINE_B.rampBase()
        + ConveyorType.INCLINE_B.rampRise() * 2 * half;
    assertTrue(clear + EntityBaggage.HEIGHT < 0.5, "its top at " + (clear + EntityBaggage.HEIGHT));
  }

  @Test
  void whatRestsOnABeltsEndIsKeptGoingUntilItFalls() {
    for (int dir = 0; dir < 4; dir++) {
      ConveyorCell belt = ConveyorCell.belt(dir, false);
      for (double past : new double[]{0.0001, 0.09, 0.22}) {
        double x = 0.5 + ConveyorDirs.dx(dir) * (0.5 + past);
        double z = 0.5 + ConveyorDirs.dz(dir) * (0.5 + past);
        assertEquals(dir, ConveyorMotion.overhang(belt, x, ConveyorCell.BELT, z, 0.225));
        assertEquals(ConveyorDirs.NONE,
            ConveyorMotion.overhang(ConveyorCell.belt(dir, true), x, ConveyorCell.BELT, z, 0.225),
            "a stopped belt");
        assertEquals(ConveyorDirs.NONE,
            ConveyorMotion.overhang(ConveyorCell.belt(ConveyorDirs.opposite(dir), false), x,
                ConveyorCell.BELT, z, 0.225), "at its start");
      }
      assertEquals(ConveyorDirs.NONE, ConveyorMotion.overhang(belt,
          0.5 + ConveyorDirs.dx(dir) * 0.8, ConveyorCell.BELT, 0.5 + ConveyorDirs.dz(dir) * 0.8,
          0.225), "clear of it");
    }
  }

  @Test
  void bothBandsOfACarouselTwoWideGoRound() {
    int w = 8;
    int d = 9;
    java.util.function.BiPredicate<Integer, Integer> on = (x, z) -> x >= 0 && z >= 0 && x < w
        && z < d && (x < 2 || z < 2 || x >= w - 2 || z >= d - 2);
    Line line = new Line();
    for (int x = 0; x < w; x++) {
      for (int z = 0; z < d; z++) {
        if (!on.test(x, z)) {
          continue;
        }
        boolean n = on.test(x, z - 1);
        boolean e = on.test(x + 1, z);
        boolean s = on.test(x, z + 1);
        boolean we = on.test(x - 1, z);
        line.cell(x, 0, z, ConveyorCell.carousel(n && e && s && we
            ? com.micatechnologies.minecraft.csm.transit.airport.BlockBaggageCarousel
                .innerExitFor(on.test(x + 1, z - 1), on.test(x + 1, z + 1),
                    on.test(x - 1, z + 1), on.test(x - 1, z - 1))
            : com.micatechnologies.minecraft.csm.transit.airport.BlockBaggageCarousel
                .exitFor(n, e, s, we), false));
      }
    }
    for (double[] start : new double[][]{{3.5, 0.5, 2 * w + 2 * (d - 2)},
        {3.5, 1.5, 2 * (w - 2) + 2 * (d - 4)}}) {
      BeltItem it = item(start[0], ConveyorCell.CAROUSEL, start[1], 0.45);
      java.util.Set<Long> seen = new java.util.HashSet<>();
      for (int t = 0; t < 1200; t++) {
        int cx = (int) Math.floor(it.x);
        int cz = (int) Math.floor(it.z);
        assertEquals(ConveyorMotion.Outcome.MOVED, ConveyorMotion.step(it, line, cx, 0, cz,
            line.cellAt(cx, 0, cz), true), "at " + it.x + ", " + it.z);
        seen.add(BeltItem.pack(cx, 0, cz));
      }
      assertEquals((int) start[2], seen.size());
    }
  }

  @Test
  void aFullBlockUnderASlopeDoesNotPushItemsOff() {
    for (int dir = 0; dir < 4; dir++) {
      for (double[] size : SIZES) {
        for (boolean up : new boolean[]{true, false}) {
          Line line = new Line();
          int[] end = lay(line, dir, ConveyorType.BELT,
              up ? ConveyorType.INCLINE_A : ConveyorType.DECLINE_A,
              up ? ConveyorType.INCLINE_B : ConveyorType.DECLINE_B);
          // the block under the slope's upper piece, beside its lower one
          int k = up ? 2 : 1;
          line.block(k * ConveyorDirs.dx(dir), up ? 0 : -1, k * ConveyorDirs.dz(dir), FULL);
          line.solid.add(BeltItem.pack(end[0], end[1], end[2]));
          BeltItem it = item(0.5, ConveyorCell.BELT, 0.5, size[0]);
          assertEquals(ConveyorMotion.Outcome.HELD, ride(line, it, size, (up ? "up" : "down")
              + " over a full block going " + EnumFacing.byHorizontalIndex(dir) + ", " + size[0]
              + " wide"));
        }
      }
    }
  }

  @Test
  void whatIsPutOnABeltIsClearOfTheBlockThatPutItThereAndOfTheBeltsSteps() {
    assertTrue(ConveyorCollision.LANDING - ConveyorCollision.WIDEST_HALF > 0.01);
    for (ConveyorType t : ConveyorType.values()) {
      if (t.isLift()) {
        continue;
      }
      for (double along : new double[]{ConveyorCollision.LANDING, 0.5}) {
        double y = ConveyorCollision.landingHeight(t, along);
        double z = 1 - along;   // north-facing
        AxisAlignedBB bag = new AxisAlignedBB(0.5 - 0.225, y, z - 0.225, 0.5 + 0.225, y + EntityBaggage.HEIGHT,
            z + 0.225);
        for (AxisAlignedBB b : ConveyorCollision.boxes(t, EnumFacing.NORTH)) {
          assertFalse(b.intersects(bag), t + " at " + along + ": " + bag + " in " + b);
        }
      }
    }
  }

  @Test
  void bagsGoRoundACarouselInTheMiddleOfItsPlates() {
    int w = 6;
    int d = 3;
    Line line = new Line();
    for (int x = 0; x < w; x++) {
      for (int z = 0; z < d; z++) {
        line.cell(x, 0, z, ConveyorCell.carousel(com.micatechnologies.minecraft.csm.transit.airport
            .BlockBaggageCarousel.exitFor(z > 0, x < w - 1, z < d - 1, x > 0), false));
      }
    }
    // off a feed head onto the north edge, at the outside of the plates
    BeltItem it = item(2.5, ConveyorCell.CAROUSEL, 0.001, 0.45);
    java.util.Set<Long> seen = new java.util.HashSet<>();
    for (int t = 0; t < 800; t++) {
      int cx = (int) Math.floor(it.x);
      int cz = (int) Math.floor(it.z);
      ConveyorCell cell = line.cellAt(cx, 0, cz);
      assertNotNull(cell, "off the carousel at " + it.x + ", " + it.z);
      assertEquals(ConveyorMotion.Outcome.MOVED,
          ConveyorMotion.step(it, line, cx, 0, cz, cell, true));
      seen.add(BeltItem.pack(cx, 0, cz));
      if (t > 40) {
        // a rectangle through the middle of the outer plates, its corners cut round
        double out = Math.max(Math.abs(it.x - w / 2.0) - (w / 2.0 - 0.5),
            Math.abs(it.z - d / 2.0) - (d / 2.0 - 0.5));
        assertTrue(out < 0.01 && out > -0.2, "at " + it.x + ", " + it.z + " (" + out + ")");
      }
    }
    assertEquals(2 * w + 2 * (d - 2), seen.size(), "all the way round, and never on the island");
  }

  @Test
  void aBagStartsDownAShaftOnlyOnceItIsClearOfTheBeltItCameFrom() {
    for (ConveyorType shaft : new ConveyorType[]{ConveyorType.CHUTE, ConveyorType.LIFT_DOWN}) {
      Line line = new Line();
      ConveyorCell cell = shaft.describe(3, false, false, 1, null);   // facing east
      line.cells.put(BeltItem.pack(1, 1, 0), cell);
      line.cells.put(BeltItem.pack(1, 0, 0), cell);
      BeltItem it = item(1.001, 1 + ConveyorCell.BELT, 0.5, 0.45);
      for (int t = 0; t < 12; t++) {
        ConveyorMotion.step(it, line, 1, (int) Math.floor(it.y), 0, cell, true);
        assertTrue(it.y >= 1 + ConveyorCell.BELT || it.x - it.half >= 1,
            shaft + ": down to " + it.y + " with its box still over the belt at " + it.x);
      }
      assertTrue(it.y < 1 + ConveyorCell.BELT, shaft + ": never started down");
    }
  }

  @Test
  void aSlopesUpperPieceCarriesSomeoneStillOnTheLastStepBelowIt() {
    double lastStep = 0;
    for (AxisAlignedBB b : ConveyorCollision.boxes(ConveyorType.INCLINE_A, EnumFacing.NORTH)) {
      lastStep = Math.max(lastStep, b.maxY);
    }
    assertTrue(ConveyorTransport.standsOn(lastStep, 1, true), "from a step at " + lastStep);
    assertFalse(ConveyorTransport.standsOn(lastStep, 1, false), "a flat belt overhead");
    assertFalse(ConveyorTransport.standsOn(0.5, 1, true), "on the flat before the slope");
    assertTrue(ConveyorTransport.standsOn(1.5, 1, false), "on a flat belt");
  }

  @Test
  void theStepsStayUnderTheSlopeByTheClearance() {
    for (ConveyorType t : ConveyorType.values()) {
      if (!t.ramp) {
        continue;
      }
      for (AxisAlignedBB b : ConveyorCollision.boxes(t, EnumFacing.NORTH)) {
        // north-facing: along is 1 - z, so the step's ends are at along 1 - maxZ and 1 - minZ
        double low = Math.min(t.rampBase() + t.rampRise() * (1 - b.maxZ),
            t.rampBase() + t.rampRise() * (1 - b.minZ));
        assertTrue(b.maxY <= low - ConveyorCollision.STEP_CLEARANCE + 1e-9,
            t + ": a step reaches " + b.maxY + " under a slope as low as " + low);
      }
    }
  }
}

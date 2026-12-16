package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SignalCoverBagGeometryTest {

  /** A 12-inch three-section head in the cover's frame: doors at z 27, tunnel visors to z 18. */
  private static List<SignalCoverBagGeometry.Section> threeSections() {
    return Arrays.asList(
        new SignalCoverBagGeometry.Section(8.0f, 22.0f, 12.0f, 18.0f, 27.0f),
        new SignalCoverBagGeometry.Section(8.0f, 10.0f, 12.0f, 18.0f, 27.0f),
        new SignalCoverBagGeometry.Section(8.0f, -2.0f, 12.0f, 18.0f, 27.0f));
  }

  @Test
  void stylesAndTiesAreSavedByOrdinal() {
    assertEquals(0, SignalCoverStyle.PANEL.ordinal());
    assertEquals(1, SignalCoverStyle.BAG.ordinal());
    assertEquals(2, SignalCoverStyle.SECTION_BAGS.ordinal());
    assertEquals(SignalCoverStyle.PANEL, SignalCoverStyle.fromOrdinal(-1));
    assertEquals(SignalCoverStyle.PANEL, SignalCoverStyle.fromOrdinal(99));
    assertEquals(SignalCoverStyle.PANEL, SignalCoverStyle.SECTION_BAGS.next());
    assertEquals(0, SignalCoverStyle.Tie.BLACK_TAPE.ordinal());
    assertEquals(1, SignalCoverStyle.Tie.RED_BUNGEE.ordinal());
    assertEquals(2, SignalCoverStyle.Tie.YELLOW_STRAP.ordinal());
    assertEquals(SignalCoverStyle.Tie.BLACK_TAPE, SignalCoverStyle.Tie.YELLOW_STRAP.next());
  }

  @Test
  void everyVariantOfEveryBagIsWellFormed() {
    for (SignalCoverStyle.Tie tie : SignalCoverStyle.Tie.values()) {
      for (int variant = 0; variant < SignalCoverBagGeometry.VARIANTS; variant++) {
        check(SignalCoverBagGeometry.wholeHead(2.0f, 14.0f, -8.0f, 28.0f, threeSections(), tie,
            variant));
        check(SignalCoverBagGeometry.perSection(threeSections(), tie, variant));
        check(SignalCoverBagGeometry.wholeHead(2.0f, 14.0f, 2.0f, 14.0f,
            Collections.<SignalCoverBagGeometry.Section>emptyList(), tie, variant));
      }
    }
  }

  /** A bag is tied: between the sections, and round its gathered mouth. */
  @Test
  void aWholeHeadBagIsTiedAndShowsEachVisor() {
    SignalCoverBagGeometry.Bag bag = SignalCoverBagGeometry.wholeHead(2.0f, 14.0f, -8.0f, 28.0f,
        threeSections(), SignalCoverStyle.Tie.RED_BUNGEE, 0);
    assertFalse(bag.ties.isEmpty());
    assertFalse(bag.taut.isEmpty());
    assertFalse(bag.creases.isEmpty());
    float front = Float.MAX_VALUE;
    for (Box box : bag.taut) {
      front = Math.min(front, box.from[2]);
    }
    assertTrue(front < 18.0f, "the plastic stands in front of the visor mouths, got " + front);
  }

  @Test
  void aBagWithNoSectionsIsStillTiedOn() {
    SignalCoverBagGeometry.Bag bag = SignalCoverBagGeometry.wholeHead(2.0f, 14.0f, 2.0f, 14.0f,
        Collections.<SignalCoverBagGeometry.Section>emptyList(), SignalCoverStyle.Tie.BLACK_TAPE,
        1);
    assertFalse(bag.body.isEmpty());
    assertFalse(bag.ties.isEmpty());
  }

  /** Bags over the sections leave the housing showing between them. */
  @Test
  void sectionBagsDoNotMerge() {
    SignalCoverBagGeometry.Bag bag = SignalCoverBagGeometry.perSection(threeSections(),
        SignalCoverStyle.Tie.YELLOW_STRAP, 2);
    for (Box box : bag.taut) {
      float mid = (box.from[1] + box.to[1]) / 2.0f;
      float centre = mid > 16.0f ? 22.0f : mid > 4.0f ? 10.0f : -2.0f;
      assertTrue(box.to[1] <= centre + 6.0f, "stays inside its own section at the top");
    }
  }

  @Test
  void variantsDiffer() {
    List<String> seen = new ArrayList<>();
    for (int variant = 0; variant < SignalCoverBagGeometry.VARIANTS; variant++) {
      SignalCoverBagGeometry.Bag bag = SignalCoverBagGeometry.wholeHead(2.0f, 14.0f, -8.0f, 28.0f,
          threeSections(), SignalCoverStyle.Tie.BLACK_TAPE, variant);
      StringBuilder key = new StringBuilder();
      for (Box box : bag.creases) {
        key.append(Arrays.toString(box.from));
      }
      for (String other : seen) {
        assertNotEquals(other, key.toString());
      }
      seen.add(key.toString());
    }
  }

  private static void check(SignalCoverBagGeometry.Bag bag) {
    for (List<Box> boxes : Arrays.asList(bag.body, bag.taut, bag.creases, bag.ties)) {
      for (Box box : boxes) {
        for (int axis = 0; axis < 3; axis++) {
          assertTrue(box.from[axis] < box.to[axis],
              "a box with no thickness on axis " + axis + ": " + Arrays.toString(box.from) + " "
                  + Arrays.toString(box.to));
          assertTrue(Float.isFinite(box.from[axis]) && Float.isFinite(box.to[axis]));
        }
      }
    }
  }
}

package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PushButtonPlateTest {

  /** The tile entity saves the ordinal: these may never move. */
  @Test
  void ordinalsAreFixed() {
    PushButtonPlate[] saved = {PushButtonPlate.ORIGINAL, PushButtonPlate.R10_3,
        PushButtonPlate.R10_3A, PushButtonPlate.R10_3B, PushButtonPlate.R10_3C,
        PushButtonPlate.R10_3D, PushButtonPlate.R10_3E, PushButtonPlate.R10_4,
        PushButtonPlate.R10_4A, PushButtonPlate.R10_24, PushButtonPlate.R10_25,
        PushButtonPlate.R10_26, PushButtonPlate.R10_3F, PushButtonPlate.R10_3G,
        PushButtonPlate.R10_3H, PushButtonPlate.R10_3I};
    for (int i = 0; i < saved.length; i++) {
      assertEquals(i, saved[i].ordinal(), saved[i].name());
      assertEquals(saved[i], PushButtonPlate.byIndex(i));
    }
    assertEquals(PushButtonPlate.ORIGINAL, PushButtonPlate.byIndex(-1));
    assertEquals(PushButtonPlate.ORIGINAL, PushButtonPlate.byIndex(99));
  }

  @Test
  void theCycleVisitsEveryPlateOnceAndPutsTheStreetNamesAfterR10_3e() {
    Set<PushButtonPlate> seen = EnumSet.noneOf(PushButtonPlate.class);
    PushButtonPlate plate = PushButtonPlate.ORIGINAL;
    do {
      assertTrue(seen.add(plate), plate + " twice");
      plate = plate.next();
    } while (plate != PushButtonPlate.ORIGINAL);
    assertEquals(PushButtonPlate.values().length, seen.size());
    assertEquals(PushButtonPlate.R10_3F, PushButtonPlate.R10_3E.next());
    assertEquals(PushButtonPlate.R10_4, PushButtonPlate.R10_3I.next());
    assertEquals(PushButtonPlate.ORIGINAL, PushButtonPlate.R10_26.next());
  }

  @Test
  void onlyTheFourStreetNamePlatesTakeAName() {
    Set<PushButtonPlate> named = EnumSet.of(PushButtonPlate.R10_3F, PushButtonPlate.R10_3G,
        PushButtonPlate.R10_3H, PushButtonPlate.R10_3I);
    for (PushButtonPlate plate : PushButtonPlate.values()) {
      assertEquals(named.contains(plate), plate.isStreetName(), plate.name());
      if (plate.isStreetName()) {
        assertTrue(plate.getNameCap() > 0 && plate.getNameMaxWidth() > 0, plate.name());
        // Arrowed, as their drawings are
        assertNotNull(plate.getTexture(0));
        assertFalse(plate.getTexture(0).equals(plate.getTexture(3)), plate.name());
      }
    }
  }
}

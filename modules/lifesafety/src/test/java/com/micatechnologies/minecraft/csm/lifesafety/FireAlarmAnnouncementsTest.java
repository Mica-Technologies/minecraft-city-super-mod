package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Who the server setting tells about an alarm. */
class FireAlarmAnnouncementsTest {

  @Test
  void anUnknownSettingTellsEveryone() {
    assertEquals(FireAlarmAnnouncements.NEARBY, FireAlarmAnnouncements.fromConfig(" nearby "));
    assertEquals(FireAlarmAnnouncements.OFF, FireAlarmAnnouncements.fromConfig("OFF"));
    assertEquals(FireAlarmAnnouncements.EVERYONE, FireAlarmAnnouncements.fromConfig("some"));
    assertEquals(FireAlarmAnnouncements.EVERYONE, FireAlarmAnnouncements.fromConfig(null));
  }

  @Test
  void reach() {
    double near = FireAlarmAnnouncements.NEARBY_RANGE * FireAlarmAnnouncements.NEARBY_RANGE;
    assertTrue(FireAlarmAnnouncements.EVERYONE.reaches(false, 1e9));
    assertFalse(FireAlarmAnnouncements.OFF.reaches(true, 0));
    assertTrue(FireAlarmAnnouncements.NEARBY.reaches(true, near));
    assertFalse(FireAlarmAnnouncements.NEARBY.reaches(true, near + 1));
    assertFalse(FireAlarmAnnouncements.NEARBY.reaches(false, 0));
  }
}

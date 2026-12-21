package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Who hears a channel: the dimension filter and the hearing range, and the configured ranges'
 * defaults.
 */
class FireAlarmNacChannelsTest {

  private static final List<BlockPos> APPLIANCES = Arrays.asList(new BlockPos(0, 64, 0),
      new BlockPos(200, 64, 0));

  @Test
  void aListenerInAnotherDimensionNeverHears() {
    // standing on the appliance, but in the Nether
    assertFalse(FireAlarmNacChannels.hears(-1, 0, 64, 0, 0, APPLIANCES, 32 * 32));
    assertTrue(FireAlarmNacChannels.hears(0, 0, 64, 0, 0, APPLIANCES, 32 * 32));
  }

  @Test
  void anyApplianceInRangeIsEnough() {
    double range = 32;
    assertTrue(FireAlarmNacChannels.hears(0, 200, 64, 31, 0, APPLIANCES, range * range));
    assertFalse(FireAlarmNacChannels.hears(0, 100, 64, 0, 0, APPLIANCES, range * range));
    // a larger range reaches the same listener
    assertTrue(FireAlarmNacChannels.hears(0, 100, 64, 0, 0, APPLIANCES, 120 * 120));
  }

  @Test
  void noAppliancesNoListeners() {
    assertFalse(FireAlarmNacChannels.hears(0, 0, 64, 0, 0,
        Collections.<BlockPos>emptyList(), 1e9));
  }

  @Test
  void channelsAreScopedToTheirOwner() {
    FireAlarmNacChannels panel = new FireAlarmNacChannels(new BlockPos(1, 2, 3), 0);
    FireAlarmNacChannels booster = new FireAlarmNacChannels(new BlockPos(4, 5, 6), 0);
    String channel = FireAlarmNacChannels.CHANNEL_VOICE_EVAC;
    assertFalse(panel.scoped(channel).equals(booster.scoped(channel)),
        "a panel and its booster must not share a channel id, or one stops the other's sound");
    assertTrue(panel.isEmpty());
  }

  @Test
  void rangeDefaultsMatchThePublishedConstants() {
    assertEquals(32.0f, FireAlarmRanges.DEFAULT_HORN);
    assertEquals(48.0f, FireAlarmRanges.DEFAULT_VOICE_EVAC);
    // with no config file loaded the ranges in force are the defaults
    assertEquals(FireAlarmRanges.DEFAULT_HORN, FireAlarmRanges.horn());
    assertEquals(FireAlarmRanges.DEFAULT_VOICE_EVAC, FireAlarmRanges.voiceEvac());
    assertEquals(FireAlarmRanges.voiceEvac(), FireAlarmRanges.storm());
    assertEquals(48.0f, FireAlarmRanges.max());
    assertEquals(com.micatechnologies.minecraft.csm.api.firealarm.CsmFireAlarmQuery
        .MAX_HEARING_RANGE, FireAlarmRanges.DEFAULT_VOICE_EVAC, 0.0);
    assertEquals(com.micatechnologies.minecraft.csm.api.firealarm.CsmFireAlarmQuery
        .HORN_HEARING_RANGE, FireAlarmRanges.DEFAULT_HORN, 0.0);
  }
}

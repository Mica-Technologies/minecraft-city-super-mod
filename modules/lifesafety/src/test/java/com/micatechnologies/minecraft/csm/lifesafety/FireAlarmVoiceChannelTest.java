package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Which alarm channels intercoms go quiet for: the spoken ones. */
class FireAlarmVoiceChannelTest {

  @Test
  void onlySpokenMessagesAreVoice() {
    assertTrue(FireAlarmNacChannels.isVoice("voiceevac@10_64_-20"));
    assertTrue(FireAlarmNacChannels.isVoice("storm@10_64_-20"));
    assertTrue(FireAlarmNacChannels.isVoice("voiceevac"));
    assertFalse(FireAlarmNacChannels.isVoice("csm:some_horn@10_64_-20"));
    assertFalse(FireAlarmNacChannels.isVoice("strobeonly@10_64_-20"));
    assertFalse(FireAlarmNacChannels.isVoice("panelbuzzer_10_64_-20@10_64_-20"));
  }
}

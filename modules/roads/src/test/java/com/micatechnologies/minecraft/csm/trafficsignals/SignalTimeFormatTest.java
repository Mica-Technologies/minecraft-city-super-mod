package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Locale;
import org.junit.jupiter.api.Test;

/** Signal timings as typed text: nothing may be lost between ticks and seconds. */
class SignalTimeFormatTest {

  @Test
  void everyTickCountSurvivesTheRoundTrip() {
    for (long ticks = 0; ticks <= 12000; ticks++) {
      assertEquals(ticks,
          SignalTimeFormat.secondsToTicks(SignalTimeFormat.ticksToSeconds(ticks)));
    }
  }

  @Test
  void secondsAreShownWithoutTrailingZeros() {
    assertEquals("0", SignalTimeFormat.ticksToSeconds(0));
    assertEquals("30", SignalTimeFormat.ticksToSeconds(600));
    assertEquals("3.5", SignalTimeFormat.ticksToSeconds(70));
    assertEquals("1.75", SignalTimeFormat.ticksToSeconds(35));
    assertEquals("0.05", SignalTimeFormat.ticksToSeconds(1));
  }

  @Test
  void theSystemLanguageChangesNothing() {
    Locale before = Locale.getDefault();
    try {
      Locale.setDefault(Locale.GERMANY);
      assertEquals("3.5", SignalTimeFormat.ticksToSeconds(70));
      assertEquals(70, SignalTimeFormat.secondsToTicks("3.5"));
    } finally {
      Locale.setDefault(before);
    }
  }

  @Test
  void aCommaIsReadAsAPoint() {
    assertEquals(70, SignalTimeFormat.secondsToTicks("3,5"));
    assertEquals(70, SignalTimeFormat.secondsToTicks(" 3.5 "));
    assertEquals(10, SignalTimeFormat.secondsToTicks(".5"));
    assertEquals(60, SignalTimeFormat.secondsToTicks("3."));
  }

  @Test
  void textThatIsNotATimeIsRefused() {
    for (String text : new String[]{"", " ", ".", ",", "abc", "-3", "1.2.3", "3s", "NaN", "1e3",
        "Infinity", "5d"}) {
      assertEquals(SignalTimeFormat.INVALID, SignalTimeFormat.secondsToTicks(text), text);
    }
  }
}

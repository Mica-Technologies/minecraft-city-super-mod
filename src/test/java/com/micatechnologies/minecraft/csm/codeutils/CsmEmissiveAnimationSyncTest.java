package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.resources.data.AnimationFrame;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import org.junit.jupiter.api.Test;

/**
 * Which animated emissive companions {@link CsmEmissiveAnimationSync} may hold to their base
 * texture's frame: only a pair that steps through the same frames for the same times, since the
 * base's place in its animation is copied to the companion as it is.
 */
class CsmEmissiveAnimationSyncTest {

  private static AnimationMetadataSection timing(int defaultTime, boolean interpolate,
      int... indexThenTime) {
    List<AnimationFrame> frames = new ArrayList<>();
    for (int i = 0; i < indexThenTime.length; i += 2) {
      frames.add(new AnimationFrame(indexThenTime[i], indexThenTime[i + 1]));
    }
    return new AnimationMetadataSection(frames, 16, 16, defaultTime, interpolate);
  }

  @Test
  void aFlashingSignAndItsGlowShareOneClock() {
    assertTrue(CsmEmissiveAnimationSync.sameTiming(timing(1, false, 0, 18, 1, 2), 2,
        timing(1, false, 0, 18, 1, 2), 2));
  }

  @Test
  void framesInOrderAtTheDefaultTimeShareOneClock() {
    assertTrue(CsmEmissiveAnimationSync.sameTiming(timing(3, false), 4, timing(3, false), 4));
  }

  @Test
  void differentTimesFramesOrCountsDoNot() {
    AnimationMetadataSection sign = timing(1, false, 0, 18, 1, 2);
    assertFalse(CsmEmissiveAnimationSync.sameTiming(sign, 2, timing(1, false, 0, 10, 1, 10), 2));
    assertFalse(CsmEmissiveAnimationSync.sameTiming(sign, 2, timing(1, false, 1, 18, 0, 2), 2));
    assertFalse(CsmEmissiveAnimationSync.sameTiming(sign, 2, timing(1, false), 2));
    assertFalse(CsmEmissiveAnimationSync.sameTiming(timing(3, false), 4, timing(3, false), 8));
    assertFalse(CsmEmissiveAnimationSync.sameTiming(timing(3, false), 4, timing(5, false), 4));
  }

  @Test
  void interpolatedOrStillTexturesAreLeftAlone() {
    assertFalse(CsmEmissiveAnimationSync.sameTiming(timing(3, true), 4, timing(3, true), 4));
    assertFalse(CsmEmissiveAnimationSync.sameTiming(timing(3, false), 1, timing(3, false), 1));
    assertFalse(CsmEmissiveAnimationSync.sameTiming(null, 2, timing(3, false), 2));
  }
}

package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** The daylight tint steps of signal heads: close to the true tint, and not all at once. */
class SignalTintBucketsTest {

  @Test
  void aStepIsNeverMoreThanHalfAStepFromTheTint() {
    for (float phase : new float[]{0.0f, 0.25f, 0.5f, 0.99f}) {
      for (int i = 0; i <= 1000; i++) {
        float tint = i / 1000.0f;
        int bucket = SignalTintBuckets.bucketFor(tint, phase);
        assertTrue(bucket >= 0 && bucket <= SignalTintBuckets.BUCKETS);
        assertEquals(tint, SignalTintBuckets.scaleOf(bucket, phase),
            0.5f / SignalTintBuckets.BUCKETS + 1.0e-4f);
      }
    }
  }

  @Test
  void phaseStaysWithinOneStep() {
    for (int x = -40; x < 40; x++) {
      float phase = SignalTintBuckets.phaseAt(new BlockPos(x, 70, -x * 3).toLong());
      assertTrue(phase >= 0.0f && phase < 1.0f);
    }
  }

  @Test
  void neighbouringHeadsStepAtDifferentMoments() {
    // A hundred heads through one step's worth of dusk: few may change on the same frame.
    float from = 0.5f;
    int frames = 100;
    int[] changes = new int[frames];
    Set<Integer> framesUsed = new HashSet<>();
    for (int head = 0; head < 100; head++) {
      float phase = SignalTintBuckets.phaseAt(new BlockPos(head * 4, 80, (head % 7) * 5).toLong());
      int last = SignalTintBuckets.bucketFor(from, phase);
      for (int frame = 0; frame < frames; frame++) {
        float tint = from + (frame + 1) / (float) (frames * SignalTintBuckets.BUCKETS);
        int now = SignalTintBuckets.bucketFor(tint, phase);
        if (now != last) {
          changes[frame]++;
          framesUsed.add(frame);
          last = now;
        }
      }
    }
    for (int count : changes) {
      assertTrue(count <= 10, "too many heads change on one frame: " + count);
    }
    assertTrue(framesUsed.size() > 40, "the changes are bunched: " + framesUsed.size());
  }
}

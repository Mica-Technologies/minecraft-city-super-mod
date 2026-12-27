package com.micatechnologies.minecraft.csm.lighting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.lighting.LinearLightRun.Next;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Every segment of a linear light run finds the same run, whatever its length: segments that
 * disagreed about it used to switch each other on and off for ever.
 */
class LinearLightRunTest {

  /** The run seen from x = {@code from} in a line of {@code length} segments from x = 0. */
  private static LinearLightRun seenFrom(int from, int length, int loadedTo) {
    return LinearLightRun.walk(new BlockPos(from, 70, 5), EnumFacing.EAST, (at, side) -> {
      int x = at.getX() + side.getXOffset();
      return x >= loadedTo ? Next.UNLOADED : x >= 0 && x < length ? Next.JOINED : Next.END;
    });
  }

  private static LinearLightRun seenFrom(int from, int length) {
    return seenFrom(from, length, Integer.MAX_VALUE);
  }

  @Test
  void everySegmentSeesTheWholeRun() {
    for (int length : new int[]{1, 2, 64, 65, 66, 130, LinearLightRun.MAX_SEGMENTS}) {
      Set<BlockPos> whole = new HashSet<>(seenFrom(0, length).getSegments());
      assertEquals(length, whole.size());
      for (int from = 0; from < length; from++) {
        LinearLightRun run = seenFrom(from, length);
        assertTrue(run.isComplete());
        assertEquals(length, run.getSegments().size());
        assertEquals(new BlockPos(from, 70, 5), run.getSegments().get(0));
        assertEquals(whole, new HashSet<>(run.getSegments()), length + " from " + from);
      }
    }
  }

  @Test
  void inARunTooLongEverySegmentIsAlone() {
    int length = LinearLightRun.MAX_SEGMENTS + 1;
    for (int from : new int[]{0, 1, 200, length / 2, length - 2, length - 1}) {
      LinearLightRun run = seenFrom(from, length);
      assertEquals(1, run.getSegments().size(), "from " + from);
      assertEquals(new BlockPos(from, 70, 5), run.getSegments().get(0));
    }
  }

  @Test
  void aRunIntoAnUnloadedChunkIsNotComplete() {
    LinearLightRun run = seenFrom(3, 40, 16);
    assertEquals(16, run.getSegments().size());
    assertFalse(run.isComplete());
  }
}

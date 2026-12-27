package com.micatechnologies.minecraft.csm.lighting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * The segments of one linear light run, walked from any of them to both its real ends.
 *
 * <p>Every segment of a run must see the same segments. If each saw only a window of the run
 * around itself, two segments could disagree about whether the run is powered and switch each
 * other on and off without end. So a run longer than {@link #MAX_SEGMENTS} is not walked in
 * part: from any segment of it the answer is that segment alone.</p>
 *
 * @since 2026.12
 */
final class LinearLightRun {

  /** The longest run that is switched as one fixture. */
  static final int MAX_SEGMENTS = 512;

  /** What is beside a segment. */
  enum Next {
    /** Another segment of the run. */
    JOINED,
    /** The end of the run. */
    END,
    /** A chunk that is not loaded: the run may go on in it. */
    UNLOADED
  }

  /** Asks what is beside a segment. */
  interface Neighbors {

    Next next(BlockPos segment, EnumFacing side);
  }

  private final List<BlockPos> segments;
  private final boolean complete;

  private LinearLightRun(List<BlockPos> segments, boolean complete) {
    this.segments = segments;
    this.complete = complete;
  }

  /**
   * Walks the run through {@code from}.
   *
   * @param from      a segment
   * @param facing    either direction along the run
   * @param neighbors what is beside a segment
   */
  static LinearLightRun walk(BlockPos from, EnumFacing facing, Neighbors neighbors) {
    List<BlockPos> out = new ArrayList<>();
    out.add(from);
    boolean complete = true;
    for (EnumFacing side : new EnumFacing[]{facing, facing.getOpposite()}) {
      BlockPos at = from;
      Next next = neighbors.next(at, side);
      while (next == Next.JOINED) {
        if (out.size() == MAX_SEGMENTS) {
          return new LinearLightRun(Collections.singletonList(from), true);
        }
        at = at.offset(side);
        out.add(at);
        next = neighbors.next(at, side);
      }
      if (next == Next.UNLOADED) {
        complete = false;
      }
    }
    return new LinearLightRun(out, complete);
  }

  /** The segments, the one the walk began at first. */
  List<BlockPos> getSegments() {
    return segments;
  }

  /** Whether both ends were found: {@code false} if the run goes into an unloaded chunk. */
  boolean isComplete() {
    return complete;
  }
}

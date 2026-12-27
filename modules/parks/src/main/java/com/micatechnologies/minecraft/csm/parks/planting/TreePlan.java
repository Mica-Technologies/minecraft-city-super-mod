package com.micatechnologies.minecraft.csm.parks.planting;

import com.micatechnologies.minecraft.csm.parks.trees.TreeLogWidth;
import com.micatechnologies.minecraft.csm.parks.trees.TreeWood;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * A tree as a generator lays it out, before any block is placed: which part goes in each cell,
 * relative to the base of the trunk. Parts are named, not block states, so a plan can be grown and
 * tested without a running game; {@code ItemTreePlantingTool} resolves them when it plants.
 *
 * <p>Logs win over leaves, and leaves over hanging moss; a log never replaces a log already
 * placed, so the trunk laid first keeps its width where a limb leaves it.</p>
 *
 * @since 2026.9
 */
public final class TreePlan {

  /** What a cell holds. */
  public enum Kind {
    LOG, LEAVES, HANGING,
    /** A thin covering on the ground under the tree: fallen petals. Placed last, never felled. */
    COVER
  }

  /** One cell's part. */
  public static final class Part {

    public final Kind kind;
    /** Block registry name (without namespace). */
    public final String block;
    /** Logs only: the axis the bark runs along. */
    public final EnumFacing.Axis axis;

    Part(Kind kind, String block, EnumFacing.Axis axis) {
      this.kind = kind;
      this.block = block;
      this.axis = axis;
    }
  }

  private final Map<BlockPos, Part> parts = new LinkedHashMap<>();
  private int trimmed;
  private boolean noRoom;

  /** Lays a log, unless a log is already there. Replaces leaves or moss. */
  public void log(BlockPos pos, TreeWood wood, TreeLogWidth width, EnumFacing.Axis axis) {
    Part there = parts.get(pos);
    if (there != null && there.kind == Kind.LOG) {
      return;
    }
    parts.put(pos, new Part(Kind.LOG, "tree_log_" + wood.getId() + "_" + width.getId(), axis));
  }

  /** Lays leaves where there is nothing, or only moss. */
  public void leaves(BlockPos pos, String block) {
    Part there = parts.get(pos);
    if (there == null || there.kind == Kind.HANGING) {
      parts.put(pos, new Part(Kind.LEAVES, block, null));
    }
  }

  /** Lays a ground cover where there is nothing. */
  public void cover(BlockPos pos, String block) {
    parts.putIfAbsent(pos, new Part(Kind.COVER, block, null));
  }

  /** Hangs moss where there is nothing. */
  public void hanging(BlockPos pos, String block) {
    parts.putIfAbsent(pos, new Part(Kind.HANGING, block, null));
  }

  public Part get(BlockPos pos) {
    return parts.get(pos);
  }

  public boolean isEmpty(BlockPos pos) {
    return !parts.containsKey(pos);
  }

  public Map<BlockPos, Part> parts() {
    return parts;
  }

  /** Counts a cell the tree would have grown into, had something not been in the way. */
  void trim() {
    trimmed++;
  }

  /** Counts {@code n} cells pruned at once (the rest of a limb cut back). */
  void trimCount(int n) {
    trimmed += n;
  }

  /** How many logs the tree has, which is what planting it costs in survival. */
  public int countLogs() {
    int logs = 0;
    for (Part part : parts.values()) {
      if (part.kind == Kind.LOG) {
        logs++;
      }
    }
    return logs;
  }

  /** How many cells the tree was pruned back from, because something was in the way. */
  public int getTrimmed() {
    return trimmed;
  }

  /** Marks the tree as not plantable: its trunk could not grow to its shortest clear height. */
  void noRoom() {
    noRoom = true;
  }

  /** Whether there was no room for the trunk, so nothing should be planted. */
  public boolean hasNoRoom() {
    return noRoom;
  }
}

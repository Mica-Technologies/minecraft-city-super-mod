package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.function.IntPredicate;
import java.util.function.Supplier;

/**
 * Chooses which way an item leaves a routing cell (a splitter, a diverter, a screening machine).
 * Asked once for each item as it enters the cell, on the server only; the answer is kept on the
 * item until it leaves, so an item is never routed twice by one pass.
 *
 * @since 2026.12
 */
public interface ConveyorRouter {

  /**
   * Chooses an exit.
   *
   * @param key       the item, built only when a router needs it
   * @param straight  the cell's straight-on direction
   * @param available whether an exit leads anywhere (a conveyor or an inventory beyond it)
   *
   * @return the exit direction
   */
  int route(Supplier<ConveyorItemKey> key, int straight, IntPredicate available);

  /**
   * A splitter: items leave by its left, straight and right exits in turn, skipping an exit that
   * leads nowhere. Round-robin over the exits that are there, so two outputs alternate one item
   * each and three take one in three. The turn it is on is saved with the splitter.
   */
  final class Splitter implements ConveyorRouter {

    private int next;

    public int getNext() {
      return next;
    }

    public void setNext(int next) {
      this.next = Math.floorMod(next, 3);
    }

    @Override
    public int route(Supplier<ConveyorItemKey> key, int straight, IntPredicate available) {
      int[] exits = {ConveyorDirs.left(straight), straight, ConveyorDirs.right(straight)};
      for (int k = 0; k < 3; k++) {
        int slot = (next + k) % 3;
        if (available.test(exits[slot])) {
          next = (slot + 1) % 3;
          return exits[slot];
        }
      }
      return straight;
    }
  }

  /**
   * A diverter or screening machine: an item its filter matches leaves by the divert side (left
   * or right of straight on), if that exit leads anywhere; everything else goes straight on.
   */
  final class Diverter implements ConveyorRouter {

    private final ConveyorFilter filter = new ConveyorFilter();
    private boolean divertRight;

    public ConveyorFilter getFilter() {
      return filter;
    }

    public boolean isDivertRight() {
      return divertRight;
    }

    public void setDivertRight(boolean divertRight) {
      this.divertRight = divertRight;
    }

    /** The side matching items leave by, for an item going {@code straight}. */
    public int divertDir(int straight) {
      return divertRight ? ConveyorDirs.right(straight) : ConveyorDirs.left(straight);
    }

    @Override
    public int route(Supplier<ConveyorItemKey> key, int straight, IntPredicate available) {
      if (!filter.isEmpty() && filter.matches(key.get())) {
        int side = divertDir(straight);
        if (available.test(side)) {
          return side;
        }
      }
      return straight;
    }
  }
}

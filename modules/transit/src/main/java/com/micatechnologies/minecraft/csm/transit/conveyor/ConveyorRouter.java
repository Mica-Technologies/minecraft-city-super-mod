package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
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
   * A diverter, screening machine, swing-arm or pop-up diverter, right-angle transfer or tag
   * reader: an item its filter matches, or whose destination tag it lists, leaves by the divert
   * side (left or right of straight on), if that exit leads anywhere; so does every item while
   * it is forced (powered, for the pieces whose redstone fires them). Everything else goes
   * straight on.
   */
  final class Diverter implements ConveyorRouter {

    private final ConveyorFilter filter = new ConveyorFilter();
    private final Set<String> destinations = new LinkedHashSet<>();
    private boolean divertRight;
    private boolean forced;

    /** The destination codes it sends off ({@link BagTags}), for a tag reader. */
    public Set<String> getDestinations() {
      return Collections.unmodifiableSet(destinations);
    }

    public void setDestinations(Collection<String> codes) {
      destinations.clear();
      for (String c : codes) {
        String n = BagTags.normalize(c);
        if (n != null && destinations.size() < BagTags.MAX_CODES) {
          destinations.add(n);
        }
      }
    }

    public boolean isForced() {
      return forced;
    }

    /** Whether every item goes off to the side (its redstone is on). */
    public void setForced(boolean forced) {
      this.forced = forced;
    }

    /** Whether an item is one to send off to the side. */
    public boolean matches(Supplier<ConveyorItemKey> key) {
      if (forced) {
        return true;
      }
      if (!destinations.isEmpty() && destinations.contains(key.get().destination)) {
        return true;
      }
      return !filter.isEmpty() && filter.matches(key.get());
    }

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
      if (matches(key)) {
        int side = divertDir(straight);
        if (available.test(side)) {
          return side;
        }
      }
      return straight;
    }
  }
}

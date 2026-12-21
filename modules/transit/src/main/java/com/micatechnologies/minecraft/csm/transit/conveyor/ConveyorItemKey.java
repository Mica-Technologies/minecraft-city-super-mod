package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.Collections;
import java.util.Set;

/**
 * What a filter needs to know about an item, without the item: its registry name, metadata, the
 * mod that adds it and its ore dictionary names. Built from an {@code ItemStack} by the world
 * side ({@link ConveyorWorld#keyOf}) and by hand in the tests.
 *
 * @since 2026.12
 */
public final class ConveyorItemKey {

  public final String itemId;
  public final int meta;
  public final String modId;
  public final Set<String> oreNames;
  /** Its destination tag ({@link BagTags}), or empty for none. */
  public final String destination;

  /**
   * An item's key.
   *
   * @param itemId   its registry name, {@code modid:path}
   * @param meta     its metadata (damage)
   * @param oreNames its ore dictionary names, none for an empty set
   */
  public ConveyorItemKey(String itemId, int meta, Set<String> oreNames) {
    this(itemId, meta, oreNames, "");
  }

  /** An item's key with its destination tag (empty for none). */
  public ConveyorItemKey(String itemId, int meta, Set<String> oreNames, String destination) {
    this.destination = destination == null ? "" : destination;
    this.itemId = itemId == null ? "" : itemId;
    this.meta = meta;
    int colon = this.itemId.indexOf(':');
    this.modId = colon < 0 ? "minecraft" : this.itemId.substring(0, colon);
    this.oreNames = oreNames == null ? Collections.emptySet() : oreNames;
  }

  @Override
  public String toString() {
    return itemId + "@" + meta;
  }
}

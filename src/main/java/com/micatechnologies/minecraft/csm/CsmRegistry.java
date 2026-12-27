package com.micatechnologies.minecraft.csm;

import com.micatechnologies.minecraft.csm.codeutils.ICsmRetiringBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.item.Item;

/**
 * Registry utility class for the City Super Mod.
 *
 * @version 1.1
 * @since 2.0
 * @since 2023.2.1
 */
public class CsmRegistry {

  /**
   * The map of blocks registered with the mod.
   *
   * <p>Insertion-ordered on purpose. Blocks are handed to Forge in this map's iteration order
   * (see {@code Csm#registerBlocks}), and a creative tab renders its contents by walking the item
   * registry in registration order. Iteration order is therefore the order blocks appear in the
   * creative inventory, and insertion order is the order in which the {@link
   * com.micatechnologies.minecraft.csm.codeutils.CsmTab} subclasses call {@code initTabBlock}. A
   * plain {@code HashMap} here scattered every tab into hash-bucket order.</p>
   *
   * @since 1.0
   */
  private static final Map<String, Block> BLOCKS = new LinkedHashMap<>();

  /**
   * The map of items registered with the mod, keyed by registry name.
   *
   * <p>Insertion-ordered for the same reason as {@link #BLOCKS}: this map's iteration order is the
   * creative inventory display order. Each block's {@code ItemBlock} is inserted from the block's
   * constructor, so item order tracks block order.</p>
   *
   * @since 1.0
   */
  private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

  private static final List<ICsmTileEntityProvider> TILE_ENTITY_PROVIDERS = new ArrayList<>();


  /**
   * Returns the map of blocks registered with the mod.
   *
   * @return The map of blocks registered with the mod.
   *
   * @since 1.0
   */
  public static Map<String, Block> getBlocksMap() {
    return BLOCKS;
  }

  /**
   * Returns the list of blocks registered with the mod.
   *
   * @return The list of blocks registered with the mod.
   *
   * @since 1.0
   */
  public static Collection<Block> getBlocks() {
    return BLOCKS.values();
  }

  /**
   * Returns the block registered with the mod that is of the specified class.
   *
   * @param blockId The ID of the block to return.
   *
   * @return The block registered with the mod that is of the specified class.
   *
   * @since 1.0
   */
  public static Block getBlock(String blockId) {
    // Keys are always stored in namespaced format ("csm:blockname"). If the caller already
    // provides a namespaced key, use it directly; otherwise prepend the mod namespace.
    if (blockId.contains(":")) {
      return BLOCKS.get(blockId);
    }
    return BLOCKS.get(CsmConstants.MOD_NAMESPACE + ":" + blockId);
  }

  /**
   * Returns the list of items registered with the mod.
   *
   * @return The list of items registered with the mod.
   *
   * @since 1.0
   */
  public static Collection<Item> getItems() {
    return ITEMS.values();
  }

  /**
   * Returns the item registered with the mod under the given ID. Accepts either a namespaced
   * ID ({@code "csm:fareticket"}) or a bare item name ({@code "fareticket"}); bare names are
   * prefixed with the mod namespace before lookup. Returns {@code null} if no item is
   * registered under the resolved key.
   *
   * @since 2026.5
   */
  public static Item getItem(String itemId) {
    if (itemId.contains(":")) {
      return ITEMS.get(itemId);
    }
    return ITEMS.get(CsmConstants.MOD_NAMESPACE + ":" + itemId);
  }

  /** What failed to build or register so far, one line each. */
  private static final List<String> FAILURES = new ArrayList<>();

  /** The first failure's cause, attached to the exception {@link #throwOnFailures} raises. */
  private static Throwable firstFailure;

  /**
   * Notes that a block, item or tile entity could not be built or registered. The loading phase
   * carries on so that every failure is found, and {@link #throwOnFailures} then stops the game.
   *
   * @param what  the thing that failed
   * @param cause why
   */
  public static void reportFailure(String what, Throwable cause) {
    Throwable root = cause;
    while (root.getCause() != null && root.getCause() != root) {
      root = root.getCause();
    }
    FAILURES.add(what + ": " + root);
    if (firstFailure == null) {
      firstFailure = cause;
    }
  }

  /**
   * Stops loading if anything failed. A game that started with blocks missing would drop them, or
   * their saved contents, from every world opened in it.
   *
   * @param phase what was being registered, for the message
   *
   * @throws IllegalStateException listing every failure, if there was one
   */
  public static void throwOnFailures(String phase) {
    if (FAILURES.isEmpty()) {
      return;
    }
    String message = FAILURES.size() + " of the mod's " + phase + " could not be registered; the"
        + " game stops here so that no world is opened without them:\n  "
        + String.join("\n  ", FAILURES);
    Throwable cause = firstFailure;
    FAILURES.clear();
    firstFailure = null;
    throw new IllegalStateException(message, cause);
  }

  public static List<ICsmTileEntityProvider> getTileEntityProviders() {
    return Collections.unmodifiableList(TILE_ENTITY_PROVIDERS);
  }

  /**
   * Registers a block with the mod.
   *
   * @param block The block to register.
   *
   * @since 1.0
   */
  public static void registerBlock(Block block) {
    // Use the block's registry name as the key
    String key = block.getRegistryName() != null
        ? block.getRegistryName().toString()
        : block.getTranslationKey();

    // Check if the block is already registered.
    if (BLOCKS.containsKey(key)) {
      throw new IllegalArgumentException(
          "Block with registry name " + key + " already registered.");
    }

    // Set block tick randomly if it is a retiring block
    if (block instanceof ICsmRetiringBlock) {
      block.setTickRandomly(true);
    }

    if (block instanceof ICsmTileEntityProvider) {
      TILE_ENTITY_PROVIDERS.add((ICsmTileEntityProvider) block);
    }

    BLOCKS.put(key, block);
  }

  /**
   * Registers an item with the mod.
   *
   * @param item The item to register.
   *
   * @since 1.0
   */
  public static void registerItem(Item item) {
    String key = item.getRegistryName() != null
        ? item.getRegistryName().toString()
        : item.getTranslationKey();

    // Check if the item is already registered.
    if (ITEMS.containsKey(key)) {
      throw new IllegalArgumentException("Item with registry name " + key + " already registered.");
    }

    ITEMS.put(key, item);
  }
}

package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.World;

/**
 * The radios standing in each loaded world, so the server asks a short list which of them hear a
 * transmission and a client which of them play broadcast FM, instead of searching the world.
 * Tile entities join in {@code onLoad} and leave when invalidated or unloaded; worlds are weak
 * keys, so a world that is gone takes its list with it. Each side keeps its own.
 *
 * @since 2026.12
 */
public final class RadioRegistry {

  private static final Map<World, Set<TileEntityRadio>> RADIOS = new WeakHashMap<>();

  private RadioRegistry() {
  }

  static synchronized void add(TileEntityRadio radio) {
    World world = radio.getWorld();
    if (world != null) {
      RADIOS.computeIfAbsent(world, w -> Collections.newSetFromMap(new IdentityHashMap<>()))
          .add(radio);
    }
  }

  static synchronized void remove(TileEntityRadio radio) {
    World world = radio.getWorld();
    Set<TileEntityRadio> set = world == null ? null : RADIOS.get(world);
    if (set != null) {
      set.remove(radio);
    }
  }

  /** The radios standing in a world, still valid. */
  public static synchronized List<TileEntityRadio> standing(World world) {
    Set<TileEntityRadio> set = RADIOS.get(world);
    if (set == null) {
      return Collections.emptyList();
    }
    List<TileEntityRadio> out = new ArrayList<>(set.size());
    for (TileEntityRadio radio : set) {
      if (!radio.isInvalid()) {
        out.add(radio);
      }
    }
    return out;
  }
}

package com.micatechnologies.minecraft.csm.signage;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Which of a set of things kept in memory should go: over a budget, the least recently used, but
 * only once it has not been used for a while. Something drawn every frame is therefore never
 * dropped just to be made again on the next one, unless the hard limit is passed too.
 *
 * <p>Pure Java; it only decides. The caller frees what {@link #next} names.</p>
 *
 * @param <K> what names a thing
 *
 * @since 2026.12
 */
public final class IdleBudget<K> {

  private static final class Held {
    long size;
    long used;
  }

  private final long budget;
  private final long hardLimit;
  private final long idleMillis;
  /** Least recently used first. */
  private final LinkedHashMap<K, Held> held = new LinkedHashMap<>(16, 0.75f, true);
  private long total;

  /**
   * @param budget     the size to stay under when anything is idle
   * @param hardLimit  the size to stay under whether anything is idle or not
   * @param idleMillis how long a thing must be unused to go
   */
  public IdleBudget(long budget, long hardLimit, long idleMillis) {
    this.budget = budget;
    this.hardLimit = hardLimit;
    this.idleMillis = idleMillis;
  }

  /** Records a use of {@code key}, which takes {@code size}; adds it if it is new. */
  public void use(K key, long size, long now) {
    Held h = held.get(key);
    if (h == null) {
      h = new Held();
      held.put(key, h);
    }
    total += size - h.size;
    h.size = size;
    h.used = now;
  }

  /** Records a use of {@code key} if it is held. */
  public void touch(K key, long now) {
    Held h = held.get(key);
    if (h != null) {
      h.used = now;
    }
  }

  /** Stops counting {@code key}. */
  public void remove(K key) {
    Held h = held.remove(key);
    if (h != null) {
      total -= h.size;
    }
  }

  /** The size of everything held. */
  public long total() {
    return total;
  }

  /**
   * Stops counting the next thing to drop, and names it. Call until it returns {@code null}.
   *
   * @return what to free, or {@code null} if everything may stay
   */
  @Nullable
  public K next(long now) {
    if (total <= budget || held.isEmpty()) {
      return null;
    }
    Iterator<Map.Entry<K, Held>> oldest = held.entrySet().iterator();
    Map.Entry<K, Held> e = oldest.next();
    if (total <= hardLimit && now - e.getValue().used < idleMillis) {
      return null;
    }
    K key = e.getKey();
    total -= e.getValue().size;
    oldest.remove();
    return key;
  }
}

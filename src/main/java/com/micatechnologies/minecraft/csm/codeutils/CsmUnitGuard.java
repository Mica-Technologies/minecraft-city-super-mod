package com.micatechnologies.minecraft.csm.codeutils;

/**
 * Says whether a structure of several blocks is taking itself apart (or being put together) on
 * this thread, so that a cell's own {@code breakBlock} does not start the same work again.
 *
 * @since 2026.12
 */
public final class CsmUnitGuard {

  private final ThreadLocal<Boolean> active = ThreadLocal.withInitial(() -> false);

  /** Whether {@link #run} is under way on this thread. */
  public boolean isActive() {
    return active.get();
  }

  /**
   * Does {@code work} with the guard up, and puts the guard back as it was, whatever happens.
   *
   * @param work what to do
   */
  public void run(Runnable work) {
    boolean before = active.get();
    active.set(true);
    try {
      work.run();
    } finally {
      active.set(before);
    }
  }
}

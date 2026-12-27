package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;

/**
 * A constructor argument that a superclass constructor has to see before this class can store it.
 *
 * <p>{@code Block}'s constructor asks a block for its state container and whether it is opaque,
 * and ours for its registry name, all before the block's own fields are assigned. A block that
 * answers from a constructor argument keeps the argument here for as long as that takes. A
 * registry name alone needs none of this: pass it to {@link AbstractBlock}'s or
 * {@link AbstractItem}'s constructor.</p>
 *
 * <pre>
 * private static final CsmPending&lt;Kind&gt; KIND = new CsmPending&lt;&gt;();
 *
 * BlockExample(String registryName, Kind kind) {
 *   super(registryName, KIND.stash(kind, Material.IRON));
 *   this.kind = kind;
 *   KIND.clear();
 * }
 *
 * Kind getKind() { return KIND.resolve(kind); }
 * </pre>
 *
 * @param <T> the argument's type
 *
 * @since 2026.12
 */
public final class CsmPending<T> {

  /** Per thread, so that two clients or a test running beside the game cannot mix them up. */
  private final ThreadLocal<T> pending = new ThreadLocal<>();

  /**
   * Keeps a value until {@link #clear}. Called inside the {@code super(...)} call, so it hands
   * back one of that call's own arguments.
   *
   * @param value    the value to keep
   * @param argument the argument to pass to the superclass constructor
   *
   * @return {@code argument}
   */
  public <A> A stash(@Nullable T value, A argument) {
    pending.set(value);
    return argument;
  }

  /**
   * The value, whether or not the constructor has stored it yet.
   *
   * @param field the block's own field
   *
   * @return {@code field}, or the kept value while that is still {@code null}
   */
  @Nullable
  public T resolve(@Nullable T field) {
    return field != null ? field : pending.get();
  }

  /** Forgets the value, once the field holds it. */
  public void clear() {
    pending.remove();
  }
}

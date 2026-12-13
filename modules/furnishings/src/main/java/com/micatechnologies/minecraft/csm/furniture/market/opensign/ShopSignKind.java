package com.micatechnologies.minecraft.csm.furniture.market.opensign;

/**
 * What a shop window sign does (#423).
 *
 * @since 2026.12
 */
public enum ShopSignKind {

  /** A neon or LED OPEN sign: lit or dark, switched by a click or by redstone. */
  LIT(true, false),
  /** A flip card, OPEN one side and CLOSED the other: turned by a click or by redstone. */
  FLIP(false, true),
  /** A printed card that does nothing (store hours). */
  PRINTED(false, true);

  private final boolean switchable;
  private final boolean card;

  ShopSignKind(boolean lit, boolean card) {
    this.switchable = lit;
    this.card = card;
  }

  /** Whether it lights up. */
  public boolean lights() {
    return switchable;
  }

  /** Whether it is a card, which can be hung on a door's glass. */
  public boolean card() {
    return card;
  }

  /** Whether a click or redstone changes it. */
  public boolean changes() {
    return this != PRINTED;
  }
}

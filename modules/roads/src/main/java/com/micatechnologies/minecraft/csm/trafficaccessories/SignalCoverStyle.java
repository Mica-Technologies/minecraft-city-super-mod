package com.micatechnologies.minecraft.csm.trafficaccessories;

/**
 * What the dynamic signal cover looks like: the fitted panel cover it has always been, or one of
 * the two things a crew actually reaches for when a head is not in service yet, a bin bag.
 *
 * <p>Saved on the cover's tile entity by ordinal, so a style is only ever added at the end.</p>
 */
public enum SignalCoverStyle {

  /** The fitted cover: a face plate and four wrap panels in the cover's colour scheme. */
  PANEL("Fitted Cover"),

  /** One bag pulled over the whole head and tied off between the sections and underneath. */
  BAG("Trash Bag"),

  /** A bag over each section's visor, tied round its base, with the housing left showing. */
  SECTION_BAGS("Bagged Sections");

  private final String friendlyName;

  SignalCoverStyle(String friendlyName) {
    this.friendlyName = friendlyName;
  }

  /** @return the name shown to the player */
  public String getFriendlyName() {
    return friendlyName;
  }

  /** @return the next style, wrapping at the end */
  public SignalCoverStyle next() {
    return values()[(ordinal() + 1) % values().length];
  }

  /** The style saved as {@code ordinal}, or the fitted cover for one this version lacks. */
  public static SignalCoverStyle fromOrdinal(int ordinal) {
    return ordinal < 0 || ordinal >= values().length ? PANEL : values()[ordinal];
  }

  /**
   * What a bagged cover is tied on with. Saved by ordinal, so one is only ever added at the end.
   */
  public enum Tie {

    /** Black tape: barely a shade off the bag, wide and flat. */
    BLACK_TAPE("Black Tape", 0.17f, 0.17f, 0.18f, 1.3f, 0.12f),

    /** A red bungee cord: thin, round and standing off the bag. */
    RED_BUNGEE("Red Bungee", 0.72f, 0.07f, 0.06f, 0.6f, 0.32f),

    /** A yellow ratchet strap: flat webbing. */
    YELLOW_STRAP("Yellow Strap", 0.90f, 0.72f, 0.06f, 1.0f, 0.16f);

    private final String friendlyName;

    /** The tie's colour. */
    public final float red, green, blue;

    /** How wide the tie is along the head, in model units. */
    public final float width;

    /** How far it stands off the bag, in model units. */
    public final float proud;

    Tie(String friendlyName, float red, float green, float blue, float width, float proud) {
      this.friendlyName = friendlyName;
      this.red = red;
      this.green = green;
      this.blue = blue;
      this.width = width;
      this.proud = proud;
    }

    /** @return the name shown to the player */
    public String getFriendlyName() {
      return friendlyName;
    }

    /** @return the next tie, wrapping at the end */
    public Tie next() {
      return values()[(ordinal() + 1) % values().length];
    }

    /** The tie saved as {@code ordinal}, or black tape for one this version lacks. */
    public static Tie fromOrdinal(int ordinal) {
      return ordinal < 0 || ordinal >= values().length ? BLACK_TAPE : values()[ordinal];
    }
  }
}

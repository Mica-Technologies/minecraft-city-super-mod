package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

/**
 * A symbol a guide sign row sets beside its legend: the bicycle of the MUTCD bicycle destination
 * signs (D1-1b to D1-3c beside each destination, D2-1a to D2-3a once, oversized, over the list).
 *
 * <p>Each symbol is white on transparency in one cell of the shared sign atlas, stretched to fill
 * the cell; {@link #getAspect()} is its true width over height, which the renderer restores. The
 * artwork and the aspect are written by {@code dev-env-utils/scripts/gen_guide_sign_symbols.py}
 * (its {@code --check} compares the aspect here with the drawing's).
 *
 * <p><b>Append-only: ordinals are serialized</b> (an element's {@code symbolType}).
 */
public enum GuideSignSymbolType {
  BICYCLE(6, 10, 1.748f, "Bicycle");

  private final int atlasCol;
  private final int atlasRow;
  private final float aspect;
  private final String friendlyName;

  GuideSignSymbolType(int atlasCol, int atlasRow, float aspect, String friendlyName) {
    this.atlasCol = atlasCol;
    this.atlasRow = atlasRow;
    this.aspect = aspect;
    this.friendlyName = friendlyName;
  }

  public int getAtlasCol() {
    return atlasCol;
  }

  public int getAtlasRow() {
    return atlasRow;
  }

  /** Width over height of the symbol as drawn, which its square atlas cell does not keep. */
  public float getAspect() {
    return aspect;
  }

  public String getFriendlyName() {
    return friendlyName;
  }

  public GuideSignSymbolType next() {
    GuideSignSymbolType[] vals = values();
    return vals[(ordinal() + 1) % vals.length];
  }

  public static GuideSignSymbolType fromOrdinal(int value) {
    GuideSignSymbolType[] vals = values();
    if (value < 0 || value >= vals.length) {
      return BICYCLE;
    }
    return vals[value];
  }
}

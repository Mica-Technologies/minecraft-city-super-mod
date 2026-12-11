package com.micatechnologies.minecraft.csm.trafficsignals;

import java.util.ArrayList;
import java.util.List;

/**
 * The sign plates a US crosswalk push button (Campbell Guardian, Polara iN2, PedSafety) can
 * carry above its button, in the order the Signal Configuration Tool cycles them.
 *
 * <p>{@link #ORIGINAL} is the plate the buttons always had, the hand-drawn R10-3e family the
 * blockstates name; every other is drawn from its 2024 Standard Highway Signs drawing by
 * {@code dev-env-utils/scripts/gen_push_button_plates.py}, which names its textures after
 * {@link #getTexture(int)}. A plate is not a block state: the button's tile entity keeps it,
 * the block hands it to the model as an unlisted property, and {@code PushButtonPlateModels}
 * swaps the plate's quads onto its texture, so the plates add no baked variants.</p>
 *
 * <p>The ordinal is what the tile entity saves: add a plate at the end only. The tool cycles in
 * {@link #CYCLE} order instead, so a plate added late can still sit beside its family.</p>
 *
 * <p>The street-name plates (R10-3f to R10-3i) end PUSH BUTTON TO CROSS with the name of the
 * street the button crosses. Their faces have the drawing's sample name painted out, and the
 * button's renderer draws the name the player typed in its place
 * ({@code TileEntityTrafficSignalAPSRenderer}). Where it goes is measured from the drawing by the
 * generator, which prints these numbers ({@code --fragments}) and fails its {@code --check} if
 * they drift: the name's centre, its cap height and the widest it may run, as fractions of the
 * face (0 at the face's left and top edges as the reader sees it, 1 at its right and bottom).</p>
 *
 * @since 2026.12
 */
public enum PushButtonPlate {

  ORIGINAL(null, "R10-3e (original)", true),
  R10_3("r10-3", "R10-3 PUSH BUTTON FOR (walking person)", true),
  R10_3A("r10-3a", "R10-3a PUSH BUTTON TO CROSS STREET", true),
  R10_3B("r10-3b", "R10-3b walk interval legend", true),
  R10_3C("r10-3c", "R10-3c WALK / DONT WALK legend", true),
  R10_3D("r10-3d", "R10-3d walk interval legend, to median", true),
  R10_3E("r10-3e", "R10-3e countdown legend (2024 drawing)", true),
  R10_4("r10-4", "R10-4 PUSH BUTTON FOR GREEN", true),
  R10_4A("r10-4a", "R10-4a PUSH BUTTON TO CROSS STREET WAIT FOR GREEN", true),
  R10_24("r10-24", "R10-24 bicycle PUSH BUTTON FOR GREEN LIGHT", false),
  R10_25("r10-25", "R10-25 PUSH BUTTON FOR WARNING LIGHTS", false),
  R10_26("r10-26", "R10-26 bicycle PUSH BUTTON FOR GREEN LIGHT (arrow)", true),
  R10_3F("r10-3f", "R10-3f walk interval legend, street name", 0.5005f, 0.8932f, 0.0372f,
      0.7452f),
  R10_3G("r10-3g", "R10-3g WALK / DONT WALK legend, street name", 0.5005f, 0.8932f, 0.0372f,
      0.7452f),
  R10_3H("r10-3h", "R10-3h walk interval legend to median, street name", 0.5005f, 0.8932f,
      0.0372f, 0.7452f),
  R10_3I("r10-3i", "R10-3i countdown legend, street name", 0.5005f, 0.9054f, 0.0372f,
      0.7082f);

  /** The texture folder every plate face is in. */
  public static final String TEXTURE_FOLDER = "csm:blocks/trafficsignals/shared_textures/";

  /**
   * How much wider than drawn the face shows a street-name drawing, which it stretches over the
   * plate's 7 x 9 face: the typed name is widened as much, to match the words around it.
   */
  public static final float NAME_STRETCH = 1.295f;

  /** The street-name drawings' lettering colour, 0xRRGGBB. */
  public static final int NAME_INK = 0x141414;

  /** The order the configuration tool cycles the plates in: the R10-3 family together. */
  private static final PushButtonPlate[] CYCLE = {ORIGINAL, R10_3, R10_3A, R10_3B, R10_3C,
      R10_3D, R10_3E, R10_3F, R10_3G, R10_3H, R10_3I, R10_4, R10_4A, R10_24, R10_25, R10_26};

  /** The start of the original plate's texture names, which every other plate replaces. */
  public static final String ORIGINAL_TEXTURE_PREFIX = TEXTURE_FOLDER + "mutcd_r10-3e";

  /** The texture name suffix for each arrow orientation, 0 left, 1 right, 2 both, 3 none. */
  private static final String[] ARROW_SUFFIXES = {"_l", "_r", "_lr", "_none"};

  private static final PushButtonPlate[] VALUES = values();

  private final String code;
  private final String friendlyName;
  private final boolean hasArrow;
  private final boolean streetName;
  private final float nameCentreX;
  private final float nameCentreY;
  private final float nameCap;
  private final float nameMaxWidth;

  PushButtonPlate(String code, String friendlyName, boolean hasArrow) {
    this.code = code;
    this.friendlyName = friendlyName;
    this.hasArrow = hasArrow;
    this.streetName = false;
    this.nameCentreX = 0;
    this.nameCentreY = 0;
    this.nameCap = 0;
    this.nameMaxWidth = 0;
  }

  /** A street-name plate, always with an arrow: the numbers are fractions of the face. */
  PushButtonPlate(String code, String friendlyName, float nameCentreX, float nameCentreY,
      float nameCap, float nameMaxWidth) {
    this.code = code;
    this.friendlyName = friendlyName;
    this.hasArrow = true;
    this.streetName = true;
    this.nameCentreX = nameCentreX;
    this.nameCentreY = nameCentreY;
    this.nameCap = nameCap;
    this.nameMaxWidth = nameMaxWidth;
  }

  /** The plate saved as {@code index}, or the original for an index this version lacks. */
  public static PushButtonPlate byIndex(int index) {
    return index > 0 && index < VALUES.length ? VALUES[index] : ORIGINAL;
  }

  /** The plate after this one in the tool's cycle ({@link #CYCLE}), the last going back to the
   * original. */
  public PushButtonPlate next() {
    for (int i = 0; i < CYCLE.length; i++) {
      if (CYCLE[i] == this) {
        return CYCLE[(i + 1) % CYCLE.length];
      }
    }
    return ORIGINAL;
  }

  /** Whether the plate carries a street name the player types (R10-3f to R10-3i). */
  public boolean isStreetName() {
    return streetName;
  }

  /** The street name's centre across the face, 0 at the reader's left edge. */
  public float getNameCentreX() {
    return nameCentreX;
  }

  /** The street name's capitals' centre down the face, 0 at the top edge. */
  public float getNameCentreY() {
    return nameCentreY;
  }

  /** The street name's cap height, as a share of the face's height. */
  public float getNameCap() {
    return nameCap;
  }

  /** The widest the street name may run, as a share of the face's width. */
  public float getNameMaxWidth() {
    return nameMaxWidth;
  }

  /** The name the configuration tool tells the player. */
  public String getFriendlyName() {
    return friendlyName;
  }

  /**
   * The face texture for the button's arrow orientation, or {@code null} for the original plate,
   * which the blockstates draw.
   */
  public String getTexture(int arrowOrientation) {
    if (code == null) {
      return null;
    }
    String name = TEXTURE_FOLDER + "push_button_plate_" + code;
    if (!hasArrow) {
      return name;
    }
    int arrow = arrowOrientation >= 0 && arrowOrientation < ARROW_SUFFIXES.length
        ? arrowOrientation : 0;
    return name + ARROW_SUFFIXES[arrow];
  }

  /** Every texture a plate can draw with, for the block atlas. */
  public static List<String> allTextures() {
    List<String> out = new ArrayList<>();
    for (PushButtonPlate plate : VALUES) {
      if (plate.code == null) {
        continue;
      }
      if (plate.hasArrow) {
        for (int arrow = 0; arrow < ARROW_SUFFIXES.length; arrow++) {
          out.add(plate.getTexture(arrow));
        }
      } else {
        out.add(plate.getTexture(0));
      }
    }
    return out;
  }
}

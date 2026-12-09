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
 * <p>The ordinal is what the tile entity saves: add a plate at the end only.</p>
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
  R10_26("r10-26", "R10-26 bicycle PUSH BUTTON FOR GREEN LIGHT (arrow)", true);

  /** The texture folder every plate face is in. */
  public static final String TEXTURE_FOLDER = "csm:blocks/trafficsignals/shared_textures/";

  /** The start of the original plate's texture names, which every other plate replaces. */
  public static final String ORIGINAL_TEXTURE_PREFIX = TEXTURE_FOLDER + "mutcd_r10-3e";

  /** The texture name suffix for each arrow orientation, 0 left, 1 right, 2 both, 3 none. */
  private static final String[] ARROW_SUFFIXES = {"_l", "_r", "_lr", "_none"};

  private static final PushButtonPlate[] VALUES = values();

  private final String code;
  private final String friendlyName;
  private final boolean hasArrow;

  PushButtonPlate(String code, String friendlyName, boolean hasArrow) {
    this.code = code;
    this.friendlyName = friendlyName;
    this.hasArrow = hasArrow;
  }

  /** The plate saved as {@code index}, or the original for an index this version lacks. */
  public static PushButtonPlate byIndex(int index) {
    return index > 0 && index < VALUES.length ? VALUES[index] : ORIGINAL;
  }

  /** The plate after this one, the last going back to the original. */
  public PushButtonPlate next() {
    return VALUES[(ordinal() + 1) % VALUES.length];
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

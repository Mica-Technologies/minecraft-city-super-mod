package com.micatechnologies.minecraft.csm.trafficsignals;

import net.minecraft.util.EnumFacing;

/**
 * Where a US push button's street name goes, in the button model's own space: the arithmetic
 * of {@link TileEntityTrafficSignalAPSRenderer}, kept free of GL so it can be tested.
 *
 * <p>Both US housings ({@code aps_campbell}, which the PedSafety button also uses, and
 * {@code aps_polara}) carry the plate as the same element, {@code sign_cube}, from (4.5, 6,
 * 15.69) to (11.5, 15, 15.9) sixteenths, its plate face the element's north face, with the whole
 * texture on it. A button facing north is the model unrotated; the blockstates turn it by
 * {@code y} 90, 180 and 270 for east, south and west. Seen from the north, the face's left edge,
 * as the reader sees it, is at x 11.5 and its top at y 15. {@code PushButtonStreetNameLayoutTest}
 * reads both model files to hold these numbers to them.</p>
 *
 * @since 2026.12
 */
public final class PushButtonStreetNameLayout {

  /** The plate face's left edge, as the reader sees it, in sixteenths (model x). */
  public static final float PLATE_LEFT_X = 11.5f;

  /** The plate face's right edge, as the reader sees it, in sixteenths (model x). */
  public static final float PLATE_RIGHT_X = 4.5f;

  /** The plate face's top edge, in sixteenths (model y). */
  public static final float PLATE_TOP_Y = 15.0f;

  /** The plate face's bottom edge, in sixteenths (model y). */
  public static final float PLATE_BOTTOM_Y = 6.0f;

  /** The plate face's depth, in sixteenths (model z): the face looks toward -z. */
  public static final float PLATE_FACE_Z = 15.69f;

  /** How far in front of the face the name is drawn, in sixteenths. */
  public static final float NAME_OFFSET = 0.03f;

  /** The plate face's width, in sixteenths. */
  public static final float PLATE_WIDTH = PLATE_LEFT_X - PLATE_RIGHT_X;

  /** The plate face's height, in sixteenths. */
  public static final float PLATE_HEIGHT = PLATE_TOP_Y - PLATE_BOTTOM_Y;

  private PushButtonStreetNameLayout() {
  }

  /**
   * The turn about the block's centre, in degrees for {@code GlStateManager.rotate} about +y,
   * that brings the north-facing model to {@code facing}: the blockstate's {@code y} turn is
   * clockwise seen from above, GL's is counter-clockwise, so this is its negative.
   */
  public static float rotationFor(EnumFacing facing) {
    switch (facing) {
      case EAST:
        return 270;
      case SOUTH:
        return 180;
      case WEST:
        return 90;
      case NORTH:
      default:
        return 0;
    }
  }

  /** The name's centre, model x, in sixteenths. */
  public static float centreX(PushButtonPlate plate) {
    return PLATE_LEFT_X - plate.getNameCentreX() * PLATE_WIDTH;
  }

  /** The centre of the name's capitals, model y, in sixteenths. */
  public static float centreY(PushButtonPlate plate) {
    return PLATE_TOP_Y - plate.getNameCentreY() * PLATE_HEIGHT;
  }

  /** The name's cap height, in sixteenths. */
  public static float capHeight(PushButtonPlate plate) {
    return plate.getNameCap() * PLATE_HEIGHT;
  }

  /** The widest the name may run, in sixteenths. */
  public static float maxWidth(PushButtonPlate plate) {
    return plate.getNameMaxWidth() * PLATE_WIDTH;
  }

  /**
   * The horizontal scale for a name of {@code unitWidth} (its width at a cap height of 1): the
   * face's own stretch ({@link PushButtonPlate#NAME_STRETCH}), less as much as a long name needs
   * to fit {@link #maxWidth}.
   */
  public static float scaleX(PushButtonPlate plate, float unitWidth) {
    float natural = unitWidth * capHeight(plate) * PushButtonPlate.NAME_STRETCH;
    float max = maxWidth(plate);
    return natural > max && natural > 0
        ? PushButtonPlate.NAME_STRETCH * max / natural : PushButtonPlate.NAME_STRETCH;
  }
}

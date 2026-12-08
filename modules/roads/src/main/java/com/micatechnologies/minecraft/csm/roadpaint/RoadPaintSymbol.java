package com.micatechnologies.minecraft.csm.roadpaint;

/**
 * The symbols painted on a lane: what each one shows and how many blocks long it is.
 *
 * @version 1.0
 * @since 2026.12
 */
public enum RoadPaintSymbol {
  /** A shared lane marking: a bicycle under two chevrons, in the middle of a travel lane. */
  SHARROW("sharrow", 1),
  /** The shared lane marking laid over two blocks, readable on a wide lane. */
  SHARROW_LONG("sharrow_long", 2),
  /** A bike lane marking: a bicycle and a straight arrow ahead of it. */
  BIKE_LANE("bike_lane", 1),
  /** The bike lane marking laid over two blocks: the bicycle on one, the arrow on the next. */
  BIKE_LANE_LONG("bike_lane_long", 2);

  private final String token;
  private final int length;

  RoadPaintSymbol(String token, int length) {
    this.token = token;
    this.length = length;
  }

  /**
   * Gets the token that names the symbol in its registry name.
   *
   * @return the token
   */
  public String getToken() {
    return token;
  }

  /**
   * Gets how many blocks long the symbol is, along the direction of travel.
   *
   * @return 1 or 2
   */
  public int getLength() {
    return length;
  }
}

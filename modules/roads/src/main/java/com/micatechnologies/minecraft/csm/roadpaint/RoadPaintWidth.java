package com.micatechnologies.minecraft.csm.roadpaint;

/**
 * The stroke of a road paint line. The widths themselves live in the model generator
 * ({@code dev-env-utils/scripts/gen_road_paint.py}); this names them for registry names.
 *
 * @version 1.0
 * @since 2026.12
 */
public enum RoadPaintWidth {

  /** A thin line: lane lines and edge lines. */
  THIN("thin"),

  /** A thick line: a heavier lane line, or a crosswalk's transverse lines. */
  THICK("thick"),

  /** Two thin lines side by side: a double centre line. */
  DOUBLE("double"),

  /** A wide bar: a stop bar, or one bar of a crosswalk. */
  BAR("bar");

  private final String token;

  RoadPaintWidth(String token) {
    this.token = token;
  }

  /**
   * Gets the width's token in registry names.
   *
   * @return the token
   */
  public String getToken() {
    return token;
  }
}

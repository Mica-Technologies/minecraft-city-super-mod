package com.micatechnologies.minecraft.csm.roadpaint;

/**
 * The colour of a road paint line. Each colour is its own set of blocks, drawn with the same
 * models and retextured in the blockstate.
 *
 * @version 1.0
 * @since 2026.12
 */
public enum RoadPaintColour {

  /** White: lane lines, edge lines, stop bars and crosswalks. */
  WHITE("white"),

  /** Yellow: centre lines and left edge lines. */
  YELLOW("yellow"),

  /** Red: bus and fire lanes, and kerb-side no-stopping lines. */
  RED("red");

  private final String token;

  RoadPaintColour(String token) {
    this.token = token;
  }

  /**
   * Gets the colour's token in registry names.
   *
   * @return the token
   */
  public String getToken() {
    return token;
  }
}

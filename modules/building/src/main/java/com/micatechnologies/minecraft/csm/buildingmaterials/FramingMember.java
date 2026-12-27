package com.micatechnologies.minecraft.csm.buildingmaterials;

/**
 * What part of a framed wall a {@link BlockFramingWall} is, which decides whether it can be
 * insulated and what a player can walk through or over.
 *
 * @since 2026.12
 */
public enum FramingMember {

  /** Studs in their track: solid, with open bays that take insulation. */
  STUD_WALL,

  /**
   * King studs each side, a header over and a sill under. Solid: the opening starts above the
   * sill, which is above the height anything walks through.
   */
  WINDOW_OPENING,

  /**
   * King studs each side and a header over, or a door frame, with nothing across the floor. No
   * collision, because the point of it is that something walks through.
   */
  DOOR_OPENING,

  /**
   * The track or sole plate on its own: a wall that has been set out but not yet stood up. It joins
   * the rest, so a run can be part laid out and part built.
   */
  RUNNER
}

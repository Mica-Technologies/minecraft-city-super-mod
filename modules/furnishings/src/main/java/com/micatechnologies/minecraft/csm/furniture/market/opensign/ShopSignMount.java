package com.micatechnologies.minecraft.csm.furniture.market.opensign;

import net.minecraft.util.EnumFacing;

/**
 * Where a shop window sign is fixed (#423). Each mount is its own block id, since the metadata is
 * already full (facing, lit or flipped, powered): the item is the standing sign, and it places
 * whichever mount the clicked face asks for. Every mount drops the standing sign.
 *
 * <p>Box and placement conventions, in the block's own north-facing model space: the sign's
 * <b>front</b> faces north. A standing or hanging sign faces whoever placed it. A sign against
 * glass faces the glass, so it is read from outside through the window, and one on a solid wall
 * faces away from the wall.</p>
 *
 * @since 2026.12
 */
public enum ShopSignMount {

  /** Stands on the floor, a sill or a counter (it sits down onto the counter's top). */
  STAND(""),
  /** Against glass beside it: a window, a pane (it reaches across to the pane's centre plane). */
  GLASS("_glass"),
  /** On a solid wall beside it, facing out. */
  WALL("_wall"),
  /** Hung on chains from the block above. */
  HANG("_hang"),
  /** A card hung on a glazed door's glass beside it, drawn on the leaf and swinging with it. */
  DOOR("_door");

  private final String suffix;

  ShopSignMount(String suffix) {
    this.suffix = suffix;
  }

  /** The suffix this mount's block id adds to the standing sign's. */
  public String suffix() {
    return suffix;
  }

  /**
   * The mount for a sign placed against {@code clicked}, a face of the block it was placed on.
   * {@code GLASS} and {@code WALL} are told apart by the block behind, by the caller.
   *
   * @param clicked the face clicked
   *
   * @return STAND for a top, HANG for an underside, else GLASS (the caller may make it WALL or
   *     DOOR)
   */
  public static ShopSignMount forFace(EnumFacing clicked) {
    if (clicked == EnumFacing.UP) {
      return STAND;
    }
    return clicked == EnumFacing.DOWN ? HANG : GLASS;
  }
}

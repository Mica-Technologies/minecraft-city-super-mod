package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import net.minecraft.util.IStringSerializable;
import org.jetbrains.annotations.NotNull;

public enum TrafficSignalVisorType implements IStringSerializable {
  CIRCLE("circle", "Circle"),
  TUNNEL("tunnel", "Tunnel"),
  CUTAWAY("cutaway", "Cutaway"),
  VERTICAL_LOUVERED("louvered_vertical", "Vertical Louvered"),
  HORIZONTAL_LOUVERED("louvered_horizontal", "Horizontal Louvered"),
  BOTH_LOUVERED("louvered_both", "Vertical and Horizontal Louvered"),
  NONE("none", "None"),
  BARLO("barlo", "Barlo Safety Beam (Horizontal)"),
  BARLO_VERTICAL("barlo_vertical", "Barlo Safety Beam (Vertical)"),
  /**
   * The optically programmed head (3M / McCain "PV"): a full-tube visor over a lens that is only
   * lit from the ground area programmed with the visibility programmer tool. Appended so the
   * ordinals stored in existing worlds keep their meaning.
   */
  PROGRAMMABLE("programmable", "Programmable Visibility"),
  /**
   * The European hood: closed over the top and down the sides, open underneath, its sides cut
   * back from full depth at the top to a shallow collar below the lens. Appended so the ordinals
   * stored in existing worlds keep their meaning.
   */
  EURO_HOOD("euro_hood", "European Hood"),
  /**
   * The long angle visor: a tunnel carried well past its usual depth on one side and cut back on
   * a slant to a short one on the other, so the lens cannot be seen from the long side. This one
   * shields the lens from a viewer's left. Appended so the ordinals stored in existing worlds
   * keep their meaning.
   */
  ANGLED_LEFT("angled_left", "Long Angled (Shields Left)"),
  /** As {@link #ANGLED_LEFT}, shielding the lens from a viewer's right. */
  ANGLED_RIGHT("angled_right", "Long Angled (Shields Right)");

  // Instance fields
  private final String name;          // The identifier used for serialization
  private final String friendlyName;  // The friendly name for display purposes

  // Constructor
  TrafficSignalVisorType(String name, String friendlyName) {
    this.name = name;
    this.friendlyName = friendlyName;
  }

  // Method to get the enum from NBT data
  public static TrafficSignalVisorType fromNBT(int ordinal) {
    int finalOrdinal = ordinal;
    if (ordinal < 0 || ordinal >= values().length) {
      finalOrdinal = 0;
    }
    return values()[finalOrdinal];
  }

  // Getter for the friendly name
  public String getFriendlyName() {
    return friendlyName;
  }

  /**
   * Whether how lit this visor's section looks depends on where the viewer stands. True for the
   * louvers and the programmable visor; the renderer does extra per-frame work only for a head
   * that has at least one such section, and takes its ordinary path otherwise.
   *
   * @return true if the section's apparent brightness is view-angle dependent
   */
  public boolean isViewAngleSensitive() {
    return this == VERTICAL_LOUVERED || this == HORIZONTAL_LOUVERED || this == BOTH_LOUVERED
        || this == PROGRAMMABLE;
  }

  /**
   * Whether this visor carries horizontal louver slats, whose aim follows the programmed area.
   *
   * @return true for the horizontal and the combined louvers
   */
  public boolean hasHorizontalLouvers() {
    return this == HORIZONTAL_LOUVERED || this == BOTH_LOUVERED;
  }

  /**
   * Whether this visor stays tipped down on a head whose visors are set level. The louvers and
   * the programmable visor do: a louver's slats are fitted to the tipped shell and aimed from it,
   * and a programmable head's housing is sheared to the same angle, so levelling either would
   * take the geometry apart. Every plain shell can sit level.
   *
   * @return true if the head's level-visor setting does not apply to this visor
   */
  public boolean keepsDownwardTilt() {
    return isViewAngleSensitive();
  }

  // Method to get the next enum value in the sequence
  public TrafficSignalVisorType getNextVisorType() {
    int ordinal = ordinal();
    int nextOrdinal = ordinal + 1;
    if (nextOrdinal >= values().length) {
      nextOrdinal = 0;
    }
    return values()[nextOrdinal];
  }

  // Method to convert the enum to its ordinal value for NBT storage
  public int toNBT() {
    return ordinal();
  }

  // Overriding the getName method from IStringSerializable
  @Override
  public @NotNull String getName() {
    return this.name;
  }
}

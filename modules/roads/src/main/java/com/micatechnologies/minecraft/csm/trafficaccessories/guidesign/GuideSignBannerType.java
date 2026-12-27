package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

import java.util.Locale;

public enum GuideSignBannerType {
  NONE("None"),
  NORTH("North"),
  SOUTH("South"),
  EAST("East"),
  WEST("West"),
  TO("To"),
  LOOP("Loop"),
  SPUR("Spur"),
  BUSINESS("Business"),
  TOLL("Toll"),
  ALTERNATE("Alternate"),
  BYPASS("Bypass"),
  CONNECTOR("Connector"),
  TRUCK("Truck"),

  // Appended after the original set — ordinals are serialized in sign JSON, so new
  // entries must only ever be added at the END of this enum.
  JCT("Jct"),
  BEGIN("Begin"),
  END("End"),
  TRUNK("Trunk"),
  EXPRESS("Express"),
  LOCAL("Local"),
  INNER("Inner"),
  OUTER("Outer"),
  FUTURE("Future"),
  CITY("City"),
  OLD("Old"),
  HISTORIC("Historic"),
  ARTERIAL("Arterial");

  private final String friendlyName;

  GuideSignBannerType(String friendlyName) {
    this.friendlyName = friendlyName;
  }

  public String getFriendlyName() {
    return friendlyName;
  }

  public String getBannerText() {
    if (this == NONE) {
      return "";
    }
    return friendlyName.toUpperCase(Locale.ROOT);
  }

  public GuideSignBannerType next() {
    GuideSignBannerType[] vals = values();
    return vals[(ordinal() + 1) % vals.length];
  }

  public GuideSignBannerType prev() {
    GuideSignBannerType[] vals = values();
    return vals[(ordinal() - 1 + vals.length) % vals.length];
  }

  public static GuideSignBannerType fromOrdinal(int value) {
    GuideSignBannerType[] vals = values();
    if (value < 0 || value >= vals.length) {
      return NONE;
    }
    return vals[value];
  }
}

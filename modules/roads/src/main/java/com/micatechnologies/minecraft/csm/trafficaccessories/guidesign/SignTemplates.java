package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

// Pre-built GuideSignData configurations the player can cycle through from the
// Properties tab. Each call returns a fresh instance so applying a template does
// not share state with the previous data.
public final class SignTemplates {

  private static final String[] NAMES = {
      "Blank Green",
      "Blank Blue",
      "Brown Recreation",
      "Standard Exit",
      "Exit Only",
      "Junction Split",
      "Bike Dest (D1-1b)",
      "Bike Dest + Miles (D1-1c)",
      "Bike 2 Dest (D1-2b)",
      "Bike 2 Dest + Miles (D1-2c)",
      "Bike 3 Dest (D1-3b)",
      "Bike 3 Dest + Miles (D1-3c)",
      "Bike Distance (D2-1a)",
      "Bike 2 Distances (D2-2a)",
      "Bike 3 Distances (D2-3a)",
      "Distance (D2-1)",
      "2 Distances (D2-2)",
      "3 Distances (D2-3)"
  };

  public static int count() {
    return NAMES.length;
  }

  public static String getName(int index) {
    return NAMES[Math.floorMod(index, NAMES.length)];
  }

  public static GuideSignData get(int index) {
    switch (Math.floorMod(index, NAMES.length)) {
      case 0:
        return blankGreen();
      case 1:
        return blankBlue();
      case 2:
        return brownRecreation();
      case 3:
        return standardExit();
      case 4:
        return exitOnly();
      case 5:
        return junctionSplit();
      case 6:
        return bikeDestinations(false, new GuideSignArrowType[]{GuideSignArrowType.LEFT},
            new String[]{"Campus"}, null);
      case 7:
        return bikeDestinations(false, new GuideSignArrowType[]{GuideSignArrowType.RIGHT},
            new String[]{"Stadium"}, new String[]{"6"});
      case 8:
        return bikeDestinations(true, LEFT_RIGHT, new String[]{"Gardens", "Waterfront"}, null);
      case 9:
        return bikeDestinations(true, LEFT_RIGHT, new String[]{"University", "Downtown"},
            new String[]{"5", "10"});
      case 10:
        return bikeDestinations(true, UP_LEFT_RIGHT,
            new String[]{"Oak Park", "Quincy", "Museum"}, null);
      case 11:
        return bikeDestinations(true, UP_LEFT_RIGHT,
            new String[]{"Library", "Beach", "Kingston"}, new String[]{"3", "15", "10"});
      case 12:
        return distances(true, new String[]{"Downtown"}, new String[]{"2"});
      case 13:
        return distances(true, new String[]{"Center City", "Medford"},
            new String[]{"2", "5"});
      case 14:
        return distances(true, new String[]{"Downtown", "Bellington", "City Hall"},
            new String[]{"2", "5", "7"});
      case 15:
        return distances(false, new String[]{"Edsall"}, new String[]{"3"});
      case 16:
        return distances(false, new String[]{"Caverns", "Hanover"},
            new String[]{"5", "10"});
      case 17:
        return distances(false, new String[]{"Lakeview", "Mason", "Paradise Cove"},
            new String[]{"3", "10", "15"});
      default:
        return new GuideSignData();
    }
  }

  private static GuideSignData blankGreen() {
    GuideSignData d = baseData(GuideSignColor.GREEN, PostType.OVERHEAD);
    d.getPanels().clear();
    GuideSignPanel p = new GuideSignPanel();
    p.addRow(textRow("DESTINATION", 1.0f));
    d.getPanels().add(p);
    return d;
  }

  private static GuideSignData blankBlue() {
    GuideSignData d = baseData(GuideSignColor.BLUE, PostType.RIGHT);
    d.getPanels().clear();
    GuideSignPanel p = new GuideSignPanel();
    p.addRow(textRow("SERVICES", 1.0f));
    d.getPanels().add(p);
    return d;
  }

  private static GuideSignData brownRecreation() {
    GuideSignData d = baseData(GuideSignColor.BROWN, PostType.LEFT);
    d.getPanels().clear();
    GuideSignPanel p = new GuideSignPanel();
    p.addRow(textRow("PARK", 1.0f));
    p.addRow(arrowRow(GuideSignArrowType.UP_RIGHT));
    d.getPanels().add(p);
    return d;
  }

  private static GuideSignData standardExit() {
    GuideSignData d = baseData(GuideSignColor.GREEN, PostType.OVERHEAD);
    d.getPanels().clear();
    GuideSignPanel p = new GuideSignPanel();
    ExitTabData exitTab = new ExitTabData();
    exitTab.setText("EXIT 42");
    p.setExitTab(exitTab);
    p.addRow(shieldRow(GuideSignShieldType.INTERSTATE, "95", GuideSignBannerType.NORTH));
    p.addRow(textRow("BALTIMORE", 1.0f));
    p.addRow(arrowRow(GuideSignArrowType.RIGHT));
    d.getPanels().add(p);
    return d;
  }

  private static GuideSignData exitOnly() {
    GuideSignData d = baseData(GuideSignColor.GREEN, PostType.OVERHEAD);
    d.getPanels().clear();
    GuideSignPanel p = new GuideSignPanel();
    ExitTabData exitTab = new ExitTabData();
    exitTab.setText("EXIT 12");
    p.setExitTab(exitTab);
    p.addRow(shieldRow(GuideSignShieldType.INTERSTATE, "70", GuideSignBannerType.EAST));
    p.addRow(textRow("SPRINGFIELD", 1.0f));
    GuideSignRow patch = new GuideSignRow();
    patch.addElement(GuideSignElement.createText("EXIT", 0.9f));
    patch.addElement(GuideSignElement.createArrow(GuideSignArrowType.DOWN));
    patch.addElement(GuideSignElement.createText("ONLY", 0.9f));
    patch.setYellowPatch(true);
    p.addRow(patch);
    d.getPanels().add(p);
    return d;
  }

  private static GuideSignData junctionSplit() {
    GuideSignData d = baseData(GuideSignColor.GREEN, PostType.OVERHEAD);
    d.setMinWidth(48);
    d.getPanels().clear();
    GuideSignPanel top = new GuideSignPanel();
    top.addRow(shieldRow(GuideSignShieldType.INTERSTATE, "95", GuideSignBannerType.NORTH));
    top.addRow(textRow("CITY CENTER", 1.0f));
    top.addRow(arrowRow(GuideSignArrowType.UP_LEFT));
    d.getPanels().add(top);
    GuideSignPanel bottom = new GuideSignPanel();
    bottom.addRow(shieldRow(GuideSignShieldType.US_ROUTE, "1", GuideSignBannerType.SOUTH));
    bottom.addRow(textRow("HARBOR", 1.0f));
    bottom.addRow(arrowRow(GuideSignArrowType.UP_RIGHT));
    d.getPanels().add(bottom);
    return d;
  }

  private static final GuideSignArrowType[] LEFT_RIGHT =
      {GuideSignArrowType.LEFT, GuideSignArrowType.RIGHT};
  private static final GuideSignArrowType[] UP_LEFT_RIGHT =
      {GuideSignArrowType.UP, GuideSignArrowType.LEFT, GuideSignArrowType.RIGHT};
  // The bike destination signs' proportions (MUTCD 11th Edition Figure 9D-1, drawn in the 2024
  // Standard Highway Signs): an arrow about a capital tall and half again as long, the bicycle
  // half again a capital tall (the symbol's own scale 1.0), and on the D2-a signs one bicycle
  // about two and a half capitals tall over the list.
  private static final float BIKE_ARROW_SCALE = 0.85f;
  private static final float BIKE_SYMBOL_SCALE = 1.0f;
  private static final float BIKE_HEADER_SCALE = 1.75f;

  /**
   * A bicycle destination sign (D1-1b to D1-3c): one destination a row, each on its own panel
   * when there are several, so the rule between them is the panels' divider. A left or up
   * arrow leads its row with the bicycle to its right; a right arrow ends its row with the
   * bicycle leading (MUTCD 9D.01: the symbol goes on the side away from an arrow at the
   * extreme left). {@code miles} (may be null) adds each row's distance, pushed to the
   * right by a fill space so the figures line up.
   */
  private static GuideSignData bikeDestinations(boolean panels, GuideSignArrowType[] arrows,
      String[] destinations, String[] miles) {
    GuideSignData d = baseData(GuideSignColor.GREEN, PostType.CENTER);
    d.getPanels().clear();
    GuideSignPanel single = new GuideSignPanel();
    for (int i = 0; i < destinations.length; i++) {
      GuideSignArrowType arrow = arrows[i];
      boolean arrowRight = arrow == GuideSignArrowType.RIGHT;
      GuideSignRow r = new GuideSignRow();
      r.setAlignment(RowAlignment.LEFT.ordinal());
      if (!arrowRight) {
        r.addElement(bikeArrow(arrow));
      }
      r.addElement(GuideSignElement.createSymbol(GuideSignSymbolType.BICYCLE, BIKE_SYMBOL_SCALE));
      r.addElement(GuideSignElement.createText(destinations[i], 1.0f));
      if (miles != null || arrowRight) {
        r.addElement(GuideSignElement.createFill());
      }
      if (miles != null) {
        r.addElement(GuideSignElement.createText(miles[i], 1.0f));
      }
      if (arrowRight) {
        r.addElement(bikeArrow(arrow));
      }
      if (panels) {
        GuideSignPanel p = new GuideSignPanel();
        p.addRow(r);
        d.getPanels().add(p);
      } else {
        single.addRow(r);
      }
    }
    if (!panels) {
      d.getPanels().add(single);
    }
    return d;
  }

  /**
   * A distance sign (D2-1 to D2-3), each row a destination at the left and its distance at the
   * right; with {@code bicycle} the D2-1a to D2-3a, the oversized bicycle over the list.
   */
  private static GuideSignData distances(boolean bicycle, String[] destinations,
      String[] miles) {
    GuideSignData d = baseData(GuideSignColor.GREEN, PostType.CENTER);
    d.getPanels().clear();
    GuideSignPanel p = new GuideSignPanel();
    if (bicycle) {
      GuideSignRow header = new GuideSignRow();
      header.addElement(
          GuideSignElement.createSymbol(GuideSignSymbolType.BICYCLE, BIKE_HEADER_SCALE));
      p.addRow(header);
    }
    for (int i = 0; i < destinations.length; i++) {
      GuideSignRow r = new GuideSignRow();
      r.setAlignment(RowAlignment.LEFT.ordinal());
      r.addElement(GuideSignElement.createText(destinations[i], 1.0f));
      r.addElement(GuideSignElement.createFill());
      r.addElement(GuideSignElement.createText(miles[i], 1.0f));
      p.addRow(r);
    }
    d.getPanels().add(p);
    return d;
  }

  private static GuideSignElement bikeArrow(GuideSignArrowType arrow) {
    GuideSignElement e = GuideSignElement.createArrow(arrow);
    e.setTextScale(BIKE_ARROW_SCALE);
    return e;
  }

  private static GuideSignData baseData(GuideSignColor color, PostType post) {
    GuideSignData d = new GuideSignData();
    d.setSignColor(color.ordinal());
    d.setPostType(post.ordinal());
    d.setBorderWidth(1);
    d.setCornerStyle(CornerStyle.ROUND.ordinal());
    return d;
  }

  private static GuideSignRow textRow(String text, float scale) {
    GuideSignRow r = new GuideSignRow();
    r.addElement(GuideSignElement.createText(text, scale));
    return r;
  }

  private static GuideSignRow shieldRow(GuideSignShieldType shield, String route,
      GuideSignBannerType banner) {
    GuideSignRow r = new GuideSignRow();
    r.addElement(GuideSignElement.createShield(shield, route, banner));
    return r;
  }

  private static GuideSignRow arrowRow(GuideSignArrowType arrow) {
    GuideSignRow r = new GuideSignRow();
    r.addElement(GuideSignElement.createArrow(arrow));
    return r;
  }

  private SignTemplates() {
  }
}

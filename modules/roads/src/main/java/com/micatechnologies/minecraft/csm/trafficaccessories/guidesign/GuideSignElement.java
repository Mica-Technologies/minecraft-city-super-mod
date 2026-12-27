package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

import java.util.Locale;

public class GuideSignElement {

  public static final int TYPE_TEXT = 0;
  public static final int TYPE_SHIELD = 1;
  public static final int TYPE_ARROW = 2;
  public static final int TYPE_DIVIDER = 3;
  public static final int TYPE_SPACING = 4;
  // A legend symbol (GuideSignSymbolType): the bicycle of the bike destination signs. Types are
  // serialized by number, so a new one takes the next number; a sign saved by a later version
  // with a type this one does not know draws nothing for it and takes no width.
  public static final int TYPE_SYMBOL = 5;
  public static final int TYPE_COUNT = 6;
  private static final String[] TYPE_NAMES = {"Text", "Shield", "Arrow", "Divider", "Spacing",
      "Symbol"};

  /**
   * The longest legend a loaded sign keeps. The editor stops at 24 characters; this only bounds a
   * document written some other way.
   */
  static final int MAX_LEGEND_LENGTH = 256;

  private int type = TYPE_TEXT;

  private String text = "";
  private float textScale = 1.0f;

  private int shieldType = 0;
  private String routeNumber = "";
  private int bannerType = 0;
  // BannerPosition ordinal; absent in pre-existing sign JSON, so Gson leaves it 0 (ABOVE).
  private int bannerPosition = 0;
  // White backing plate drawn behind the shield (SignMaker's "Shield Backs").
  // Absent in older sign JSON → false.
  private boolean shieldBack = false;

  private int arrowType = 0;

  private int spacingWidth = 4;
  // A fill space takes whatever width its row leaves over, shared with the row's other fill
  // spaces, so a destination stays at the left and its distance lines up at the right (the
  // MUTCD D1-xc and D2 layouts). The row then spans the sign and its alignment is moot.
  // Absent in older sign JSON → null, a plain fixed space. Boxed and left null unless set, so
  // Gson writes nothing for it and an existing sign's JSON (8 KB cap on the update packet)
  // does not grow when it is saved again.
  private Boolean fill;

  // GuideSignSymbolType ordinal; only read for TYPE_SYMBOL. Null (not written) on every other
  // element, for the same reason as fill.
  private Integer symbolType;

  public GuideSignElement() {
  }

  public static GuideSignElement createText(String text, float scale) {
    GuideSignElement e = new GuideSignElement();
    e.type = TYPE_TEXT;
    e.text = text;
    e.textScale = scale;
    return e;
  }

  public static GuideSignElement createShield(GuideSignShieldType shield, String routeNumber,
      GuideSignBannerType banner) {
    GuideSignElement e = new GuideSignElement();
    e.type = TYPE_SHIELD;
    e.shieldType = shield.ordinal();
    e.routeNumber = routeNumber;
    e.bannerType = banner.ordinal();
    return e;
  }

  public static GuideSignElement createArrow(GuideSignArrowType arrow) {
    GuideSignElement e = new GuideSignElement();
    e.type = TYPE_ARROW;
    e.arrowType = arrow.ordinal();
    return e;
  }

  public static GuideSignElement createDivider() {
    GuideSignElement e = new GuideSignElement();
    e.type = TYPE_DIVIDER;
    return e;
  }

  public static GuideSignElement createSpacing(int width) {
    GuideSignElement e = new GuideSignElement();
    e.type = TYPE_SPACING;
    e.spacingWidth = width;
    return e;
  }

  /** A space that takes the row's leftover width (see {@link #isFill()}). */
  public static GuideSignElement createFill() {
    GuideSignElement e = createSpacing(4);
    e.fill = true;
    return e;
  }

  public static GuideSignElement createSymbol(GuideSignSymbolType symbol, float scale) {
    GuideSignElement e = new GuideSignElement();
    e.type = TYPE_SYMBOL;
    e.symbolType = symbol.ordinal();
    e.textScale = scale;
    return e;
  }

  public int getType() {
    return type;
  }

  public void setType(int type) {
    this.type = Math.max(0, Math.min(TYPE_COUNT - 1, type));
  }

  public static String getTypeName(int type) {
    if (type < 0 || type >= TYPE_NAMES.length) return "Unknown";
    return TYPE_NAMES[type];
  }

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text != null ? text : "";
  }

  public float getTextScale() {
    return textScale;
  }

  public void setTextScale(float textScale) {
    // Up to 6x for gigantic signs (a 30-block sign needs proportionally huge legend). NaN passes
    // straight through min and max, and cannot be written back to JSON.
    this.textScale = Float.isNaN(textScale) ? 1.0f
        : Math.max(0.5f, Math.min(6.0f, textScale));
  }

  public int getShieldType() {
    return shieldType;
  }

  public void setShieldType(int shieldType) {
    this.shieldType = shieldType;
  }

  public GuideSignShieldType getGuideSignShieldType() {
    return GuideSignShieldType.fromOrdinal(shieldType);
  }

  public String getRouteNumber() {
    return routeNumber;
  }

  public void setRouteNumber(String routeNumber) {
    this.routeNumber = routeNumber != null ? routeNumber : "";
  }

  public int getBannerType() {
    return bannerType;
  }

  public void setBannerType(int bannerType) {
    this.bannerType = bannerType;
  }

  public GuideSignBannerType getGuideSignBannerType() {
    return GuideSignBannerType.fromOrdinal(bannerType);
  }

  public void setBannerPosition(int bannerPosition) {
    this.bannerPosition = bannerPosition;
  }

  public BannerPosition getBannerPosition() {
    return BannerPosition.fromOrdinal(bannerPosition);
  }

  public boolean hasShieldBack() {
    return shieldBack;
  }

  public void setShieldBack(boolean shieldBack) {
    this.shieldBack = shieldBack;
  }

  public int getArrowType() {
    return arrowType;
  }

  public void setArrowType(int arrowType) {
    this.arrowType = arrowType;
  }

  public GuideSignArrowType getGuideSignArrowType() {
    return GuideSignArrowType.fromOrdinal(arrowType);
  }

  public int getSpacingWidth() {
    return spacingWidth;
  }

  public void setSpacingWidth(int spacingWidth) {
    this.spacingWidth = Math.max(1, Math.min(32, spacingWidth));
  }

  /** Whether a SPACING element stretches to take its row's leftover width. */
  public boolean isFill() {
    return type == TYPE_SPACING && Boolean.TRUE.equals(fill);
  }

  public void setFill(boolean fill) {
    this.fill = fill ? Boolean.TRUE : null;
  }

  public int getSymbolType() {
    return symbolType != null ? symbolType : 0;
  }

  public void setSymbolType(int symbolType) {
    this.symbolType = symbolType;
  }

  public GuideSignSymbolType getGuideSignSymbolType() {
    return GuideSignSymbolType.fromOrdinal(getSymbolType());
  }

  /**
   * Repairs values Gson wrote past the setters. The type is left alone: one from a later version
   * draws nothing and is kept.
   */
  void sanitize() {
    text = clip(text);
    routeNumber = clip(routeNumber);
    setTextScale(textScale);
    setSpacingWidth(spacingWidth);
  }

  /** A legend that is never null and no longer than {@link #MAX_LEGEND_LENGTH}. */
  static String clip(String legend) {
    if (legend == null) {
      return "";
    }
    return legend.length() > MAX_LEGEND_LENGTH ? legend.substring(0, MAX_LEGEND_LENGTH) : legend;
  }

  public String getSummary() {
    switch (type) {
      case TYPE_TEXT:
        return "\"" + (text.length() > 12 ? text.substring(0, 12) + ".." : text) + "\"";
      case TYPE_SHIELD: {
        String s = getGuideSignShieldType().getFriendlyName() + " " + routeNumber;
        GuideSignBannerType banner = getGuideSignBannerType();
        if (banner != GuideSignBannerType.NONE) {
          s += " +" + banner.getFriendlyName();
          if (getBannerPosition() != BannerPosition.ABOVE) {
            s += "(" + getBannerPosition().getFriendlyName().toLowerCase(Locale.ROOT) + ")";
          }
        }
        return s;
      }
      case TYPE_ARROW:
        return getGuideSignArrowType().getFriendlyName() + " Arrow";
      case TYPE_DIVIDER:
        return "---";
      case TYPE_SPACING:
        return isFill() ? "Space(fill)" : "Space(" + spacingWidth + ")";
      case TYPE_SYMBOL:
        return getGuideSignSymbolType().getFriendlyName() + " Symbol";
      default:
        return "?";
    }
  }

  public GuideSignElement copy() {
    GuideSignElement e = new GuideSignElement();
    e.type = type;
    e.text = text;
    e.textScale = textScale;
    e.shieldType = shieldType;
    e.routeNumber = routeNumber;
    e.bannerType = bannerType;
    e.bannerPosition = bannerPosition;
    e.shieldBack = shieldBack;
    e.arrowType = arrowType;
    e.spacingWidth = spacingWidth;
    e.fill = fill;
    e.symbolType = symbolType;
    return e;
  }
}

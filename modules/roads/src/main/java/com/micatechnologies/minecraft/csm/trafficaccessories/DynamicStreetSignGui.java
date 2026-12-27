package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficaccessories.packets.DynamicStreetSignUpdatePacket;
import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignData;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignEmblemKind;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignLegend;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignTemplates;
import java.util.Locale;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.text.TextFormatting;

/**
 * The editing screen for a dynamic street sign. Four tabs -- Text, Blade 2, Style, Preview --
 * in the scrolling frame it shares with the dynamic guide sign's editor.
 *
 * <p>Text and Blade 2 are the same legend controls pointed at a different {@link
 * StreetSignLegend}: the sign itself for the upper blade, its lower blade for the second. Every
 * legend control therefore acts on {@link #activeLegend()} rather than on the document.
 *
 * <p>Save sends the whole document in one {@link DynamicStreetSignUpdatePacket}; Cancel closes
 * without sending, so edits are discardable.
 */
public class DynamicStreetSignGui extends AbstractScrollingSignGui {

  private static final int TAB_TEXT = 0;
  private static final int TAB_BLADE2 = 1;
  private static final int TAB_STYLE = 2;
  private static final int TAB_PREVIEW = 3;

  // Text tab
  private static final int BTN_TEXT_SCALE_DOWN = 10;
  private static final int BTN_TEXT_SCALE_UP = 11;
  private static final int BTN_BLOCK_POSITION = 12;
  private static final int BTN_BLOCK_VERTICAL = 13;
  private static final int BTN_EMBLEM_KIND = 14;
  private static final int BTN_EMBLEM_POSITION = 15;
  private static final int BTN_SHIELD_TYPE_PREV = 16;
  private static final int BTN_SHIELD_TYPE_NEXT = 17;
  private static final int BTN_LOGO_TYPE_PREV = 18;
  private static final int BTN_LOGO_TYPE_NEXT = 19;
  private static final int BTN_ARROW_POSITION = 20;
  private static final int BTN_ARROW_TYPE = 21;
  private static final int BTN_AFFIX_VERTICAL = 22;
  private static final int BTN_LOWER_BLADE = 23;

  // Style tab
  private static final int BTN_SIGN_COLOR = 30;
  private static final int BTN_MOUNT_TYPE = 31;
  private static final int BTN_CORNER_STYLE = 32;
  private static final int BTN_DOUBLE_SIDED = 33;
  private static final int BTN_EXTRUDED_FRAME = 34;
  private static final int BTN_BORDER_DOWN = 35;
  private static final int BTN_BORDER_UP = 36;
  private static final int BTN_MIN_WIDTH_DOWN = 37;
  private static final int BTN_MIN_WIDTH_UP = 38;
  private static final int BTN_MIN_HEIGHT_DOWN = 39;
  private static final int BTN_MIN_HEIGHT_UP = 40;
  private static final int BTN_INTERNAL_LIGHT = 41;
  private static final int BTN_LIGHT_MODE = 42;
  private static final int BTN_TEMPLATE = 43;
  private static final int BTN_COPY = 44;
  private static final int BTN_PASTE = 45;
  private static final int BTN_BLADE_TURN = 46;

  private static final int MIN_SIZE_STEP = 8;

  private final TileEntityDynamicStreetSign tileEntity;
  private StreetSignData data;

  // Y of each Text-tab label row, recorded while the tab is built. Recomputing these from
  // the same increments in the draw pass meant every inserted row silently desynced the
  // labels from the widgets they describe.
  private int labelYAffixRow;
  private int labelYCityRow;
  private int labelYTextScale;
  private int labelYBlockRow;
  private int labelYShieldRow;
  private int labelYBladeHint;
  private int labelYBladeTurn;

  private GuiTextField prefixField;
  private GuiTextField nameField;
  private GuiTextField suffixField;
  private GuiTextField cityField;
  private GuiTextField blockField;
  private GuiTextField routeField;

  // Process-wide clipboard, so a player can duplicate a blade across blocks in a session.
  private static String clipboardJson = null;
  // Static so the next template in the cycle survives closing and reopening the screen.
  private static int templateIndex = 0;
  // The second blade's legend while it is switched off, so toggling it back on in the same
  // session restores what was typed instead of starting over. Never saved: off means off.
  private StreetSignLegend parkedLowerBlade = null;

  private final TileEntityDynamicStreetSignRenderer previewRenderer =
      new TileEntityDynamicStreetSignRenderer();

  public DynamicStreetSignGui(TileEntityDynamicStreetSign tileEntity) {
    super("Text", "Blade 2", "Style", "Preview");
    this.tileEntity = tileEntity;
    this.data = tileEntity.getSignData().copy();
  }

  @Override
  public void initGui() {
    prefixField = null;
    nameField = null;
    suffixField = null;
    cityField = null;
    blockField = null;
    routeField = null;
    super.initGui();
  }

  @Override
  protected void buildTab(int left, int y, int halfW) {
    switch (currentTab) {
      case TAB_TEXT:
        buildLegendRows(left, y, halfW, data, true);
        break;
      case TAB_BLADE2:
        buildBlade2Tab(left, y, halfW);
        break;
      case TAB_STYLE:
        buildStyleTab(left, y, halfW);
        break;
      case TAB_PREVIEW:
        buildPreviewTab(y);
        break;
      default:
        break;
    }
  }

  // ------------------------------------------------------------------ tab building ----

  /**
   * The second blade's tab: an on/off switch, and while it is on, the same legend rows the Text
   * tab has, minus the text size and affix alignment the two blades share.
   */
  private void buildBlade2Tab(int left, int y, int halfW) {
    addContentBtn(new GuiButton(BTN_LOWER_BLADE, left, y, FIELD_WIDTH, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 4;
    labelYBladeHint = y;
    y += 2 * PREVIEW_LINE_HEIGHT + 4;
    if (data.hasLowerBlade()) {
      buildLegendRows(left, y, halfW, data.getLowerBlade(), false);
    } else {
      customContentBottom = y;
    }
  }

  /**
   * The rows that letter one blade.
   *
   * @param legend      the blade being edited
   * @param sharedStyle whether to include the text size and affix alignment, which belong to
   *                    the whole sign and so appear only on the first blade's tab
   */
  private void buildLegendRows(int left, int y, int halfW, StreetSignLegend legend,
      boolean sharedStyle) {
    // Prefix / name / suffix share a line, in the order they read on the blade.
    int prefixW = 34;
    int suffixW = 44;
    int nameW = FIELD_WIDTH - prefixW - suffixW - 8;
    labelYAffixRow = y;
    y += 10;
    prefixField = addContentField(1, left, y, prefixW, StreetSignData.MAX_AFFIX_LENGTH,
        legend.getPrefix());
    nameField = addContentField(2, left + prefixW + 4, y, nameW, StreetSignData.MAX_NAME_LENGTH,
        legend.getStreetName());
    suffixField = addContentField(3, left + prefixW + nameW + 8, y, suffixW,
        StreetSignData.MAX_AFFIX_LENGTH, legend.getSuffix());
    y += BTN_HEIGHT + 14;

    labelYCityRow = y;
    cityField = addContentField(4, left, y, FIELD_WIDTH, StreetSignData.MAX_CITY_LENGTH,
        legend.getCityText());
    y += BTN_HEIGHT + 14;

    // Which way this blade points. Only a post-top blade has a post to turn about, so the
    // row is absent on the mounts where it would mean nothing. It sits in the shared rows
    // rather than on one tab, which is what gives each blade its own.
    if (data.getMountType().isPostTop()) {
      labelYBladeTurn = y;
      y += 10;
      addContentBtn(new GuiButton(BTN_BLADE_TURN, left, y, FIELD_WIDTH, BTN_HEIGHT, ""));
      y += BTN_HEIGHT + 12;
    } else {
      labelYBladeTurn = -1;
    }

    if (sharedStyle) {
      labelYTextScale = y;
      addContentBtn(new GuiButton(BTN_TEXT_SCALE_DOWN, left, y, 30, BTN_HEIGHT, "-"));
      addContentBtn(new GuiButton(BTN_TEXT_SCALE_UP, left + FIELD_WIDTH - 30, y, 30, BTN_HEIGHT,
          "+"));
      y += BTN_HEIGHT + 3;
      addContentBtn(new GuiButton(BTN_AFFIX_VERTICAL, left, y, FIELD_WIDTH, BTN_HEIGHT, ""));
      y += BTN_HEIGHT + 12;
    }

    // --- Block number ---
    labelYBlockRow = y;
    blockField = addContentField(5, left, y, halfW, StreetSignData.MAX_BLOCK_LENGTH,
        legend.getBlockNumber());
    addContentBtn(new GuiButton(BTN_BLOCK_POSITION, left + halfW + 4, y, halfW, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 3;
    GuiButton blockVertical =
        new GuiButton(BTN_BLOCK_VERTICAL, left, y, FIELD_WIDTH, BTN_HEIGHT, "");
    blockVertical.enabled = legend.hasBlockNumber();
    addContentBtn(blockVertical);
    y += BTN_HEIGHT + 12;

    // --- Emblem ---
    addContentBtn(new GuiButton(BTN_EMBLEM_KIND, left, y, halfW, BTN_HEIGHT, ""));
    GuiButton emblemPosition =
        new GuiButton(BTN_EMBLEM_POSITION, left + halfW + 4, y, halfW, BTN_HEIGHT, "");
    emblemPosition.enabled = legend.getEmblemKind() != StreetSignEmblemKind.NONE;
    addContentBtn(emblemPosition);
    y += BTN_HEIGHT + 3;

    labelYShieldRow = y;
    if (legend.getEmblemKind() == StreetSignEmblemKind.SHIELD) {
      addContentBtn(new GuiButton(BTN_SHIELD_TYPE_PREV, left, y, 24, BTN_HEIGHT, "<"));
      addContentBtn(new GuiButton(BTN_SHIELD_TYPE_NEXT, left + FIELD_WIDTH - 24, y, 24,
          BTN_HEIGHT, ">"));
      y += BTN_HEIGHT + 3;
      routeField = addContentField(6, left, y, FIELD_WIDTH, StreetSignData.MAX_ROUTE_LENGTH,
          legend.getShieldRoute());
      y += BTN_HEIGHT + 12;
    } else if (legend.getEmblemKind() == StreetSignEmblemKind.LOGO) {
      addContentBtn(new GuiButton(BTN_LOGO_TYPE_PREV, left, y, 24, BTN_HEIGHT, "<"));
      addContentBtn(new GuiButton(BTN_LOGO_TYPE_NEXT, left + FIELD_WIDTH - 24, y, 24,
          BTN_HEIGHT, ">"));
      y += BTN_HEIGHT + 12;
    } else {
      y += 12;
    }

    // --- Arrow ---
    addContentBtn(new GuiButton(BTN_ARROW_POSITION, left, y, halfW, BTN_HEIGHT, ""));
    GuiButton arrowType =
        new GuiButton(BTN_ARROW_TYPE, left + halfW + 4, y, halfW, BTN_HEIGHT, "");
    arrowType.enabled = legend.hasArrow();
    addContentBtn(arrowType);
    y += BTN_HEIGHT + 4;
    customContentBottom = y;
  }

  private void buildStyleTab(int left, int y, int halfW) {
    addContentBtn(new GuiButton(BTN_SIGN_COLOR, left, y, halfW, BTN_HEIGHT, ""));
    addContentBtn(new GuiButton(BTN_CORNER_STYLE, left + halfW + 4, y, halfW, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 3;
    addContentBtn(new GuiButton(BTN_MOUNT_TYPE, left, y, FIELD_WIDTH, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 3;
    GuiButton doubleSided =
        new GuiButton(BTN_DOUBLE_SIDED, left, y, halfW, BTN_HEIGHT, "");
    // A flat blade has a block behind it; there is no reverse to letter.
    doubleSided.enabled = data.getMountType().canBeDoubleSided();
    addContentBtn(doubleSided);
    addContentBtn(new GuiButton(BTN_EXTRUDED_FRAME, left + halfW + 4, y, halfW, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 6;

    addContentBtn(new GuiButton(BTN_BORDER_DOWN, left, y, 30, BTN_HEIGHT, "-"));
    addContentBtn(new GuiButton(BTN_BORDER_UP, left + FIELD_WIDTH - 30, y, 30, BTN_HEIGHT, "+"));
    y += BTN_HEIGHT + 3;
    addContentBtn(new GuiButton(BTN_MIN_WIDTH_DOWN, left, y, 30, BTN_HEIGHT, "-"));
    addContentBtn(new GuiButton(BTN_MIN_WIDTH_UP, left + FIELD_WIDTH - 30, y, 30, BTN_HEIGHT,
        "+"));
    y += BTN_HEIGHT + 3;
    addContentBtn(new GuiButton(BTN_MIN_HEIGHT_DOWN, left, y, 30, BTN_HEIGHT, "-"));
    addContentBtn(new GuiButton(BTN_MIN_HEIGHT_UP, left + FIELD_WIDTH - 30, y, 30, BTN_HEIGHT,
        "+"));
    y += BTN_HEIGHT + 6;

    addContentBtn(new GuiButton(BTN_INTERNAL_LIGHT, left, y, FIELD_WIDTH, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 3;
    GuiButton lightMode = new GuiButton(BTN_LIGHT_MODE, left, y, FIELD_WIDTH, BTN_HEIGHT, "");
    lightMode.enabled = data.hasInternalLight();
    addContentBtn(lightMode);
    y += BTN_HEIGHT + 6;

    addContentBtn(new GuiButton(BTN_TEMPLATE, left, y, FIELD_WIDTH, BTN_HEIGHT, ""));
    y += BTN_HEIGHT + 3;
    addContentBtn(new GuiButton(BTN_COPY, left, y, halfW, BTN_HEIGHT, "Copy Sign"));
    GuiButton paste = new GuiButton(BTN_PASTE, left + halfW + 4, y, halfW, BTN_HEIGHT,
        "Paste Sign");
    paste.enabled = clipboardJson != null;
    addContentBtn(paste);
    y += BTN_HEIGHT + 4;
    customContentBottom = y;
  }

  // ----------------------------------------------------------------------- drawing ----

  @Override
  protected void drawTitle(int centerX) {
    drawCenteredString(fontRenderer, "Dynamic Street Sign", centerX, 10, 0x66CCFF);
  }

  @Override
  protected void drawTab(int left, int y, int centerX) {
    switch (currentTab) {
      case TAB_TEXT:
        drawTextTabLabels(left, centerX);
        break;
      case TAB_BLADE2:
        drawBlade2TabLabels(left, centerX);
        break;
      case TAB_STYLE:
        drawStyleTabLabels(y, centerX);
        break;
      case TAB_PREVIEW:
        drawPreviewTab(left, y);
        break;
      default:
        break;
    }
  }

  private void drawBlade2TabLabels(int left, int centerX) {
    boolean on = data.hasLowerBlade();
    for (GuiButton btn : buttonList) {
      if (btn.id == BTN_LOWER_BLADE) {
        btn.displayString = "Second Blade: " + (on ? "ON" : "OFF");
      }
    }
    boolean postTop = data.getMountType().isPostTop();
    drawScrolledCenteredString(TextFormatting.GRAY + (postTop
            ? "Crosses the first blade on the post, sharing"
            : "Hangs below the first blade, sharing"),
        centerX, labelYBladeHint, 0xAAAAAA);
    drawScrolledCenteredString(TextFormatting.GRAY + "its size, style and text size",
        centerX, labelYBladeHint + PREVIEW_LINE_HEIGHT, 0xAAAAAA);
    if (on) {
      drawTextTabLabels(left, centerX);
    }
  }

  private void drawTextTabLabels(int left, int centerX) {
    StreetSignLegend legend = activeLegend();
    for (GuiButton btn : buttonList) {
      switch (btn.id) {
        case BTN_BLADE_TURN:
          btn.displayString = "Points: " + legend.getBladeTurnName();
          break;
        case BTN_BLOCK_POSITION:
          btn.displayString = "Block: " + legend.getBlockPosition().getFriendlyName();
          break;
        case BTN_BLOCK_VERTICAL:
          btn.displayString = "Block Number Height: "
              + legend.getBlockVertical().getFriendlyName();
          break;
        case BTN_EMBLEM_KIND:
          btn.displayString = legend.getEmblemKind().getFriendlyName();
          break;
        case BTN_EMBLEM_POSITION:
          btn.displayString = "Side: " + legend.getEmblemPosition().getFriendlyName();
          break;
        case BTN_ARROW_POSITION:
          btn.displayString = "Arrow: " + legend.getArrowPosition().getFriendlyName();
          break;
        case BTN_ARROW_TYPE:
          btn.displayString = legend.getArrowType().getFriendlyName();
          break;
        case BTN_AFFIX_VERTICAL:
          btn.displayString = "Prefix / Suffix Align: "
              + data.getAffixVertical().getFriendlyName();
          break;
        default:
          break;
      }
    }

    drawScrolledString("Prefix", left, labelYAffixRow, 0xAAAAAA);
    drawScrolledString("Street Name", left + 38, labelYAffixRow, 0xAAAAAA);
    drawScrolledString("Suffix", left + FIELD_WIDTH - 44, labelYAffixRow, 0xAAAAAA);
    drawScrolledString("City / district line (optional)", left, labelYCityRow - 10, 0xAAAAAA);
    if (labelYBladeTurn >= 0) {
      drawScrolledString("Which way this blade points", left, labelYBladeTurn, 0xAAAAAA);
    }
    if (currentTab == TAB_TEXT) {
      drawScrolledCenteredString(String.format("Text Size: %.2fx", data.getTextScale()),
          centerX, labelYTextScale + 5, 0xFFFFFF);
    }
    drawScrolledString("Block no.", left, labelYBlockRow - 9, 0xAAAAAA);

    if (legend.getEmblemKind() == StreetSignEmblemKind.SHIELD) {
      drawScrolledCenteredString(legend.getShieldType().getFriendlyName(), centerX,
          labelYShieldRow + 5, 0xFFFFFF);
      drawScrolledString("Route number", left, labelYShieldRow + BTN_HEIGHT + 3 - 9, 0xAAAAAA);
    } else if (legend.getEmblemKind() == StreetSignEmblemKind.LOGO) {
      drawScrolledCenteredString(legend.getLogoType().getFriendlyName(), centerX,
          labelYShieldRow + 5, 0xFFFFFF);
    }
  }

  private void drawStyleTabLabels(int y, int centerX) {
    for (GuiButton btn : buttonList) {
      switch (btn.id) {
        case BTN_SIGN_COLOR:
          btn.displayString = colorLabel("", data.getSignColor(), btn.width);
          break;
        case BTN_CORNER_STYLE:
          btn.displayString = "Corners: " + data.getCornerStyle().getFriendlyName();
          break;
        case BTN_MOUNT_TYPE:
          btn.displayString = "Mount: " + data.getMountType().getFriendlyName()
              + (tileEntity.isMountFixed() ? " (fixed)" : "");
          btn.enabled = !tileEntity.isMountFixed();
          break;
        case BTN_DOUBLE_SIDED:
          btn.displayString = "Both Sides: "
              + (data.isDoubleSidedRequested() ? "ON" : "OFF");
          break;
        case BTN_EXTRUDED_FRAME:
          btn.displayString = "Frame: " + (data.hasExtrudedFrame() ? "ON" : "OFF");
          break;
        case BTN_INTERNAL_LIGHT:
          btn.displayString = "Internal Illumination: "
              + (data.hasInternalLight() ? "ON" : "OFF");
          break;
        case BTN_LIGHT_MODE:
          btn.displayString = "Lights: " + data.getLightMode().getFriendlyName();
          break;
        case BTN_TEMPLATE:
          btn.displayString = "Apply Template: " + StreetSignTemplates.getName(templateIndex);
          break;
        default:
          break;
      }
    }

    int row = y + (BTN_HEIGHT + 3) * 2 + BTN_HEIGHT + 6;
    drawScrolledCenteredString("Border: " + data.getBorderWidth(), centerX, row + 5, 0xFFFFFF);
    row += BTN_HEIGHT + 3;
    drawScrolledCenteredString(
        String.format("Min Width: %d px (%.2f blk)", data.getMinWidth(),
            data.getMinWidth() / 16.0f), centerX, row + 5, 0xFFFFFF);
    row += BTN_HEIGHT + 3;
    drawScrolledCenteredString(
        String.format("Min Height: %d px (%.2f blk)", data.getMinHeight(),
            data.getMinHeight() / 16.0f), centerX, row + 5, 0xFFFFFF);

    if (!data.getMountType().canBeDoubleSided()) {
      drawScrolledCenteredString(
          TextFormatting.GRAY + "A flat blade has no exposed reverse", centerX,
          y + (BTN_HEIGHT + 3) * 2 + BTN_HEIGHT - 8, 0xAAAAAA);
    }
  }

  @Override
  protected float[] previewBox() {
    return previewRenderer.computePreviewBox(data);
  }

  @Override
  protected void renderPreview() {
    previewRenderer.renderForGui(data);
  }

  @Override
  protected void rebuildPreviewLines() {
    previewLines.clear();
    if (data.hasLowerBlade()) {
      previewLines.add("Blade 1: " + legendSummary(data));
      previewLines.add("Blade 2: " + legendSummary(data.getLowerBlade()));
    } else {
      previewLines.add("Legend: " + legendSummary(data));
      if (data.hasCityText()) {
        previewLines.add("City line: " + data.getCityText());
      }
    }
    previewLines.add("Mount: " + data.getMountType().getFriendlyName()
        + (data.isDoubleSided() ? " (both sides)" : " (front only)"));
    previewLines.add("Color: " + data.getSignColor().getFriendlyName()
        + ", border " + data.getBorderWidth()
        + ", " + data.getCornerStyle().getFriendlyName().toLowerCase(Locale.ROOT) + " corners"
        + (data.hasExtrudedFrame() ? ", framed" : ""));
    previewLines.add("Lighting: " + (data.hasInternalLight()
        ? "internal, " + data.getLightMode().getFriendlyName() : "none"));
    addSlotLines(data.hasLowerBlade() ? "Blade 1 " : "", data);
    if (data.hasLowerBlade()) {
      addSlotLines("Blade 2 ", data.getLowerBlade());
    }
  }

  /**
   * The legend as it reads along the name line. A stacked pair has no room for a separate city
   * line per blade in the summary, so there the city line follows after a slash.
   */
  private String legendSummary(StreetSignLegend legend) {
    StringBuilder text = new StringBuilder();
    if (!legend.getPrefix().isEmpty()) {
      text.append(legend.getPrefix()).append(' ');
    }
    text.append(legend.getStreetName());
    if (!legend.getSuffix().isEmpty()) {
      text.append(' ').append(legend.getSuffix());
    }
    if (data.hasLowerBlade() && legend.hasCityText()) {
      text.append(" / ").append(legend.getCityText());
    }
    return text.toString();
  }

  /**
   * One summary line per side slot a blade actually shows.
   *
   * @param bladeLabel prefixed to each line to say which blade it belongs to; empty for a
   *                   single blade, which keeps the lines it always had
   */
  private void addSlotLines(String bladeLabel, StreetSignLegend legend) {
    if (legend.hasBlockNumber()) {
      previewLines.add(bladeLabel + "Block number: " + legend.getBlockNumber() + " ("
          + legend.getBlockPosition().getFriendlyName().toLowerCase(Locale.ROOT) + ", "
          + legend.getBlockVertical().getFriendlyName().toLowerCase(Locale.ROOT) + ")");
    }
    if (legend.hasEmblem()) {
      String what = legend.getEmblemKind() == StreetSignEmblemKind.SHIELD
          ? legend.getShieldType().getFriendlyName()
          + (legend.getShieldRoute().isEmpty() ? "" : " " + legend.getShieldRoute())
          : legend.getLogoType().getFriendlyName();
      previewLines.add(bladeLabel + "Emblem: " + what + " ("
          + legend.getEmblemPosition().getFriendlyName().toLowerCase(Locale.ROOT) + ")");
    }
    if (legend.hasArrow()) {
      previewLines.add(bladeLabel + "Arrow: " + legend.getArrowType().getFriendlyName() + " ("
          + legend.getArrowPosition().getFriendlyName().toLowerCase(Locale.ROOT) + ")");
    }
  }

  // ------------------------------------------------------------------------- input ----

  /**
   * The blade the legend controls on the current tab edit: the lower blade on the Blade 2 tab
   * while it is switched on, otherwise the sign itself, whose inherited legend is the upper
   * blade.
   */
  private StreetSignLegend activeLegend() {
    if (currentTab == TAB_BLADE2 && data.hasLowerBlade()) {
      return data.getLowerBlade();
    }
    return data;
  }

  /** Pushes every visible text field's contents into the blade the current tab edits. */
  @Override
  protected void syncFields() {
    StreetSignLegend legend = activeLegend();
    if (prefixField != null) {
      legend.setPrefix(prefixField.getText());
    }
    if (nameField != null) {
      legend.setStreetName(nameField.getText());
    }
    if (suffixField != null) {
      legend.setSuffix(suffixField.getText());
    }
    if (cityField != null) {
      legend.setCityText(cityField.getText());
    }
    if (blockField != null) {
      legend.setBlockNumber(blockField.getText());
    }
    if (routeField != null) {
      legend.setShieldRoute(routeField.getText());
    }
  }

  @Override
  protected boolean save() {
    CsmRoads.NETWORK.sendToServer(
        new DynamicStreetSignUpdatePacket(tileEntity.getPos(), data.toJson()));
    return true;
  }

  @Override
  protected void contentPressed(int id) {
    // Any button press can be preceded by typing, and several rebuild the tab (dropping the
    // fields), so capture what is typed before acting on the press.
    syncFields();
    StreetSignLegend legend = activeLegend();

    switch (id) {
      // --- Text tab ---
      case BTN_TEXT_SCALE_DOWN:
        data.setTextScale(data.getTextScale() - 0.1f);
        break;
      case BTN_TEXT_SCALE_UP:
        data.setTextScale(data.getTextScale() + 0.1f);
        break;
      case BTN_BLOCK_POSITION:
        legend.cycleBlockPosition();
        break;
      case BTN_BLOCK_VERTICAL:
        legend.cycleBlockVertical();
        break;
      case BTN_EMBLEM_KIND:
        legend.cycleEmblemKind();
        break;
      case BTN_EMBLEM_POSITION:
        legend.cycleEmblemPosition();
        break;
      case BTN_SHIELD_TYPE_PREV:
        legend.setShieldType(legend.getShieldType().prev());
        break;
      case BTN_SHIELD_TYPE_NEXT:
        legend.setShieldType(legend.getShieldType().next());
        break;
      case BTN_LOGO_TYPE_PREV:
        legend.setLogoType(legend.getLogoType().prev());
        break;
      case BTN_LOGO_TYPE_NEXT:
        legend.setLogoType(legend.getLogoType().next());
        break;
      case BTN_ARROW_POSITION:
        legend.cycleArrowPosition();
        break;
      case BTN_ARROW_TYPE:
        legend.setArrowType(legend.getArrowType().next());
        break;
      case BTN_AFFIX_VERTICAL:
        data.cycleAffixVertical();
        break;
      case BTN_LOWER_BLADE:
        if (data.hasLowerBlade()) {
          parkedLowerBlade = data.getLowerBlade();
          data.setLowerBlade(null);
        } else {
          data.setLowerBlade(parkedLowerBlade != null
              ? parkedLowerBlade : StreetSignData.newLowerBlade());
        }
        break;

      // --- Style tab ---
      case BTN_BLADE_TURN:
        activeLegend().cycleBladeTurn(isShiftKeyDown() ? -1 : 1);
        break;
      case BTN_SIGN_COLOR:
        data.cycleSignColor();
        break;
      case BTN_CORNER_STYLE:
        data.cycleCornerStyle();
        break;
      case BTN_MOUNT_TYPE:
        data.cycleMountType();
        break;
      case BTN_DOUBLE_SIDED:
        data.toggleDoubleSided();
        break;
      case BTN_EXTRUDED_FRAME:
        data.toggleExtrudedFrame();
        break;
      case BTN_BORDER_DOWN:
        data.setBorderWidth(data.getBorderWidth() - 1);
        break;
      case BTN_BORDER_UP:
        data.setBorderWidth(data.getBorderWidth() + 1);
        break;
      case BTN_MIN_WIDTH_DOWN:
        data.setMinWidth(data.getMinWidth() - MIN_SIZE_STEP);
        break;
      case BTN_MIN_WIDTH_UP:
        data.setMinWidth(data.getMinWidth() + MIN_SIZE_STEP);
        break;
      case BTN_MIN_HEIGHT_DOWN:
        data.setMinHeight(data.getMinHeight() - MIN_SIZE_STEP);
        break;
      case BTN_MIN_HEIGHT_UP:
        data.setMinHeight(data.getMinHeight() + MIN_SIZE_STEP);
        break;
      case BTN_INTERNAL_LIGHT:
        data.toggleInternalLight();
        break;
      case BTN_LIGHT_MODE:
        data.cycleLightMode();
        break;
      case BTN_TEMPLATE:
        data = StreetSignTemplates.get(templateIndex);
        templateIndex = (templateIndex + 1) % StreetSignTemplates.count();
        break;
      case BTN_COPY:
        clipboardJson = data.toJson();
        break;
      case BTN_PASTE:
        if (clipboardJson != null) {
          data = StreetSignData.fromJson(clipboardJson);
        }
        break;
      default:
        return;
    }
    // Most controls change which widgets belong on the tab (a chosen emblem kind adds its
    // chooser, a flat mount disables the back-face toggle), so rebuild rather than trying to
    // patch individual buttons.
    initGui();
  }
}

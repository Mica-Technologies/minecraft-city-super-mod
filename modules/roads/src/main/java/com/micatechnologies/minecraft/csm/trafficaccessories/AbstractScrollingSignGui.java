package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmScrollViewport;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignColor;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * The frame of the dynamic sign editors: a strip of tabs, a Save and Cancel row, and between them
 * the current tab's content, which scrolls with the wheel. A widget scrolled out of the way is
 * hidden rather than only moved, so it cannot take clicks or show through the fixed strips. Also
 * the live preview that the last tab of both editors shows.
 */
abstract class AbstractScrollingSignGui extends GuiScreen {

  /** The button of the first tab; the others follow in order. */
  private static final int BTN_FIRST_TAB = 100;
  private static final int BTN_SAVE = 200;
  private static final int BTN_CANCEL = 201;

  static final int FIELD_WIDTH = 240;
  static final int BTN_HEIGHT = 18;
  static final int PREVIEW_LINE_HEIGHT = 11;
  private static final int SCROLL_STEP = 12;
  private static final int SCROLLBAR_WIDTH = 4;
  /** Height of the sign's picture at the top of the preview tab. */
  private static final int PREVIEW_VISUAL_HEIGHT = 100;

  private final String[] tabNames;
  int currentTab = 0;

  int tabContentScroll = 0;
  private int tabContentMaxScroll = 0;
  private int viewportTop = 0;
  private int viewportBottom = 0;

  private final List<GuiButton> contentButtons = new ArrayList<>();
  private final List<Integer> contentButtonNaturalY = new ArrayList<>();
  private final List<GuiTextField> contentTextFields = new ArrayList<>();
  private final List<Integer> contentTextFieldNaturalY = new ArrayList<>();

  /** Where the content that is not a widget ends, set while a tab is built. */
  int customContentBottom = 0;

  /** The summary under the preview. */
  final List<String> previewLines = new ArrayList<>();

  /** Constructs the editor with these tabs. */
  AbstractScrollingSignGui(String... tabNames) {
    this.tabNames = tabNames;
  }

  /** Adds the current tab's widgets, from {@code y} down. */
  protected abstract void buildTab(int left, int y, int halfW);

  /** Draws the title above the tabs. */
  protected abstract void drawTitle(int centerX);

  /** Draws the current tab's labels, and writes those of its buttons. */
  protected abstract void drawTab(int left, int y, int centerX);

  /** Writes what is typed in the text fields into the sign being edited. */
  protected abstract void syncFields();

  /** Acts on a press of one of the content's buttons. */
  protected abstract void contentPressed(int id);

  /** Sends the sign to the server; false keeps the editor open. */
  protected abstract boolean save();

  /** Fills {@link #previewLines}. */
  protected abstract void rebuildPreviewLines();

  /** What the preview has to fit, in sign pixels: its centre x and y, its width and its height. */
  protected abstract float[] previewBox();

  /** Draws the sign for the preview, in sign pixels. */
  protected abstract void renderPreview();

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    super.initGui();
    buttonList.clear();
    contentButtons.clear();
    contentButtonNaturalY.clear();
    contentTextFields.clear();
    contentTextFieldNaturalY.clear();

    ScaledResolution sr = new ScaledResolution(this.mc);
    int left = sr.getScaledWidth() / 2 - FIELD_WIDTH / 2;
    int tabWidth = FIELD_WIDTH / tabNames.length;
    int startY = 25;
    int bottomY = sr.getScaledHeight() - 30;

    viewportTop = startY + BTN_HEIGHT + 6;
    viewportBottom = bottomY - 4;
    customContentBottom = 0;

    for (int i = 0; i < tabNames.length; i++) {
      GuiButton tab = new GuiButton(BTN_FIRST_TAB + i, left + tabWidth * i, startY, tabWidth,
          BTN_HEIGHT, tabNames[i]);
      tab.enabled = currentTab != i;
      buttonList.add(tab);
    }

    int halfW = (FIELD_WIDTH - 4) / 2;
    buildTab(left, viewportTop, halfW);

    buttonList.add(new GuiButton(BTN_SAVE, left, bottomY, halfW, BTN_HEIGHT, "Save"));
    buttonList.add(
        new GuiButton(BTN_CANCEL, left + halfW + 4, bottomY, halfW, BTN_HEIGHT, "Cancel"));

    recomputeMaxScroll();
    applyTabScroll();
  }

  /** Shows a tab from its top. */
  final void showTab(int tab) {
    currentTab = tab;
    tabContentScroll = 0;
    initGui();
  }

  final void addContentBtn(GuiButton btn) {
    contentButtons.add(btn);
    contentButtonNaturalY.add(btn.y);
    buttonList.add(btn);
  }

  /** Adds a text field to the current tab. */
  final GuiTextField addContentField(int id, int x, int y, int width, int maxLength,
      String text) {
    GuiTextField field = new GuiTextField(id, fontRenderer, x, y, width, BTN_HEIGHT);
    field.setMaxStringLength(maxLength);
    field.setText(text);
    contentTextFields.add(field);
    contentTextFieldNaturalY.add(field.y);
    return field;
  }

  private void recomputeMaxScroll() {
    int maxBottom = viewportTop;
    for (int i = 0; i < contentButtons.size(); i++) {
      int bottom = contentButtonNaturalY.get(i) + contentButtons.get(i).height;
      if (bottom > maxBottom) {
        maxBottom = bottom;
      }
    }
    for (int i = 0; i < contentTextFields.size(); i++) {
      int bottom = contentTextFieldNaturalY.get(i) + contentTextFields.get(i).height;
      if (bottom > maxBottom) {
        maxBottom = bottom;
      }
    }
    if (customContentBottom > maxBottom) {
      maxBottom = customContentBottom;
    }
    int extent = maxBottom - viewportTop;
    tabContentMaxScroll = Math.max(0, extent - (viewportBottom - viewportTop));
    tabContentScroll = Math.max(0, Math.min(tabContentMaxScroll, tabContentScroll));
  }

  private void applyTabScroll() {
    for (int i = 0; i < contentButtons.size(); i++) {
      GuiButton btn = contentButtons.get(i);
      int scrolledY = contentButtonNaturalY.get(i) - tabContentScroll;
      btn.y = scrolledY;
      // Fully inside, not merely overlapping: a button half under the Save row is invisible
      // but still clickable, and vanilla presses every button under the cursor, not the first.
      btn.visible = CsmScrollViewport.isRowVisible(scrolledY, btn.height, viewportTop,
          viewportBottom);
    }
    for (int i = 0; i < contentTextFields.size(); i++) {
      GuiTextField field = contentTextFields.get(i);
      int scrolledY = contentTextFieldNaturalY.get(i) - tabContentScroll;
      field.y = scrolledY;
      field.setVisible(CsmScrollViewport.isRowVisible(scrolledY, field.height, viewportTop,
          viewportBottom));
    }
  }

  // ----------------------------------------------------------------------- drawing ----

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();

    int centerX = new ScaledResolution(this.mc).getScaledWidth() / 2;
    int left = centerX - FIELD_WIDTH / 2;

    drawTitle(centerX);
    drawTab(left, viewportTop, centerX);
    for (GuiTextField field : contentTextFields) {
      if (field.getVisible()) {
        field.drawTextBox();
      }
    }

    super.drawScreen(mouseX, mouseY, partialTicks);

    if (tabContentMaxScroll > 0) {
      int trackX = left + FIELD_WIDTH + 4;
      int trackHeight = viewportBottom - viewportTop;
      int totalContent = trackHeight + tabContentMaxScroll;
      int thumbHeight = Math.max(8, (trackHeight * trackHeight) / totalContent);
      int thumbY = viewportTop
          + (trackHeight - thumbHeight) * tabContentScroll / tabContentMaxScroll;
      drawRect(trackX, viewportTop, trackX + SCROLLBAR_WIDTH, viewportTop + trackHeight,
          0x55000000);
      drawRect(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xCCAAAAAA);
    }
  }

  final void drawScrolledString(String text, int x, int naturalY, int color) {
    int y = naturalY - tabContentScroll;
    if (CsmScrollViewport.isRowVisible(y, fontRenderer.FONT_HEIGHT, viewportTop, viewportBottom)) {
      drawString(fontRenderer, text, x, y, color);
    }
  }

  final void drawScrolledCenteredString(String text, int x, int naturalY, int color) {
    int y = naturalY - tabContentScroll;
    if (CsmScrollViewport.isRowVisible(y, fontRenderer.FONT_HEIGHT, viewportTop, viewportBottom)) {
      drawCenteredString(fontRenderer, text, x, y, color);
    }
  }

  /**
   * A colour button's label that fits its button: the prefix and full name, else the prefix and
   * short name, else the short name alone.
   */
  final String colorLabel(String prefix, GuideSignColor color, int buttonWidth) {
    int room = buttonWidth - 8;
    String full = prefix + color.getFriendlyName();
    if (fontRenderer.getStringWidth(full) <= room) {
      return full;
    }
    String shortened = prefix + color.getShortName();
    if (fontRenderer.getStringWidth(shortened) <= room) {
      return shortened;
    }
    return color.getShortName();
  }

  // ----------------------------------------------------------------------- preview ----

  /** Builds the preview tab. */
  final void buildPreviewTab(int y) {
    rebuildPreviewLines();
    customContentBottom = y + PREVIEW_VISUAL_HEIGHT + 4
        + previewLines.size() * PREVIEW_LINE_HEIGHT;
  }

  /** Draws the preview tab. */
  final void drawPreviewTab(int left, int y) {
    drawVisualPreview(left, y);
    int lineY = y + PREVIEW_VISUAL_HEIGHT + 4;
    for (String line : previewLines) {
      drawScrolledString(line, left, lineY, 0xFFFFFF);
      lineY += PREVIEW_LINE_HEIGHT;
    }
  }

  /**
   * Live WYSIWYG preview drawn through the TESR's own render path, scaled to fit the box and
   * scissor-clipped to it. The transform flips Y because sign pixel space is +Y up, and flips
   * Z because GUI ortho treats larger z as closer while the readable face sits at smaller z
   * than the back. No X mirror: the TESR applies its own only in world space.
   */
  private void drawVisualPreview(int left, int naturalY) {
    int boxTop = naturalY - tabContentScroll;
    if (boxTop + PREVIEW_VISUAL_HEIGHT < viewportTop || boxTop > viewportBottom) {
      return;
    }
    // The preview scrolls with the rest of the tab, so everything it draws is clipped to the
    // viewport as well as to its own box -- past the strips it would land on the tab buttons or
    // the Save row.
    int clipTop = Math.max(boxTop, viewportTop);
    int clipBottom = Math.min(boxTop + PREVIEW_VISUAL_HEIGHT, viewportBottom);
    if (clipBottom <= clipTop) {
      return;
    }
    // Dark, so that white borders and light sign colours stay visible.
    drawRect(left, clipTop, left + FIELD_WIDTH, clipBottom, 0xFF2A2A2E);

    float[] box = previewBox();
    float scale = Math.min((FIELD_WIDTH - 8) / Math.max(1.0f, box[2]),
        (PREVIEW_VISUAL_HEIGHT - 8) / Math.max(1.0f, box[3]));

    // glScissor takes real pixels, from the bottom up.
    int f = new ScaledResolution(mc).getScaleFactor();
    GL11.glEnable(GL11.GL_SCISSOR_TEST);
    GL11.glScissor(left * f, mc.displayHeight - clipBottom * f,
        FIELD_WIDTH * f, (clipBottom - clipTop) * f);

    GlStateManager.pushMatrix();
    GlStateManager.translate(left + FIELD_WIDTH / 2.0f, boxTop + PREVIEW_VISUAL_HEIGHT / 2.0f,
        120);
    GlStateManager.scale(scale, -scale, -1.0f);
    GlStateManager.translate(-box[0], -box[1], 0.0f);
    GlStateManager.enableDepth();
    renderPreview();
    GlStateManager.popMatrix();

    GL11.glDisable(GL11.GL_SCISSOR_TEST);

    // Reset depth so the preview's z-layered quads cannot occlude later GUI drawing.
    GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    GlStateManager.disableLighting();
    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
  }

  // ------------------------------------------------------------------------- input ----

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_ESCAPE) {
      this.mc.displayGuiScreen(null);
      return;
    }
    for (GuiTextField field : contentTextFields) {
      if (field.getVisible() && field.isFocused()) {
        field.textboxKeyTyped(typedChar, keyCode);
        syncFields();
        return;
      }
    }
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    for (GuiTextField field : contentTextFields) {
      if (field.getVisible()) {
        field.mouseClicked(mouseX, mouseY, mouseButton);
      }
    }
    if (!contentClicked(mouseX, mouseY)) {
      super.mouseClicked(mouseX, mouseY, mouseButton);
    }
  }

  /** A click on content that is not pressed as a button; true when it was taken. */
  protected boolean contentClicked(int mouseX, int mouseY) {
    return false;
  }

  @Override
  public void handleMouseInput() throws IOException {
    super.handleMouseInput();
    int scroll = Mouse.getEventDWheel();
    if (scroll != 0 && tabContentMaxScroll > 0) {
      int delta = scroll > 0 ? -SCROLL_STEP : SCROLL_STEP;
      int previous = tabContentScroll;
      tabContentScroll = Math.max(0, Math.min(tabContentMaxScroll, tabContentScroll + delta));
      if (tabContentScroll != previous) {
        applyTabScroll();
      }
    }
  }

  @Override
  public void updateScreen() {
    for (GuiTextField field : contentTextFields) {
      field.updateCursorCounter();
    }
  }

  @Override
  @ParametersAreNonnullByDefault
  protected void actionPerformed(GuiButton button) {
    int tab = button.id - BTN_FIRST_TAB;
    if (tab >= 0 && tab < tabNames.length) {
      syncFields();
      showTab(tab);
    } else if (button.id == BTN_SAVE) {
      syncFields();
      if (save()) {
        this.mc.displayGuiScreen(null);
      }
    } else if (button.id == BTN_CANCEL) {
      this.mc.displayGuiScreen(null);
    } else {
      contentPressed(button.id);
    }
  }

  @Override
  public boolean doesGuiPauseGame() {
    return true;
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
  }
}

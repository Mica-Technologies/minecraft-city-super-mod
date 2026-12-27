package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityPortableMessageSignUpdatePacket;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.input.Keyboard;

/**
 * The settings screen of a message sign: its pages of three lines and how long each shows, and
 * whatever the kind of sign adds.
 */
abstract class AbstractMessageSignGui extends GuiScreen {

  static final int BTN_SAVE = 0;
  static final int BTN_CANCEL = 1;
  private static final int BTN_PREV_PAGE = 2;
  private static final int BTN_NEXT_PAGE = 3;
  private static final int BTN_ADD_PAGE = 4;
  private static final int BTN_REMOVE_PAGE = 5;
  static final int BTN_SPEED_DOWN = 7;
  static final int BTN_SPEED_UP = 8;

  static final int FIELD_WIDTH = 200;
  private static final int FIELD_HEIGHT = 20;
  private static final int LINES = 3;
  private static final int MAX_PAGES = 8;

  final TileEntityPortableMessageSign tileEntity;
  private final String title;
  private final int topOffset;
  private final int maxLineLength;

  /** The distance between rows, and the width of a button that shares its row with another. */
  final int rowStep;
  final int halfWidth;

  private final List<String[]> pages = new ArrayList<>();
  private int currentPage = 0;
  int cycleSpeed;

  private final GuiTextField[] lineFields = new GuiTextField[LINES];

  private GuiButton prevPageBtn;
  private GuiButton nextPageBtn;
  private GuiButton addPageBtn;
  private GuiButton removePageBtn;

  /**
   * Constructs the screen.
   *
   * @param tileEntity    the sign
   * @param title         the screen's title
   * @param topOffset     how far above the middle of the screen the first row is
   * @param rowStep       the distance between rows
   * @param halfWidth     the width of a button that shares its row with another
   * @param maxLineLength the most characters a line holds
   */
  AbstractMessageSignGui(TileEntityPortableMessageSign tileEntity, String title, int topOffset,
      int rowStep, int halfWidth, int maxLineLength) {
    this.tileEntity = tileEntity;
    this.title = title;
    this.topOffset = topOffset;
    this.rowStep = rowStep;
    this.halfWidth = halfWidth;
    this.maxLineLength = maxLineLength;
    for (int i = 0; i < tileEntity.getPageCount(); i++) {
      String[] src = tileEntity.getPage(i);
      pages.add(new String[]{src[0], src[1], src[2]});
    }
    this.cycleSpeed = tileEntity.getCycleSpeed();
  }

  /**
   * Adds the buttons below the page editor: the first row holds the speed's two, and Save and
   * Cancel are among the rest.
   *
   * @param left the left edge of the {@link #FIELD_WIDTH} wide column
   * @param row  the top of the first row
   */
  protected abstract void addSettings(int left, int row);

  /** The middle of the speed's label, from the left edge of the column. */
  protected abstract int speedLabelX();

  /** Writes the settings on their buttons. */
  protected abstract void updateLabels();

  /** Changes the setting a button is for. */
  protected abstract void settingPressed(int id);

  /** The packet that sends the pages and the settings to the server. */
  protected abstract TileEntityPortableMessageSignUpdatePacket packet(List<String[]> pages);

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    super.initGui();
    buttonList.clear();

    int left = width / 2 - FIELD_WIDTH / 2;
    int row = height / 2 - topOffset;

    // Page navigation
    prevPageBtn = addButton(new GuiButton(BTN_PREV_PAGE, left, row, 40, 20, "< Prev"));
    nextPageBtn = addButton(
        new GuiButton(BTN_NEXT_PAGE, left + FIELD_WIDTH - 40, row, 40, 20, "Next >"));
    row += rowStep;

    // Text fields
    for (int i = 0; i < LINES; i++) {
      lineFields[i] =
          new GuiTextField(10 + i, fontRenderer, left, row, FIELD_WIDTH, FIELD_HEIGHT);
      lineFields[i].setMaxStringLength(maxLineLength);
      row += rowStep;
    }
    lineFields[0].setFocused(true);

    // Add/remove page
    addPageBtn = addButton(new GuiButton(BTN_ADD_PAGE, left, row, halfWidth, 20, "+ Add Page"));
    removePageBtn = addButton(new GuiButton(BTN_REMOVE_PAGE, left + FIELD_WIDTH - halfWidth, row,
        halfWidth, 20, "- Remove Page"));
    row += rowStep;

    addSettings(left, row);

    loadPageFields();
    updateButtonStates();
  }

  private void loadPageFields() {
    String[] page = pages.get(currentPage);
    for (int i = 0; i < LINES; i++) {
      lineFields[i].setText(page[i]);
    }
  }

  private void savePageFields() {
    String[] page = pages.get(currentPage);
    for (int i = 0; i < LINES; i++) {
      page[i] = lineFields[i].getText();
    }
  }

  private void updateButtonStates() {
    prevPageBtn.enabled = currentPage > 0;
    nextPageBtn.enabled = currentPage < pages.size() - 1;
    addPageBtn.enabled = pages.size() < MAX_PAGES;
    removePageBtn.enabled = pages.size() > 1;
    updateLabels();
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();

    int centerX = width / 2;
    int top = height / 2 - topOffset;

    drawCenteredString(fontRenderer, title, centerX, top - 15, 0xFFAA00);

    // Page indicator
    String pageLabel = "Page " + (currentPage + 1) + " of " + pages.size();
    drawCenteredString(fontRenderer, pageLabel, centerX, top + 6, 0xFFFFFF);

    // Speed label
    drawCenteredString(fontRenderer, "Speed: " + cycleSpeed + "s",
        centerX - FIELD_WIDTH / 2 + speedLabelX(), top + 5 * rowStep + 6, 0xFFFFFF);

    for (GuiTextField field : lineFields) {
      field.drawTextBox();
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_TAB) {
      int next = lineFields[0].isFocused() ? 1 : lineFields[1].isFocused() ? 2 : 0;
      for (int i = 0; i < LINES; i++) {
        lineFields[i].setFocused(i == next);
      }
      return;
    }
    for (GuiTextField field : lineFields) {
      field.textboxKeyTyped(typedChar, keyCode);
    }
    super.keyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    for (GuiTextField field : lineFields) {
      field.mouseClicked(mouseX, mouseY, mouseButton);
    }
    super.mouseClicked(mouseX, mouseY, mouseButton);
  }

  @Override
  public void updateScreen() {
    for (GuiTextField field : lineFields) {
      field.updateCursorCounter();
    }
  }

  /** Shows another page, once the one on screen is saved. */
  private void showPage(int page) {
    currentPage = page;
    loadPageFields();
    updateButtonStates();
  }

  @Override
  @ParametersAreNonnullByDefault
  protected void actionPerformed(GuiButton button) {
    switch (button.id) {
      case BTN_SAVE:
        savePageFields();
        List<String[]> toSend = new ArrayList<>();
        for (String[] p : pages) {
          toSend.add(new String[]{p[0].toUpperCase(Locale.ROOT), p[1].toUpperCase(Locale.ROOT),
              p[2].toUpperCase(Locale.ROOT)});
        }
        CsmRoads.NETWORK.sendToServer(packet(toSend));
        this.mc.displayGuiScreen(null);
        break;

      case BTN_CANCEL:
        this.mc.displayGuiScreen(null);
        break;

      case BTN_PREV_PAGE:
        if (currentPage > 0) {
          savePageFields();
          showPage(currentPage - 1);
        }
        break;

      case BTN_NEXT_PAGE:
        if (currentPage < pages.size() - 1) {
          savePageFields();
          showPage(currentPage + 1);
        }
        break;

      case BTN_ADD_PAGE:
        if (pages.size() < MAX_PAGES) {
          savePageFields();
          pages.add(new String[]{"", "", ""});
          showPage(pages.size() - 1);
        }
        break;

      case BTN_REMOVE_PAGE:
        if (pages.size() > 1) {
          pages.remove(currentPage);
          showPage(Math.min(currentPage, pages.size() - 1));
        }
        break;

      case BTN_SPEED_DOWN:
        if (cycleSpeed > 1) {
          cycleSpeed--;
        }
        break;

      case BTN_SPEED_UP:
        if (cycleSpeed < 10) {
          cycleSpeed++;
        }
        break;

      default:
        settingPressed(button.id);
        updateLabels();
        break;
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

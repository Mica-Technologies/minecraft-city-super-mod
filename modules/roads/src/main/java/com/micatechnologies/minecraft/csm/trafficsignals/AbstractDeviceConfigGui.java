package com.micatechnologies.minecraft.csm.trafficsignals;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * A device's configuration screen: a grid of "name: value" buttons, each of which steps one
 * setting on the server, and a close button. The values are read from the client's tile entity
 * every frame, so a label catches up on its own once the server has processed the click.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public abstract class AbstractDeviceConfigGui extends GuiScreen {

  private static final int BUTTON_HEIGHT = 20;
  private static final int ROW_SPACING = 22;
  private static final int COLUMN_GAP = 6;
  private static final int CLOSE_BUTTON_ID = 100;

  private final String title;
  private final String[] labels;
  private final int columns;
  private final int buttonWidth;

  /**
   * @param title       the heading
   * @param labels      the settings' names; a name's index is its button's id
   * @param columns     how many buttons stand side by side
   * @param buttonWidth the width of each button
   */
  protected AbstractDeviceConfigGui(String title, String[] labels, int columns,
      int buttonWidth) {
    this.title = title;
    this.labels = labels;
    this.columns = columns;
    this.buttonWidth = buttonWidth;
  }

  /** What a setting is at now, for its button. */
  protected abstract String getCurrentValue(int setting);

  /** Asks the server to step a setting. */
  protected abstract void sendAction(int setting);

  /** A line of small print under the title, or null for none. */
  protected String getNote() {
    return null;
  }

  private int rows() {
    return (labels.length + columns - 1) / columns;
  }

  private int topY() {
    return height / 2 - (rows() + 1) * ROW_SPACING / 2;
  }

  @Override
  public void initGui() {
    buttonList.clear();
    int leftX = width / 2 - (columns * buttonWidth + (columns - 1) * COLUMN_GAP) / 2;
    for (int i = 0; i < labels.length; i++) {
      buttonList.add(new GuiButton(i, leftX + i % columns * (buttonWidth + COLUMN_GAP),
          topY() + i / columns * ROW_SPACING, buttonWidth, BUTTON_HEIGHT, ""));
    }
    buttonList.add(new GuiButton(CLOSE_BUTTON_ID, width / 2 - buttonWidth / 2,
        topY() + rows() * ROW_SPACING + 4, buttonWidth, BUTTON_HEIGHT, "Close"));
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    for (int i = 0; i < labels.length && i < buttonList.size(); i++) {
      buttonList.get(i).displayString = labels[i] + ": " + getCurrentValue(i);
    }
    String note = getNote();
    if (note == null) {
      drawCenteredString(fontRenderer, title, width / 2, topY() - 14, 0xFFFFFF);
    } else {
      drawCenteredString(fontRenderer, title, width / 2, topY() - 24, 0xFFFFFF);
      drawCenteredString(fontRenderer, note, width / 2, topY() - 13, 0xA0A0A0);
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    if (button.id == CLOSE_BUTTON_ID) {
      mc.displayGuiScreen(null);
    } else {
      sendAction(button.id);
    }
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

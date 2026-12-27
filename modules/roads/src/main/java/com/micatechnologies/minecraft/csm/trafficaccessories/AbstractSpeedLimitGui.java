package com.micatechnologies.minecraft.csm.trafficaccessories;

import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * The settings screen of a variable speed limit sign: its posted speed, and below that whatever
 * the kind of sign adds.
 */
abstract class AbstractSpeedLimitGui extends GuiScreen {

  static final int BTN_SAVE = 0;
  static final int BTN_CANCEL = 1;
  private static final int BTN_SPEED_DOWN = 2;
  private static final int BTN_SPEED_UP = 3;

  static final int FIELD_WIDTH = 200;

  private final String title;
  private final int topOffset;
  int speedValue;

  /**
   * Constructs the screen.
   *
   * @param tileEntity the sign
   * @param title      the screen's title
   * @param topOffset  how far above the middle of the screen the first row is
   */
  AbstractSpeedLimitGui(TileEntityVariableSpeedLimit tileEntity, String title, int topOffset) {
    this.title = title;
    this.topOffset = topOffset;
    this.speedValue = tileEntity.getSpeedValue();
  }

  /**
   * Adds the buttons below the speed's row, Save and Cancel among them.
   *
   * @param left the left edge of the {@link #FIELD_WIDTH} wide column
   * @param top  the top of the speed's row
   */
  protected abstract void addSettings(int left, int top);

  /** Writes the settings on their buttons. */
  protected abstract void updateLabels();

  /** Changes the setting a button is for. */
  protected abstract void settingPressed(int id);

  /** Sends the settings to the server. */
  protected abstract void save();

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    super.initGui();
    buttonList.clear();

    int left = width / 2 - FIELD_WIDTH / 2;
    int top = height / 2 - topOffset;
    buttonList.add(new GuiButton(BTN_SPEED_DOWN, left, top, 40, 20, "- 5"));
    buttonList.add(new GuiButton(BTN_SPEED_UP, left + FIELD_WIDTH - 40, top, 40, 20, "+ 5"));
    addSettings(left, top);
    updateLabels();
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();

    int top = height / 2 - topOffset;
    drawCenteredString(fontRenderer, title, width / 2, top - 15, 0xFFAA00);
    drawCenteredString(fontRenderer, "Speed Limit: " + speedValue + " MPH", width / 2, top + 6,
        0xFFFFFF);

    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  @ParametersAreNonnullByDefault
  protected void actionPerformed(GuiButton button) {
    switch (button.id) {
      case BTN_SAVE:
        save();
        this.mc.displayGuiScreen(null);
        break;

      case BTN_CANCEL:
        this.mc.displayGuiScreen(null);
        break;

      case BTN_SPEED_DOWN:
        if (speedValue > 20) {
          speedValue -= 5;
        }
        break;

      case BTN_SPEED_UP:
        if (speedValue < 95) {
          speedValue += 5;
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

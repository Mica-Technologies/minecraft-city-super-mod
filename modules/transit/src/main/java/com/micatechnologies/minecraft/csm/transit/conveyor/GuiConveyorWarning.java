package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.transit.CsmTransit;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;

/**
 * A warning device's settings: when it warns, whether its buzzer sounds, and how long the
 * start-up warning lasts. Each change is sent at once ({@link ConveyorWarningPacket}).
 *
 * @since 2026.12
 */
public class GuiConveyorWarning extends GuiScreen {

  private static final int PANEL_W = 220;
  private static final int PANEL_H = 132;
  private static final int COLOR_PANEL = 0xFF263043;
  private static final int COLOR_HEADER = 0xFF1F2A3D;
  private static final int COLOR_TEXT = 0xFFE2EBFF;

  private static final int BTN_MODE = 1;
  private static final int BTN_SOUND = 2;
  private static final int BTN_LESS = 3;
  private static final int BTN_MORE = 4;
  private static final int BTN_DONE = 5;

  private final BlockPos pos;
  private final boolean sounds;
  private TileEntityConveyorWarning.Mode mode;
  private boolean sound;
  private int seconds;

  public GuiConveyorWarning(TileEntityConveyorWarning te, boolean sounds) {
    this.pos = te.getPos();
    this.sounds = sounds;
    this.mode = te.getMode();
    this.sound = te.isSoundOn();
    this.seconds = te.getWarnSeconds();
  }

  @Override
  public void initGui() {
    buttonList.clear();
    int x = (width - PANEL_W) / 2;
    int y = (height - PANEL_H) / 2;
    buttonList.add(new GuiButton(BTN_MODE, x + 10, y + 28, PANEL_W - 20, 20, modeLabel()));
    GuiButton soundButton = new GuiButton(BTN_SOUND, x + 10, y + 52, PANEL_W - 20, 20,
        soundLabel());
    soundButton.enabled = sounds;
    buttonList.add(soundButton);
    buttonList.add(new GuiButton(BTN_LESS, x + 10, y + 76, 20, 20, "-"));
    buttonList.add(new GuiButton(BTN_MORE, x + PANEL_W - 30, y + 76, 20, 20, "+"));
    buttonList.add(new GuiButton(BTN_DONE, x + (PANEL_W - 80) / 2, y + PANEL_H - 26, 80, 20,
        I18n.format("gui.done")));
  }

  private String modeLabel() {
    return I18n.format("csm.conveyor.warning.mode." + mode.key());
  }

  private String soundLabel() {
    return I18n.format(sounds ? (sound ? "csm.conveyor.warning.sound.on"
        : "csm.conveyor.warning.sound.off") : "csm.conveyor.warning.sound.none");
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    int x = (width - PANEL_W) / 2;
    int y = (height - PANEL_H) / 2;
    drawRect(x, y, x + PANEL_W, y + PANEL_H, COLOR_PANEL);
    drawRect(x, y, x + PANEL_W, y + 22, COLOR_HEADER);
    fontRenderer.drawString(I18n.format("csm.conveyor.warning.title"), x + 8, y + 7, COLOR_TEXT);
    drawCenteredString(fontRenderer, I18n.format("csm.conveyor.warning.seconds", seconds),
        x + PANEL_W / 2, y + 82, COLOR_TEXT);
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  @ParametersAreNonnullByDefault
  protected void actionPerformed(GuiButton button) {
    switch (button.id) {
      case BTN_MODE:
        mode = mode.next();
        button.displayString = modeLabel();
        break;
      case BTN_SOUND:
        sound = !sound;
        button.displayString = soundLabel();
        break;
      case BTN_LESS:
        seconds = Math.max(TileEntityConveyorWarning.MIN_SECONDS, seconds - 1);
        break;
      case BTN_MORE:
        seconds = Math.min(TileEntityConveyorWarning.MAX_SECONDS, seconds + 1);
        break;
      case BTN_DONE:
        mc.displayGuiScreen(null);
        return;
      default:
        return;
    }
    CsmTransit.NETWORK.sendToServer(new ConveyorWarningPacket(pos, mode, sound, seconds));
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

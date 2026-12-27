package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityPortableMessageSignUpdatePacket;
import java.util.List;
import net.minecraft.client.gui.GuiButton;

public class BlockPortableMessageSignGui extends AbstractMessageSignGui {

  private static final int BTN_FLASHERS = 6;
  private static final int BTN_COLOR = 9;
  private static final int BTN_ANGLE = 10;

  private int flasherMode;
  private int trailerColor;
  private int signAngle;

  private GuiButton flashersBtn;
  private GuiButton colorBtn;
  private GuiButton angleBtn;

  public BlockPortableMessageSignGui(TileEntityPortableMessageSign tileEntity) {
    super(tileEntity, "Portable Message Sign", 105, 25, 97, 10);
    this.flasherMode = tileEntity.getFlasherMode();
    this.trailerColor = tileEntity.getTrailerColor();
    this.signAngle = tileEntity.getSignAngle();
  }

  @Override
  protected void addSettings(int left, int row) {
    int right = left + FIELD_WIDTH - halfWidth;

    // Flashers toggle + speed controls
    flashersBtn = addButton(new GuiButton(BTN_FLASHERS, left, row, halfWidth, 20, ""));
    addButton(new GuiButton(BTN_SPEED_DOWN, right, row, 20, 20, "-"));
    addButton(new GuiButton(BTN_SPEED_UP, left + FIELD_WIDTH - 20, row, 20, 20, "+"));
    row += rowStep;

    // Color + angle selectors
    colorBtn = addButton(new GuiButton(BTN_COLOR, left, row, halfWidth, 20, ""));
    angleBtn = addButton(new GuiButton(BTN_ANGLE, right, row, halfWidth, 20, ""));
    row += rowStep;

    addButton(new GuiButton(BTN_SAVE, left, row, FIELD_WIDTH, 20, "Save"));
    row += rowStep;
    addButton(new GuiButton(BTN_CANCEL, left, row, FIELD_WIDTH, 20, "Cancel"));
  }

  @Override
  protected int speedLabelX() {
    return FIELD_WIDTH - 50;
  }

  @Override
  protected void updateLabels() {
    flashersBtn.displayString =
        "Flashers: " + TileEntityPortableMessageSign.FLASHER_MODE_NAMES[flasherMode];
    colorBtn.displayString = TileEntityPortableMessageSign.COLOR_NAMES[trailerColor];
    angleBtn.displayString = TileEntityPortableMessageSign.ANGLE_NAMES[signAngle];
  }

  @Override
  protected void settingPressed(int id) {
    if (id == BTN_FLASHERS) {
      flasherMode = (flasherMode + 1) % TileEntityPortableMessageSign.FLASHER_MODE_COUNT;
    } else if (id == BTN_COLOR) {
      trailerColor = (trailerColor + 1) % TileEntityPortableMessageSign.COLOR_COUNT;
    } else if (id == BTN_ANGLE) {
      signAngle = (signAngle + 1) % TileEntityPortableMessageSign.ANGLE_COUNT;
    }
  }

  @Override
  protected TileEntityPortableMessageSignUpdatePacket packet(List<String[]> pages) {
    return new TileEntityPortableMessageSignUpdatePacket(tileEntity.getPos(), pages, flasherMode,
        cycleSpeed, trailerColor, signAngle);
  }
}

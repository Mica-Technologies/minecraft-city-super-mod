package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityVariableSpeedLimitUpdatePacket;
import net.minecraft.client.gui.GuiButton;

public class BlockPortableSpeedLimitGui extends AbstractSpeedLimitGui {

  private static final int BTN_FLASHERS = 4;
  private static final int BTN_COLOR = 5;
  private static final int BTN_ANGLE = 6;

  private final TileEntityVariableSpeedLimit tileEntity;
  private int flasherMode;
  private int trailerColor;
  private int signAngle;

  private GuiButton flashersBtn;
  private GuiButton colorBtn;
  private GuiButton angleBtn;

  public BlockPortableSpeedLimitGui(TileEntityVariableSpeedLimit tileEntity) {
    super(tileEntity, "Portable Speed Limit Sign", 70);
    this.tileEntity = tileEntity;
    this.flasherMode = tileEntity.getFlasherMode();
    this.trailerColor = tileEntity.getTrailerColor();
    this.signAngle = tileEntity.getSignAngle();
  }

  @Override
  protected void addSettings(int left, int top) {
    flashersBtn = addButton(new GuiButton(BTN_FLASHERS, left, top + 30, FIELD_WIDTH, 20, ""));
    colorBtn = addButton(new GuiButton(BTN_COLOR, left, top + 55, 97, 20, ""));
    angleBtn = addButton(new GuiButton(BTN_ANGLE, left + 103, top + 55, 97, 20, ""));
    addButton(new GuiButton(BTN_SAVE, left, top + 85, FIELD_WIDTH, 20, "Save"));
    addButton(new GuiButton(BTN_CANCEL, left, top + 110, FIELD_WIDTH, 20, "Cancel"));
  }

  @Override
  protected void updateLabels() {
    flashersBtn.displayString =
        "Flashers: " + TileEntityVariableSpeedLimit.FLASHER_MODE_NAMES[flasherMode];
    colorBtn.displayString = TileEntityVariableSpeedLimit.COLOR_NAMES[trailerColor];
    angleBtn.displayString = TileEntityVariableSpeedLimit.ANGLE_NAMES[signAngle];
  }

  @Override
  protected void settingPressed(int id) {
    if (id == BTN_FLASHERS) {
      flasherMode = (flasherMode + 1) % TileEntityVariableSpeedLimit.FLASHER_MODE_COUNT;
    } else if (id == BTN_COLOR) {
      trailerColor = (trailerColor + 1) % TileEntityVariableSpeedLimit.COLOR_COUNT;
    } else if (id == BTN_ANGLE) {
      signAngle = (signAngle + 1) % TileEntityVariableSpeedLimit.ANGLE_COUNT;
    }
  }

  @Override
  protected void save() {
    CsmRoads.NETWORK.sendToServer(new TileEntityVariableSpeedLimitUpdatePacket(
        tileEntity.getPos(), speedValue, flasherMode, trailerColor, signAngle));
  }
}

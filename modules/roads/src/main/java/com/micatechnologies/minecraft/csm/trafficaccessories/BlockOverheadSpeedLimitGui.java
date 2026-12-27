package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityVariableSpeedLimitUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import net.minecraft.client.gui.GuiButton;

/** The settings screen of the speed limit signs in a housing, overhead and on a pole. */
public class BlockOverheadSpeedLimitGui extends AbstractSpeedLimitGui {

  private static final int BTN_HOUSING_COLOR = 4;
  private static final int BTN_FULL_SCREEN = 5;

  private final TileEntityOverheadSpeedLimit tileEntity;
  private TrafficSignalBodyColor housingColor;
  private boolean fullScreen;

  private GuiButton housingColorBtn;
  private GuiButton fullScreenBtn;

  public BlockOverheadSpeedLimitGui(TileEntityOverheadSpeedLimit tileEntity, String title) {
    super(tileEntity, title, 50);
    this.tileEntity = tileEntity;
    this.housingColor = tileEntity.getHousingColor();
    this.fullScreen = tileEntity.isFullScreen();
  }

  @Override
  protected void addSettings(int left, int top) {
    int halfWidth = (FIELD_WIDTH - 4) / 2;
    housingColorBtn =
        addButton(new GuiButton(BTN_HOUSING_COLOR, left, top + 25, FIELD_WIDTH, 20, ""));
    fullScreenBtn =
        addButton(new GuiButton(BTN_FULL_SCREEN, left, top + 50, FIELD_WIDTH, 20, ""));
    addButton(new GuiButton(BTN_SAVE, left, top + 75, halfWidth, 20, "Save"));
    addButton(
        new GuiButton(BTN_CANCEL, left + halfWidth + 4, top + 75, halfWidth, 20, "Cancel"));
  }

  @Override
  protected void updateLabels() {
    housingColorBtn.displayString = "Housing: " + housingColor.getFriendlyName();
    fullScreenBtn.displayString = "Full Screen: " + (fullScreen ? "Yes" : "No");
  }

  @Override
  protected void settingPressed(int id) {
    if (id == BTN_HOUSING_COLOR) {
      housingColor = housingColor.getNextColor();
    } else if (id == BTN_FULL_SCREEN) {
      fullScreen = !fullScreen;
    }
  }

  @Override
  protected void save() {
    CsmRoads.NETWORK.sendToServer(new TileEntityVariableSpeedLimitUpdatePacket(
        tileEntity.getPos(), speedValue,
        TileEntityVariableSpeedLimit.FLASHER_NONE, 0, 0, housingColor.toNBT(), fullScreen));
  }
}

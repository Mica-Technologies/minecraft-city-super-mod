package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityPortableMessageSignUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import java.util.List;
import net.minecraft.client.gui.GuiButton;

public class BlockOverheadMessageSignGui extends AbstractMessageSignGui {

  private static final int BTN_HOUSING_COLOR = 9;

  private TrafficSignalBodyColor housingColor;
  private GuiButton housingColorBtn;

  public BlockOverheadMessageSignGui(TileEntityPortableMessageSign tileEntity) {
    super(tileEntity, "Overhead Message Sign", 75, 22, (FIELD_WIDTH - 4) / 2, 16);
    this.housingColor = tileEntity.getHousingColor();
  }

  @Override
  protected void addSettings(int left, int row) {
    int right = left + FIELD_WIDTH - halfWidth;

    // Speed and housing color on same row
    addButton(new GuiButton(BTN_SPEED_DOWN, left, row, 20, 20, "-"));
    addButton(new GuiButton(BTN_SPEED_UP, left + halfWidth - 20, row, 20, 20, "+"));
    housingColorBtn = addButton(new GuiButton(BTN_HOUSING_COLOR, right, row, halfWidth, 20, ""));
    row += rowStep;

    addButton(new GuiButton(BTN_SAVE, left, row, halfWidth, 20, "Save"));
    addButton(new GuiButton(BTN_CANCEL, right, row, halfWidth, 20, "Cancel"));
  }

  @Override
  protected int speedLabelX() {
    return halfWidth / 2;
  }

  @Override
  protected void updateLabels() {
    housingColorBtn.displayString = "Housing: " + housingColor.getFriendlyName();
  }

  @Override
  protected void settingPressed(int id) {
    if (id == BTN_HOUSING_COLOR) {
      housingColor = housingColor.getNextColor();
    }
  }

  @Override
  protected TileEntityPortableMessageSignUpdatePacket packet(List<String[]> pages) {
    return new TileEntityPortableMessageSignUpdatePacket(tileEntity.getPos(), pages,
        TileEntityPortableMessageSign.FLASHER_NONE, cycleSpeed, 0, 0, housingColor.toNBT());
  }
}

package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Configuration GUI for traffic signal controllers. Displays all configurable properties in a
 * two-column layout with cycle buttons that send packets to the server.
 */
@SideOnly(Side.CLIENT)
public class SignalControllerConfigGui extends GuiScreen {

  private static final int COL_WIDTH = 180;
  private static final int COL_GAP = 8;
  private static final int BUTTON_HEIGHT = 15;
  private static final int ROW_SPACING = 17;
  private static final int CLOSE_BUTTON_ID = SignalControllerConfigAction.values().length;
  private static final int VISUAL_VIEW_BUTTON_ID = CLOSE_BUTTON_ID + 1;

  /** Button N fires, and is named by, action N. */
  private static final SignalControllerConfigAction[] ACTIONS =
      SignalControllerConfigAction.values();

  // Nine per column. Index order here follows SignalControllerConfigAction's ordinals, so the
  // two requestable entries land at the end rather than beside the other timings.
  private static final int LEFT_COL_COUNT = 9;

  // Rows in the taller column, which places the title and the buttons below the columns.
  private static final int ROW_COUNT = Math.max(LEFT_COL_COUNT, ACTIONS.length - LEFT_COL_COUNT);

  private final TileEntityTrafficSignalController controller;
  private final BlockPos blockPos;

  public SignalControllerConfigGui(TileEntityTrafficSignalController controller) {
    this.controller = controller;
    this.blockPos = controller.getPos();
  }

  @Override
  public void initGui() {
    buttonList.clear();
    int totalWidth = COL_WIDTH * 2 + COL_GAP;
    int leftX = width / 2 - totalWidth / 2;
    int rightX = leftX + COL_WIDTH + COL_GAP;
    int topY = height / 2 - (ROW_COUNT * ROW_SPACING + 20) / 2;

    // Left column: indices 0 through LEFT_COL_COUNT-1
    for (int i = 0; i < LEFT_COL_COUNT; i++) {
      buttonList.add(new GuiButton(i, leftX, topY + i * ROW_SPACING,
          COL_WIDTH, BUTTON_HEIGHT, ""));
    }

    // Right column: indices LEFT_COL_COUNT through ACTIONS.length-1
    for (int i = LEFT_COL_COUNT; i < ACTIONS.length; i++) {
      int row = i - LEFT_COL_COUNT;
      buttonList.add(new GuiButton(i, rightX, topY + row * ROW_SPACING,
          COL_WIDTH, BUTTON_HEIGHT, ""));
    }

    // Close and visual view buttons below both columns
    int closeY = topY + ROW_COUNT * ROW_SPACING + 4;
    int halfW = (COL_WIDTH - 4) / 2;
    buttonList.add(new GuiButton(CLOSE_BUTTON_ID, width / 2 - COL_WIDTH / 2, closeY,
        halfW, BUTTON_HEIGHT, "Close"));
    buttonList.add(new GuiButton(VISUAL_VIEW_BUTTON_ID, width / 2 - COL_WIDTH / 2 + halfW + 4, closeY,
        halfW, BUTTON_HEIGHT, "Visual Editor"));
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();

    for (GuiButton button : buttonList) {
      if (button.id >= 0 && button.id < ACTIONS.length) {
        button.displayString = ACTIONS[button.id].getLabel() + ": "
            + ACTIONS[button.id].getValue(controller);
      }
    }

    int totalWidth = COL_WIDTH * 2 + COL_GAP;
    int topY = height / 2 - (ROW_COUNT * ROW_SPACING + 20) / 2;
    drawCenteredString(fontRenderer, "Signal Controller Configuration",
        width / 2, topY - 12, 0xFFFFFF);

    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    if (button.id == CLOSE_BUTTON_ID) {
      mc.displayGuiScreen(null);
    } else if (button.id == VISUAL_VIEW_BUTTON_ID) {
      mc.displayGuiScreen(new SignalControllerVisualGui(controller));
    } else if (button.id >= 0 && button.id < ACTIONS.length) {
      CsmRoads.NETWORK.sendToServer(new SignalControllerConfigPacket(blockPos, button.id));
    }
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

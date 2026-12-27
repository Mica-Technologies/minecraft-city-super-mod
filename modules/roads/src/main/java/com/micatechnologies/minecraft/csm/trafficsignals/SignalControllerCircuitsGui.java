package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerCircuit;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerCircuits;
import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Circuit management page for the visual signal controller GUI. Shows a summary of each
 * circuit's linked devices by type, with options to clear individual circuits.
 */
@SideOnly(Side.CLIENT)
public class SignalControllerCircuitsGui extends GuiScreen {

  private static final int BTN_BACK = 200;
  private static final int BTN_CLEAR_BASE = 300;

  private static final int GUI_WIDTH = 370;
  private static final int GUI_HEIGHT = 250;
  private static final int ROW_HEIGHT = 12;
  private static final int HEADER_HEIGHT = 22;
  private static final int DEVICE_ROWS = 7;
  private static final int CIRCUIT_GAP = 6;
  private static final int CIRCUIT_HEIGHT =
      ROW_HEIGHT + 2 + DEVICE_ROWS * ROW_HEIGHT + CIRCUIT_GAP;
  private static final int CONTENT_HEIGHT = GUI_HEIGHT - 20 - (HEADER_HEIGHT + 4);

  /** How long a clicked Clear button waits for the click that confirms it, in ticks. */
  private static final int CONFIRM_TICKS = 60;

  private static final int COLOR_HEADER = 0xFFFFFFFF;
  private static final int COLOR_LABEL = 0xFFCCCCCC;
  private static final int COLOR_COUNT = 0xFF88CC88;
  private static final int COLOR_ZERO = 0xFF666666;
  private static final int COLOR_CIRCUIT_HDR = 0xFFFFCC00;

  private final TileEntityTrafficSignalController controller;
  private final BlockPos blockPos;

  private int guiLeft;
  private int guiTop;
  private int scrollOffset = 0;

  /** How many circuits the Clear buttons were made for. */
  private int buttonCircuitCount;

  /** The circuit whose Clear button was clicked once, or -1. */
  private int confirmCircuit = -1;
  private int confirmTicksLeft;

  public SignalControllerCircuitsGui(TileEntityTrafficSignalController controller) {
    this.controller = controller;
    this.blockPos = controller.getPos();
  }

  @Override
  public void initGui() {
    buttonList.clear();
    guiLeft = (width - GUI_WIDTH) / 2;
    guiTop = (height - GUI_HEIGHT) / 2;

    // Back button
    buttonList.add(new GuiButton(BTN_BACK, guiLeft + 6, guiTop + 6, 50, 14, "< Back"));

    // Clear buttons for each circuit (will be positioned in drawScreen)
    confirmCircuit = -1;
    buttonCircuitCount = controller.getCircuits().getCircuitCount();
    for (int i = 0; i < buttonCircuitCount; i++) {
      GuiButton clearBtn = new GuiButton(BTN_CLEAR_BASE + i, 0, 0, 36, 12, "Clear");
      clearBtn.visible = false;
      buttonList.add(clearBtn);
    }
    clampScroll();
  }

  @Override
  public void updateScreen() {
    super.updateScreen();
    // Circuits come and go while the screen is open, from here and from the link tool.
    if (controller.getCircuits().getCircuitCount() != buttonCircuitCount) {
      initGui();
    }
    if (confirmCircuit >= 0 && --confirmTicksLeft <= 0) {
      confirmCircuit = -1;
    }
  }

  private void clampScroll() {
    int furthest = Math.max(0, buttonCircuitCount * CIRCUIT_HEIGHT - CONTENT_HEIGHT);
    scrollOffset = Math.max(0, Math.min(furthest, scrollOffset));
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();

    // Background panel
    drawRect(guiLeft, guiTop, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xCC000000);
    drawRect(guiLeft, guiTop, guiLeft + GUI_WIDTH, guiTop + 1, 0xFF444444);
    drawRect(guiLeft, guiTop + GUI_HEIGHT - 1, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xFF444444);
    drawRect(guiLeft, guiTop, guiLeft + 1, guiTop + GUI_HEIGHT, 0xFF444444);
    drawRect(guiLeft + GUI_WIDTH - 1, guiTop, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xFF444444);

    // Title
    drawCenteredString(fontRenderer, "Circuit Management", guiLeft + GUI_WIDTH / 2, guiTop + 9, COLOR_HEADER);

    TrafficSignalControllerCircuits circuits = controller.getCircuits();
    int circuitCount = circuits.getCircuitCount();

    // Every Clear button starts hidden and is shown only beside a circuit drawn below, so one
    // scrolled out of view cannot be clicked where it last stood.
    for (GuiButton btn : buttonList) {
      if (btn.id >= BTN_CLEAR_BASE) {
        btn.visible = false;
      }
    }

    if (circuitCount == 0) {
      drawCenteredString(fontRenderer, "No circuits linked",
          guiLeft + GUI_WIDTH / 2, guiTop + GUI_HEIGHT / 2 - 4, COLOR_ZERO);
      super.drawScreen(mouseX, mouseY, partialTicks);
      return;
    }

    // Content area
    int contentTop = guiTop + HEADER_HEIGHT + 4;
    int contentBottom = guiTop + GUI_HEIGHT - 20;
    int contentLeft = guiLeft + 8;
    int contentRight = guiLeft + GUI_WIDTH - 8;

    // Draw circuits
    int y = contentTop - scrollOffset;

    for (int i = 0; i < circuitCount; i++) {
      TrafficSignalControllerCircuit circuit = circuits.getCircuit(i);
      int circuitTop = y;

      // Circuit header
      if (y >= contentTop - ROW_HEIGHT && y < contentBottom) {
        drawString(fontRenderer, "Circuit " + (i + 1) + " (" + circuit.getSize() + " devices)",
            contentLeft, y + 1, COLOR_CIRCUIT_HDR);

        // Position clear button
        GuiButton clearBtn = findButton(BTN_CLEAR_BASE + i);
        if (clearBtn != null) {
          clearBtn.x = contentRight - 38;
          clearBtn.y = y;
          clearBtn.displayString = i == confirmCircuit ? "Sure?" : "Clear";
          clearBtn.visible = circuit.getSize() > 0 && y >= contentTop && y + 12 <= contentBottom;
        }
      }
      y += ROW_HEIGHT + 2;

      // Device type rows (two columns)
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Through", circuit.getThroughSignals().size(),
          "Left", circuit.getLeftSignals().size());
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Right", circuit.getRightSignals().size(),
          "Protected", circuit.getProtectedSignals().size());
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Flsh Left", circuit.getFlashingLeftSignals().size(),
          "Flsh Right", circuit.getFlashingRightSignals().size());
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Ped Signals", circuit.getPedestrianSignals().size(),
          "Ped Beacons", circuit.getPedestrianBeaconSignals().size());
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Ped Access", circuit.getPedestrianAccessorySignals().size(),
          "Beacons", circuit.getBeaconSignals().size());
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Sensors", circuit.getSensors().size(),
          "Blankouts", circuit.getNoTurnBlankoutSignals().size());
      y = drawDeviceRow(y, contentLeft, contentTop, contentBottom,
          "Queue Jump", circuit.getQueueJumpSignals().size(),
          "Preempt Lts", circuit.getPreemptIndicators().size());

      // Separator line
      if (y >= contentTop && y < contentBottom && i < circuitCount - 1) {
        drawRect(contentLeft, y + 1, contentRight, y + 2, 0xFF333333);
      }
      y += CIRCUIT_GAP;
    }

    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  private int drawDeviceRow(int y, int left, int contentTop, int contentBottom,
      String label1, int count1, String label2, int count2) {
    if (y >= contentTop - ROW_HEIGHT && y < contentBottom) {
      // Column 1
      drawString(fontRenderer, label1 + ":", left + 8, y + 1, COLOR_LABEL);
      drawString(fontRenderer, String.valueOf(count1), left + 80, y + 1,
          count1 > 0 ? COLOR_COUNT : COLOR_ZERO);
      // Column 2
      if (label2 != null) {
        drawString(fontRenderer, label2 + ":", left + 170, y + 1, COLOR_LABEL);
        drawString(fontRenderer, String.valueOf(count2), left + 250, y + 1,
            count2 > 0 ? COLOR_COUNT : COLOR_ZERO);
      }
    }
    return y + ROW_HEIGHT;
  }

  private GuiButton findButton(int id) {
    for (GuiButton btn : buttonList) {
      if (btn.id == id) return btn;
    }
    return null;
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    if (button.id == BTN_BACK) {
      mc.displayGuiScreen(new SignalControllerVisualGui(controller));
    } else if (button.id >= BTN_CLEAR_BASE) {
      // Clearing unlinks every device in the circuit, so it takes a second click.
      int circuitIndex = button.id - BTN_CLEAR_BASE;
      if (circuitIndex != confirmCircuit) {
        confirmCircuit = circuitIndex;
        confirmTicksLeft = CONFIRM_TICKS;
      } else {
        confirmCircuit = -1;
        CsmRoads.NETWORK.sendToServer(
            new SignalControllerSetValuePacket(blockPos, "clearCircuit", circuitIndex));
      }
    }
  }

  @Override
  public void handleMouseInput() throws IOException {
    super.handleMouseInput();
    int scroll = org.lwjgl.input.Mouse.getEventDWheel();
    if (scroll != 0) {
      scrollOffset -= Integer.signum(scroll) * ROW_HEIGHT * 3;
      clampScroll();
      confirmCircuit = -1;
    }
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

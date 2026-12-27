package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerMode;
import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Requestable-mode timing GUI for traffic signal controllers. The two service-green bounds are
 * only consulted in {@link TrafficSignalControllerMode#REQUESTABLE}, so they live on their own
 * screen rather than crowding the main visual editor, the same way the ASC-3 programming GUI
 * holds the ADVANCED-mode plan.
 *
 * <p>The other intervals a requested service uses (yellow, all-red, pedestrian clearance) are
 * shown read-only for context; they are shared with every other mode and stay editable on the
 * main screen so there is exactly one place to change them.
 */
@SideOnly(Side.CLIENT)
public class RequestableSignalControllerGui extends AbstractSignalTimingGui {

  private static final int COLOR_GREEN = 0xFF00AA00;
  private static final int COLOR_GREEN_EXT = 0xFF006622;
  private static final int COLOR_YELLOW = 0xFFCCCC00;
  private static final int COLOR_ALL_RED = 0xFF880000;
  private static final int COLOR_FLASH_DW = 0xFFFF8800;
  private static final int COLOR_BAR_BG = 0xFF333333;
  private static final int COLOR_LABEL = 0xFFCCCCCC;
  private static final int COLOR_MUTED = 0xFF888888;
  private static final int COLOR_HEADER = 0xFFFFFFFF;
  private static final int COLOR_WARN = 0xFFFFAA00;

  private static final int BTN_BACK = 200;
  private static final int BTN_CLOSE = 201;

  private GuiTextField fieldMinService;
  private GuiTextField fieldMaxService;

  private int guiLeft;
  private int guiTop;
  private static final int GUI_WIDTH = 340;
  private static final int GUI_HEIGHT = 186;

  public RequestableSignalControllerGui(TileEntityTrafficSignalController controller) {
    super(controller);
  }

  @Override
  public void initGui() {
    buttonList.clear();
    clearTimingFields();
    guiLeft = (width - GUI_WIDTH) / 2;
    guiTop = (height - GUI_HEIGHT) / 2;

    int fieldW = 40;
    int fieldH = 12;
    int fieldY = guiTop + 96;

    fieldMinService = addTimingField(guiLeft + 92, fieldY, fieldW, fieldH,
        controller::getMinRequestableServiceTime, "minRequestableService");
    fieldMaxService = addTimingField(guiLeft + 238, fieldY, fieldW, fieldH,
        controller::getMaxRequestableServiceTime, "maxRequestableService");

    buttonList.add(new GuiButton(BTN_BACK, guiLeft + 6, guiTop + GUI_HEIGHT - 20, 80, 14, "Back"));
    buttonList.add(new GuiButton(BTN_CLOSE, guiLeft + GUI_WIDTH - 86, guiTop + GUI_HEIGHT - 20, 80,
        14, "Close"));
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();

    // Background panel, matching the main visual editor's frame
    drawRect(guiLeft, guiTop, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xCC000000);
    drawRect(guiLeft, guiTop, guiLeft + GUI_WIDTH, guiTop + 1, 0xFF444444);
    drawRect(guiLeft, guiTop + GUI_HEIGHT - 1, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xFF444444);
    drawRect(guiLeft, guiTop, guiLeft + 1, guiTop + GUI_HEIGHT, 0xFF444444);
    drawRect(guiLeft + GUI_WIDTH - 1, guiTop, guiLeft + GUI_WIDTH, guiTop + GUI_HEIGHT, 0xFF444444);

    drawCenteredString(fontRenderer, "Requestable Mode Timing",
        guiLeft + GUI_WIDTH / 2, guiTop + 7, COLOR_HEADER);

    // The screen stays reachable in any mode so the values can be set up in advance; say so
    // rather than hiding the button and leaving the setting unreachable again.
    boolean isRequestable =
        controller.getModeOrdinal() == TrafficSignalControllerMode.REQUESTABLE.ordinal();
    if (!isRequestable) {
      drawCenteredString(fontRenderer,
          "Controller is in " + controller.getModeName() + " mode - these apply in Requestable",
          guiLeft + GUI_WIDTH / 2, guiTop + 19, COLOR_WARN);
    }

    long yellowTime = controller.getYellowTime();
    long allRedTime = controller.getAllRedTime();
    long pedClear = controller.getFlashDontWalkTime();
    long minService = controller.getMinRequestableServiceTime();
    long maxService = controller.getMaxRequestableServiceTime();

    // The extension window is what separates the two settings; a non-positive span means the
    // pair has been driven into a degenerate state and there is simply nothing to draw.
    long extension = maxService - minService;
    if (extension < 0) {
      extension = 0;
    }

    long totalCycle = yellowTime + allRedTime + minService + extension + pedClear;
    if (totalCycle <= 0) {
      totalCycle = 1;
    }

    // === Service sequence timeline ===
    int barLeft = guiLeft + 10;
    int barRight = guiLeft + GUI_WIDTH - 10;
    int barWidth = barRight - barLeft;
    int barHeight = 14;
    int barY = guiTop + 34;

    drawString(fontRenderer, "Service sequence, from the call to the return to rest", barLeft,
        barY, COLOR_LABEL);
    barY += 11;
    drawRect(barLeft, barY, barRight, barY + barHeight, COLOR_BAR_BG);

    int x = barLeft;
    x = drawPhaseBar(x, barY, barWidth, barHeight, yellowTime, totalCycle, COLOR_YELLOW, "Yel");
    x = drawPhaseBar(x, barY, barWidth, barHeight, allRedTime, totalCycle, COLOR_ALL_RED, "Red");
    x = drawPhaseBar(x, barY, barWidth, barHeight, minService, totalCycle, COLOR_GREEN, "Min");
    x = drawPhaseBar(x, barY, barWidth, barHeight, extension, totalCycle, COLOR_GREEN_EXT,
        "to Max");
    drawPhaseBar(x, barY, barWidth, barHeight, pedClear, totalCycle, COLOR_FLASH_DW, "Ped Clr");

    barY += barHeight + 6;
    drawString(fontRenderer,
        "Service green holds for Min, then ends as soon as no demand remains,", barLeft, barY,
        COLOR_MUTED);
    barY += 10;
    drawString(fontRenderer,
        "or at Max regardless of demand. Longest possible service: "
            + SignalTimeFormat.ticksToSeconds(maxService) + "s", barLeft, barY, COLOR_MUTED);

    // === Editable fields ===
    int fieldY = guiTop + 96;
    drawString(fontRenderer, "Min Service:", guiLeft + 8, fieldY + 2, COLOR_LABEL);
    drawString(fontRenderer, "Max Service:", guiLeft + 154, fieldY + 2, COLOR_LABEL);
    fieldMinService.drawTextBox();
    fieldMaxService.drawTextBox();

    drawString(fontRenderer,
        "Seconds. " + SignalTimeFormat.ticksToSeconds(
            TileEntityTrafficSignalController.REQUESTABLE_SERVICE_FLOOR)
            + "s minimum; Min is held at or below Max.", guiLeft + 8, fieldY + 18, COLOR_MUTED);

    // === Read-only context ===
    int ctxY = guiTop + 134;
    drawString(fontRenderer, "Shared intervals, edited on the main screen:", guiLeft + 8, ctxY,
        COLOR_LABEL);
    ctxY += 11;
    drawString(fontRenderer, "Yellow: " + SignalTimeFormat.ticksToSeconds(yellowTime) + "s", guiLeft + 8, ctxY,
        COLOR_MUTED);
    drawString(fontRenderer, "All Red: " + SignalTimeFormat.ticksToSeconds(allRedTime) + "s", guiLeft + 118, ctxY,
        COLOR_MUTED);
    drawString(fontRenderer, "Ped Clear: " + SignalTimeFormat.ticksToSeconds(pedClear) + "s", guiLeft + 228, ctxY,
        COLOR_MUTED);

    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  private int drawPhaseBar(int x, int y, int totalWidth, int height,
      long phaseTicks, long totalTicks, int color, String label) {
    int phaseWidth = (int) ((double) phaseTicks / totalTicks * totalWidth);
    if (phaseWidth < 1 && phaseTicks > 0) {
      phaseWidth = 1;
    }
    if (phaseWidth > 0) {
      drawRect(x, y, x + phaseWidth, y + height, color);
      drawRect(x + phaseWidth - 1, y, x + phaseWidth, y + height, 0xFF000000);
      if (!label.isEmpty() && phaseWidth > fontRenderer.getStringWidth(label) + 2) {
        drawCenteredString(fontRenderer, label, x + phaseWidth / 2, y + 3, 0xFFFFFFFF);
      }
    }
    return x + phaseWidth;
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    switch (button.id) {
      case BTN_BACK:
        commitFocused();
        mc.displayGuiScreen(new SignalControllerVisualGui(controller));
        break;
      case BTN_CLOSE:
        commitFocused();
        mc.displayGuiScreen(null);
        break;
      default:
        break;
    }
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

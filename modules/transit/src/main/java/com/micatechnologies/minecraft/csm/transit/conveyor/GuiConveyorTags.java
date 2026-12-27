package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.transit.CsmTransit;
import java.io.IOException;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.input.Keyboard;

/**
 * A tag printer's destination code, or a tag reader's codes and divert side. Sent when the
 * screen closes ({@link ConveyorTagPacket}); the server keeps only valid codes.
 *
 * @since 2026.12
 */
public class GuiConveyorTags extends GuiScreen {

  private static final int PANEL_W = 240;
  private static final int PANEL_H = 120;
  private static final int COLOR_PANEL = 0xFF263043;
  private static final int COLOR_HEADER = 0xFF1F2A3D;
  private static final int COLOR_TEXT = 0xFFE2EBFF;
  private static final int COLOR_HINT = 0xFF9AA7BF;

  private static final int BTN_SIDE = 1;
  private static final int BTN_DONE = 2;

  private final BlockPos pos;
  private final boolean reader;
  private final String initial;
  private boolean right;
  private GuiTextField field;

  public GuiConveyorTags(TileEntityConveyorRouter te, boolean reader) {
    this.pos = te.getPos();
    this.reader = reader;
    this.initial = reader ? BagTags.join(te.getDiverter().getDestinations()) : te.getPrintCode();
    this.right = te.getDiverter().isDivertRight();
  }

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    buttonList.clear();
    int x = (width - PANEL_W) / 2;
    int y = (height - PANEL_H) / 2;
    // the window was resized: keep what has been typed so far
    String text = field == null ? initial : field.getText();
    field = new GuiTextField(0, fontRenderer, x + 10, y + 40, PANEL_W - 20, 18);
    field.setMaxStringLength(reader ? ConveyorTagPacket.MAX_TEXT : BagTags.MAX_LENGTH);
    field.setText(text);
    field.setFocused(true);
    if (reader) {
      buttonList.add(new GuiButton(BTN_SIDE, x + 10, y + 64, PANEL_W - 20, 20, sideLabel()));
    }
    buttonList.add(new GuiButton(BTN_DONE, x + (PANEL_W - 80) / 2, y + PANEL_H - 26, 80, 20,
        I18n.format("gui.done")));
  }

  private String sideLabel() {
    return I18n.format(right ? "csm.conveyor.filter.right" : "csm.conveyor.filter.left");
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    int x = (width - PANEL_W) / 2;
    int y = (height - PANEL_H) / 2;
    drawRect(x, y, x + PANEL_W, y + PANEL_H, COLOR_PANEL);
    drawRect(x, y, x + PANEL_W, y + 22, COLOR_HEADER);
    fontRenderer.drawString(I18n.format(reader ? "csm.conveyor.tag.reader.title"
        : "csm.conveyor.tag.printer.title"), x + 8, y + 7, COLOR_TEXT);
    fontRenderer.drawString(I18n.format(reader ? "csm.conveyor.tag.reader.hint"
        : "csm.conveyor.tag.printer.hint"), x + 10, y + 28, COLOR_HINT);
    field.drawTextBox();
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
      mc.displayGuiScreen(null);
      return;
    }
    if (field.textboxKeyTyped(typedChar, keyCode)) {
      return;
    }
    super.keyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    field.mouseClicked(mouseX, mouseY, mouseButton);
    super.mouseClicked(mouseX, mouseY, mouseButton);
  }

  @Override
  public void updateScreen() {
    field.updateCursorCounter();
  }

  @Override
  @ParametersAreNonnullByDefault
  protected void actionPerformed(GuiButton button) {
    if (button.id == BTN_SIDE) {
      right = !right;
      button.displayString = sideLabel();
    } else if (button.id == BTN_DONE) {
      mc.displayGuiScreen(null);
    }
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
    CsmTransit.NETWORK.sendToServer(new ConveyorTagPacket(pos, field.getText(), right));
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

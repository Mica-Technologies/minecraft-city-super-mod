package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * The street name editor for a US push button's street-name plate (R10-3f to R10-3i): one field,
 * filled with the button's current name. The name is sent once, when the screen closes, whether by
 * Done, Enter or Escape, and only if it changed, as a vanilla sign keeps what was typed when
 * closed. An empty field clears the name, which leaves the plate's line blank.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class PushButtonStreetNameGui extends GuiScreen {

  private static final int FIELD_WIDTH = 200;
  private static final int FIELD_HEIGHT = 20;
  private static final int BUTTON_WIDTH = 100;
  private static final int ID_DONE = 0;

  private final BlockPos blockPos;
  private final String original;
  private GuiTextField field;

  public PushButtonStreetNameGui(TileEntityTrafficSignalAPS tileEntity) {
    this.blockPos = tileEntity.getPos();
    this.original = tileEntity.getStreetName();
  }

  @Override
  public void initGui() {
    buttonList.clear();
    Keyboard.enableRepeatEvents(true);
    String text = field != null ? field.getText() : original;
    field = new GuiTextField(0, fontRenderer, width / 2 - FIELD_WIDTH / 2, height / 2 - 10,
        FIELD_WIDTH, FIELD_HEIGHT);
    field.setMaxStringLength(TileEntityTrafficSignalAPS.MAX_STREET_NAME_LENGTH);
    field.setText(text);
    field.setFocused(true);
    buttonList.add(new GuiButton(ID_DONE, width / 2 - BUTTON_WIDTH / 2, height / 2 + 20,
        BUTTON_WIDTH, FIELD_HEIGHT, I18n.format("gui.done")));
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
    if (field == null) {
      return;
    }
    String name = TileEntityTrafficSignalAPS.cleanStreetName(field.getText());
    if (!name.equals(original)) {
      CsmRoads.NETWORK.sendToServer(new PushButtonStreetNamePacket(blockPos, name));
    }
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    if (button.id == ID_DONE) {
      mc.displayGuiScreen(null);
    }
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
    super.mouseClicked(mouseX, mouseY, mouseButton);
    field.mouseClicked(mouseX, mouseY, mouseButton);
  }

  @Override
  public void updateScreen() {
    super.updateScreen();
    field.updateCursorCounter();
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    drawCenteredString(fontRenderer, I18n.format("gui.csm.push_button_street_name.title"),
        width / 2, height / 2 - 50, 0xFFFFFF);
    drawCenteredString(fontRenderer, I18n.format("gui.csm.push_button_street_name.caption"),
        width / 2, height / 2 - 24, 0xFFD070);
    field.drawTextBox();
    super.drawScreen(mouseX, mouseY, partialTicks);
    drawCenteredString(fontRenderer, I18n.format("gui.csm.push_button_street_name.hint"),
        width / 2, height / 2 + 48, 0xA0A0A0);
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

package com.micatechnologies.minecraft.csm.technology.radio;

import java.io.IOException;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * The radio's message line: type a message and send it over the radio that talks, as text or
 * keyed as Morse code. Enter sends; the mode button (or Tab) switches between text and Morse.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class RadioMessageGui extends GuiScreen {

  private static final int BUTTON_MODE = 0;
  private static final int BUTTON_SEND = 1;
  private static boolean morse;

  private GuiTextField field;

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    int w = Math.min(320, width - 40);
    int x = (width - w) / 2;
    int y = height / 2 - 10;
    field = new GuiTextField(0, fontRenderer, x, y, w, 20);
    field.setMaxStringLength(RadioTextUpPacket.MAX_LENGTH);
    field.setFocused(true);
    buttonList.clear();
    buttonList.add(new GuiButton(BUTTON_MODE, x, y + 26, w / 2 - 2, 20, modeLabel()));
    buttonList.add(new GuiButton(BUTTON_SEND, x + w / 2 + 2, y + 26, w / 2 - 2, 20,
        I18n.format("csm.radio.message.send")));
  }

  private static String modeLabel() {
    return I18n.format(morse ? "csm.radio.message.mode_morse" : "csm.radio.message.mode_text");
  }

  @Override
  protected void actionPerformed(GuiButton button) {
    if (button.id == BUTTON_MODE) {
      morse = !morse;
      button.displayString = modeLabel();
    } else if (button.id == BUTTON_SEND) {
      send();
    }
  }

  private void send() {
    RadioClient.sendText(field.getText(), morse);
    mc.displayGuiScreen(null);
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
      send();
      return;
    }
    if (keyCode == Keyboard.KEY_TAB) {
      actionPerformed(buttonList.get(BUTTON_MODE));
      return;
    }
    if (keyCode == Keyboard.KEY_ESCAPE) {
      mc.displayGuiScreen(null);
      return;
    }
    field.textboxKeyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    super.mouseClicked(mouseX, mouseY, mouseButton);
    field.mouseClicked(mouseX, mouseY, mouseButton);
  }

  @Override
  public void updateScreen() {
    field.updateCursorCounter();
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    drawCenteredString(fontRenderer, I18n.format("csm.radio.message.title"), width / 2,
        height / 2 - 26, 0xFFFFFF);
    field.drawTextBox();
    if (morse && !field.getText().isEmpty()) {
      String code = fontRenderer.trimStringToWidth(RadioMorse.toCode(field.getText()),
          width - 40);
      drawCenteredString(fontRenderer, code, width / 2, height / 2 + 52, 0xA8ACB0);
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }
}

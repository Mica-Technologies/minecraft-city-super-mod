package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.lifesafety.CsmLifeSafety;
import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmPanelConfigAction;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * "CSM 5860" -- a remote annunciator's keypad screen (#403), laid out as the Silent Knight 5860 it
 * is modelled on and styled as a sibling of the panel's "CSM 4100" screen
 * ({@code FireAlarmControlPanelGui}): a grey keypad with the backlit 4 x 20 LCD at the top left,
 * the five LEDs beside it, and below them the event list in the panel's amber-on-black, the ACK,
 * SILENCE, RESET and DRILL keys, the arrow keys and the number pad.
 *
 * <p>Everything shown comes from the annunciator's own synced {@link AnnunciatorStatus}, never the
 * panel, which may be far off. A key is sent as an {@link AnnunciatorKeyPacket}; the server works
 * the panel exactly as its own key would and the status comes back with the next sync. The arrow
 * keys (and 2 and 8 on the pad, as on the real one) step the LCD through the events; a digit picks
 * an event by number; * goes back to the first; # closes.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class RemoteAnnunciatorGui extends GuiScreen {

  // Keypad.
  private static final int COLOR_BODY = 0xFFBABAB4;
  private static final int COLOR_BODY_EDGE = 0xFF5E5E5A;
  private static final int COLOR_BODY_SHADE = 0xFFA4A49E;
  private static final int COLOR_LABEL = 0xFF2B2A26;
  private static final int COLOR_LABEL_DIM = 0xFF5E5C56;

  // LCD.
  private static final int COLOR_LCD_BEZEL = 0xFF2E2E30;
  private static final int COLOR_LCD = 0xFFA8C860;
  private static final int COLOR_LCD_UNLINKED = 0xFF6E8048;
  private static final int COLOR_LCD_TEXT = 0xFF1A2410;

  // Event list, as the panel's display.
  private static final int COLOR_LIST_BG = 0xFF0D0A03;
  private static final int COLOR_LIST_EDGE = 0xFF44403A;
  private static final int COLOR_AMBER = 0xFFFFB000;
  private static final int COLOR_AMBER_HEAD = 0xFFFFD27A;
  private static final int COLOR_AMBER_DIM = 0xFF8A6210;
  private static final int COLOR_ALARM = 0xFFFF5B4A;
  private static final int COLOR_ROW_SEL = 0xFF5A3A00;

  // LEDs.
  private static final int COLOR_LED_BEZEL = 0xFF3A3833;
  private static final int[] LED_ON = {0xFF3CE03C, 0xFFFF3B30, 0xFFFFC020, 0xFFFFC020,
      0xFFFFC020};
  private static final int[] LED_OFF = {0xFF2F4A2F, 0xFF5E3A36, 0xFF5E4C2C, 0xFF5E4C2C,
      0xFF5E4C2C};
  private static final String[] LED_LABELS = {"AC POWER", "ALARM", "SUPERVISORY", "TROUBLE",
      "SILENCED"};

  // Keys.
  private static final int COLOR_KEY_FACE = 0xFFEDEAE3;
  private static final int COLOR_KEY_HOVER = 0xFFFFFDF6;
  private static final int COLOR_KEY_DISABLED = 0xFFC6C3BC;
  private static final int COLOR_KEY_EDGE = 0xFF56544E;
  private static final int COLOR_KEY_HILIGHT = 0xFFFFFFFF;
  private static final int COLOR_KEY_LEGEND = 0xFF23221F;
  private static final int COLOR_KEY_LEGEND_OFF = 0xFF8E8B85;
  private static final int COLOR_KEY_SILENCE = 0xFFE8C440;
  private static final int COLOR_KEY_RESET = 0xFFC42C28;

  private static final int BTN_ACK = 0;
  private static final int BTN_SILENCE = 1;
  private static final int BTN_RESET = 2;
  private static final int BTN_DRILL = 3;
  private static final int BTN_UP = 4;
  private static final int BTN_DOWN = 5;
  private static final int BTN_CLOSE = 6;
  /** The number pad: 1-9, then *, 0 and #. */
  private static final int BTN_PAD = 10;
  private static final String[] PAD = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "*", "0", "#"};

  /** Fixed design space; the whole keypad is scaled about the screen centre to fit. */
  private static final int W = 372;
  private static final int H = 250;
  private static final float PANEL_SCALE = 0.9f;

  private static final int VISIBLE_ROWS = 6;
  private static final int ROW_HEIGHT = 11;

  /** The LCD's characters are drawn half as large again as the screen's text. */
  private static final float LCD_SCALE = 1.5f;
  /** A character cell and a line of the LCD, in unscaled font units. */
  private static final int LCD_CELL = 6;
  private static final int LCD_LINE = 9;
  private static final int LCD_PAD = 6;

  private final TileEntityRemoteAnnunciator annunciator;
  private final BlockPos blockPos;

  private int left;
  private int top;
  private int lcdX;
  private int lcdY;
  private int lcdW;
  private int lcdH;
  private int ledX;
  private int ledY;
  private int listX;
  private int listY;
  private int listW;
  private int listH;

  private int ticks;
  private int selected;
  private int scroll;

  private AnnunciatorStatus eventsFor;
  private List<AnnunciatorStatus.Event> events = new ArrayList<>();

  public RemoteAnnunciatorGui(TileEntityRemoteAnnunciator annunciator) {
    this.annunciator = annunciator;
    this.blockPos = annunciator.getPos();
  }

  @Override
  public void initGui() {
    buttonList.clear();
    left = (width - W) / 2;
    top = (height - H) / 2;

    lcdX = left + 14;
    lcdY = top + 20;
    lcdW = Math.round(AnnunciatorStatus.LCD_COLUMNS * LCD_CELL * LCD_SCALE) + 2 * LCD_PAD;
    lcdH = Math.round((AnnunciatorStatus.LCD_ROWS * LCD_LINE - 1) * LCD_SCALE) + 2 * LCD_PAD;
    ledX = lcdX + lcdW + 20;
    ledY = top + 22;
    listX = left + 10;
    listY = top + 106;
    listW = W - 20;
    listH = VISIBLE_ROWS * ROW_HEIGHT + 6;

    int keyY = listY + listH + 10;
    int keyH = 20;
    int fx = left + 10;
    buttonList.add(new Key(BTN_ACK, fx, keyY, 56, keyH, "ACK", COLOR_KEY_FACE));
    buttonList.add(new Key(BTN_SILENCE, fx + 60, keyY, 56, keyH, "SILENCE", COLOR_KEY_SILENCE));
    buttonList.add(new Key(BTN_RESET, fx, keyY + keyH + 4, 56, keyH, "RESET", COLOR_KEY_RESET));
    buttonList.add(new Key(BTN_DRILL, fx + 60, keyY + keyH + 4, 56, keyH, "DRILL",
        COLOR_KEY_FACE));
    buttonList.add(new Key(BTN_UP, fx + 124, keyY, 22, keyH, "▲", COLOR_KEY_FACE));
    buttonList.add(new Key(BTN_DOWN, fx + 124, keyY + keyH + 4, 22, keyH, "▼",
        COLOR_KEY_FACE));

    int padX = left + W - 10 - 3 * 26 + 2;
    int padH = 11;
    for (int i = 0; i < PAD.length; i++) {
      int col = i % 3;
      int row = i / 3;
      buttonList.add(new Key(BTN_PAD + i, padX + col * 26, keyY + row * (padH + 2), 24, padH,
          PAD[i], COLOR_KEY_FACE));
    }
    buttonList.add(new Key(BTN_CLOSE, fx + 154, keyY + keyH + 4, 60, keyH, "CLOSE",
        COLOR_KEY_FACE));
  }

  @Override
  public void updateScreen() {
    super.updateScreen();
    ticks++;
    if (annunciator.isInvalid()) {
      mc.displayGuiScreen(null);
    }
  }

  private AnnunciatorStatus status() {
    AnnunciatorStatus status = annunciator.getStatus();
    if (status != eventsFor) {
      events = status.events(TileEntityRemoteAnnunciatorRenderer::deviceName);
      eventsFor = status;
      selected = Math.min(selected, events.size() - 1);
      scrollToSelection();
    }
    return status;
  }

  private void select(int index) {
    status();
    selected = Math.max(0, Math.min(events.size() - 1, index));
    scrollToSelection();
  }

  private void scrollToSelection() {
    if (selected < scroll) {
      scroll = selected;
    } else if (selected >= scroll + VISIBLE_ROWS) {
      scroll = selected - VISIBLE_ROWS + 1;
    }
    scroll = Math.max(0, Math.min(maxScroll(), scroll));
  }

  private int maxScroll() {
    return Math.max(0, events.size() - VISIBLE_ROWS);
  }

  private void send(FireAlarmPanelConfigAction action) {
    CsmLifeSafety.NETWORK.sendToServer(new AnnunciatorKeyPacket(blockPos, action));
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    AnnunciatorStatus status = status();
    switch (button.id) {
      case BTN_ACK:
        send(FireAlarmPanelConfigAction.ACKNOWLEDGE);
        break;
      case BTN_SILENCE:
        send(status.isSilenced() ? FireAlarmPanelConfigAction.RESOUND
            : FireAlarmPanelConfigAction.AUDIBLE_SILENCE);
        break;
      case BTN_RESET:
        send(FireAlarmPanelConfigAction.RESET_PANEL);
        break;
      case BTN_DRILL:
        send(FireAlarmPanelConfigAction.DRILL);
        break;
      case BTN_UP:
        select(selected - 1);
        break;
      case BTN_DOWN:
        select(selected + 1);
        break;
      case BTN_CLOSE:
        mc.displayGuiScreen(null);
        break;
      default:
        if (button.id >= BTN_PAD && button.id < BTN_PAD + PAD.length) {
          pad(PAD[button.id - BTN_PAD]);
        }
        break;
    }
  }

  /** A number pad key: 2 and 8 double as the arrows, a digit picks an event, * the first. */
  private void pad(String key) {
    switch (key) {
      case "2":
        select(selected - 1);
        break;
      case "8":
        select(selected + 1);
        break;
      case "*":
        select(0);
        break;
      case "#":
        mc.displayGuiScreen(null);
        break;
      default:
        int n = key.charAt(0) - '0';
        select(n == 0 ? 9 : n - 1);
        break;
    }
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_UP) {
      select(selected - 1);
      return;
    }
    if (keyCode == Keyboard.KEY_DOWN) {
      select(selected + 1);
      return;
    }
    super.keyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    int mx = toDesignX(mouseX);
    int my = toDesignY(mouseY);
    super.mouseClicked(mx, my, mouseButton);
    if (mouseButton != 0) {
      return;
    }
    for (int row = 0; row < VISIBLE_ROWS; row++) {
      int index = scroll + row;
      if (index >= events.size()) {
        break;
      }
      int rowY = listY + 3 + row * ROW_HEIGHT;
      if (mx >= listX + 3 && mx <= listX + listW - 3 && my >= rowY && my < rowY + ROW_HEIGHT) {
        select(index);
        return;
      }
    }
  }

  @Override
  public void handleMouseInput() throws IOException {
    super.handleMouseInput();
    int wheel = Mouse.getEventDWheel();
    if (wheel != 0) {
      scroll = Math.max(0, Math.min(maxScroll(), scroll + (wheel > 0 ? -1 : 1)));
    }
  }

  private int toDesignX(int screenX) {
    return Math.round((screenX - width / 2f) / PANEL_SCALE + width / 2f);
  }

  private int toDesignY(int screenY) {
    return Math.round((screenY - height / 2f) / PANEL_SCALE + height / 2f);
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    AnnunciatorStatus status = status();

    final float cx = width / 2f;
    final float cy = height / 2f;
    GlStateManager.pushMatrix();
    GlStateManager.translate(cx, cy, 0f);
    GlStateManager.scale(PANEL_SCALE, PANEL_SCALE, 1f);
    GlStateManager.translate(-cx, -cy, 0f);

    drawKeypad(status);
    drawLcd(status);
    drawLeds(status);
    drawEventList();
    updateKeys(status);

    super.drawScreen(toDesignX(mouseX), toDesignY(mouseY), partialTicks);
    GlStateManager.popMatrix();
  }

  private void drawKeypad(AnnunciatorStatus status) {
    drawRect(left - 2, top - 2, left + W + 2, top + H + 2, COLOR_BODY_EDGE);
    drawRect(left, top, left + W, top + H, COLOR_BODY);
    drawRect(left, top + H - 3, left + W, top + H, COLOR_BODY_SHADE);
    fontRenderer.drawString("CSM 5860", left + 10, top + 7, COLOR_LABEL);
    fontRenderer.drawString("REMOTE ANNUNCIATOR", left + 64, top + 7, COLOR_LABEL_DIM);
    String panel = status.getLink() == AnnunciatorStatus.LINK_NONE ? "NO PANEL"
        : status.getPanelTitle() + "  " + xyz(status.getPanelPos());
    fontRenderer.drawString(panel, left + W - 10 - fontRenderer.getStringWidth(panel), top + 7,
        COLOR_LABEL_DIM);
    drawRect(left + 6, listY - 14, left + W - 6, listY - 13, COLOR_BODY_SHADE);
    fontRenderer.drawString("EVENTS", left + 10, listY - 11, COLOR_LABEL);
    String count = events.size() + (events.size() == 1 ? " EVENT" : " EVENTS");
    fontRenderer.drawString(count, left + W - 10 - fontRenderer.getStringWidth(count),
        listY - 11, COLOR_LABEL_DIM);
  }

  private void drawLcd(AnnunciatorStatus status) {
    drawRect(lcdX - 4, lcdY - 4, lcdX + lcdW + 4, lcdY + lcdH + 4, COLOR_LCD_BEZEL);
    drawRect(lcdX, lcdY, lcdX + lcdW, lcdY + lcdH, status.canOperate() ? COLOR_LCD
        : COLOR_LCD_UNLINKED);
    AnnunciatorStatus.Event event = events.get(selected);
    String corner = status.isNormal() ? TileEntityRemoteAnnunciatorRenderer.clock(
        (int) ((annunciator.getWorld().getWorldTime() % 24000L) * 60 / 1000))
        : AnnunciatorStatus.counter(selected + 1, events.size());
    GlStateManager.pushMatrix();
    GlStateManager.translate(lcdX + LCD_PAD, lcdY + LCD_PAD, 0f);
    GlStateManager.scale(LCD_SCALE, LCD_SCALE, 1f);
    for (int row = 0; row < AnnunciatorStatus.LCD_ROWS; row++) {
      drawMono(event.line(row), 0, row * LCD_LINE);
    }
    if (!corner.isEmpty()) {
      drawMono(corner, (AnnunciatorStatus.LCD_COLUMNS - corner.length()) * LCD_CELL, 0);
    }
    GlStateManager.popMatrix();
  }

  /** Draws text in the LCD's fixed character cells, as a character LCD shows it. */
  private void drawMono(String text, int x, int y) {
    for (int i = 0; i < text.length() && i < AnnunciatorStatus.LCD_COLUMNS; i++) {
      char c = text.charAt(i);
      if (c == ' ') {
        continue;
      }
      int w = fontRenderer.getCharWidth(c);
      fontRenderer.drawString(String.valueOf(c), x + i * LCD_CELL + (LCD_CELL - w) / 2, y,
          COLOR_LCD_TEXT);
    }
  }

  private void drawLeds(AnnunciatorStatus status) {
    boolean flashOn = (ticks / 10) % 2 == 0;
    int[] leds = {status.powerLed(), status.alarmLed(), status.supervisoryLed(),
        status.troubleLed(), status.silencedLed()};
    for (int i = 0; i < leds.length; i++) {
      boolean lit = leds[i] == AnnunciatorStatus.LED_ON
          || (leds[i] == AnnunciatorStatus.LED_FLASH && flashOn);
      int x = ledX;
      int y = ledY + i * 13;
      drawRect(x - 1, y - 1, x + 7, y + 7, COLOR_LED_BEZEL);
      drawRect(x, y, x + 6, y + 6, lit ? LED_ON[i] : LED_OFF[i]);
      if (lit) {
        drawRect(x + 1, y + 1, x + 3, y + 3, 0x88FFFFFF);
      }
      fontRenderer.drawString(LED_LABELS[i], x + 11, y - 1, lit ? COLOR_LABEL : COLOR_LABEL_DIM);
    }
  }

  private void drawEventList() {
    drawRect(listX - 2, listY - 2, listX + listW + 2, listY + listH + 2, COLOR_LIST_EDGE);
    drawRect(listX, listY, listX + listW, listY + listH, COLOR_LIST_BG);
    for (int row = 0; row < VISIBLE_ROWS; row++) {
      int index = scroll + row;
      if (index >= events.size()) {
        break;
      }
      AnnunciatorStatus.Event event = events.get(index);
      int rowY = listY + 3 + row * ROW_HEIGHT;
      boolean isSelected = index == selected;
      if (isSelected) {
        drawRect(listX + 3, rowY - 1, listX + listW - 9, rowY + ROW_HEIGHT - 2, COLOR_ROW_SEL);
      }
      String number = (index + 1 < 10 ? "0" : "") + (index + 1);
      fontRenderer.drawString(number, listX + 6, rowY, COLOR_AMBER_DIM);
      int colour = event.kind == AnnunciatorStatus.Event.ALARM ? COLOR_ALARM
          : event.kind == AnnunciatorStatus.Event.STATUS ? COLOR_AMBER_HEAD : COLOR_AMBER;
      fontRenderer.drawString(trim(event.text, listW - 40), listX + 24, rowY, colour);
    }
    if (maxScroll() > 0) {
      int trackX = listX + listW - 6;
      drawRect(trackX, listY + 3, trackX + 3, listY + listH - 3, 0xFF2A2620);
      int span = listH - 6;
      int thumbH = Math.max(8, span * VISIBLE_ROWS / events.size());
      int thumbY = listY + 3 + (span - thumbH) * scroll / maxScroll();
      drawRect(trackX, thumbY, trackX + 3, thumbY + thumbH, COLOR_AMBER_DIM);
    }
  }

  /** The keys work only on a panel that answered, and as the panel's own do in each state. */
  private void updateKeys(AnnunciatorStatus status) {
    boolean on = status.canOperate();
    boolean alarm = status.isAlarm();
    for (GuiButton button : buttonList) {
      switch (button.id) {
        case BTN_ACK:
          button.enabled = on && ((alarm && !status.isAcknowledged())
              || status.isTroubleLatched());
          break;
        case BTN_SILENCE:
          button.enabled = on && alarm;
          button.displayString = status.isSilenced() ? "RESOUND" : "SILENCE";
          break;
        case BTN_RESET:
          button.enabled = on && alarm;
          break;
        case BTN_DRILL:
          button.enabled = on && !alarm;
          break;
        default:
          break;
      }
    }
  }

  private String trim(String text, int maxPx) {
    String s = text;
    while (s.length() > 0 && fontRenderer.getStringWidth(s) > maxPx) {
      s = s.substring(0, s.length() - 1);
    }
    return s;
  }

  private static String xyz(BlockPos p) {
    return p == null ? "" : p.getX() + ", " + p.getY() + ", " + p.getZ();
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }

  /** A flat keypad key, drawn to match the keypad rather than as a vanilla stone button. */
  private static final class Key extends GuiButton {

    private final int faceColor;

    private Key(int id, int x, int y, int width, int height, String text, int faceColor) {
      super(id, x, y, width, height, text);
      this.faceColor = faceColor;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY, float partialTicks) {
      if (!visible) {
        return;
      }
      hovered = mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
      int face = !enabled ? COLOR_KEY_DISABLED
          : (hovered && faceColor == COLOR_KEY_FACE ? COLOR_KEY_HOVER : faceColor);
      drawRect(x, y, x + width, y + height, COLOR_KEY_EDGE);
      drawRect(x + 1, y + 1, x + width - 1, y + height - 1, face);
      drawRect(x + 1, y + 1, x + width - 1, y + 2, COLOR_KEY_HILIGHT);
      int legend = !enabled ? COLOR_KEY_LEGEND_OFF
          : faceColor == COLOR_KEY_RESET ? 0xFFF6ECEC : COLOR_KEY_LEGEND;
      drawCenteredString(mc.fontRenderer, displayString, x + width / 2, y + (height - 8) / 2,
          legend);
    }
  }
}

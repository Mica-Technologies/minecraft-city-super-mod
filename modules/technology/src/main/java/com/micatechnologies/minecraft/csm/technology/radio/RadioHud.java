package com.micatechnologies.minecraft.csm.technology.radio;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The radio's display on the screen, at the right above the hotbar, while a radio the player
 * carries is on: the channel of the radio that talks (or of the first one on), TX while
 * transmitting with how long, RX with the talking unit and a signal meter while receiving, the
 * station and track on broadcast FM, and the last few typed messages, a Morse message filling in
 * letter by letter as it is keyed.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class RadioHud {

  private static final int TX_COLOR = 0xFFFF5A4A;
  private static final int RX_COLOR = 0xFF7CF08A;
  private static final int TEXT_COLOR = 0xFFE8EAEC;
  private static final int DIM_COLOR = 0xFFA8ACB0;

  /** One line: its text, its colour, and a signal meter (0 to 100, or -1 for none). */
  private static final class Line {

    final String text;
    final int color;
    final int signal;

    Line(String text, int color, int signal) {
      this.text = text;
      this.color = color;
      this.signal = signal;
    }
  }

  @SubscribeEvent
  public void onOverlay(RenderGameOverlayEvent.Post event) {
    if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || !RadioConfig.isHudShown()) {
      return;
    }
    Minecraft mc = Minecraft.getMinecraft();
    EntityPlayerSP player = mc.player;
    if (player == null || mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) {
      return;
    }
    List<RadioCarried.Radio> on = RadioCarried.onRadios(player);
    List<RadioClient.Message> messages = RadioClient.messages();
    if (on.isEmpty() && messages.isEmpty()) {
      return;
    }
    List<Line> lines = new ArrayList<>();
    // The display leads with the radio in hand (a BF-5 on FM, which cannot transmit,
    // included), then the off hand, then the one the talk key would use.
    RadioCarried.Radio main = null;
    for (int want : new int[]{player.inventory.currentItem, RadioCarried.OFF_HAND_SLOT}) {
      for (RadioCarried.Radio radio : on) {
        if (main == null && radio.slot == want) {
          main = radio;
        }
      }
    }
    if (main == null) {
      main = RadioCarried.transmitter(player);
    }
    if (main == null && !on.isEmpty()) {
      main = on.get(0);
    }
    if (main != null) {
      RadioTuning t = main.tuning;
      if (t.isBroadcast()) {
        lines.add(new Line(t.getModel().getProduct() + "  " + t.getLabel() + " MHz", TEXT_COLOR,
            -1));
        fmLines(lines, main);
      } else {
        RadioChannel preset = t.getSettings().isVfo() ? null
            : t.getModel().getChannels().get(t.getSettings().getChannel());
        String frequency = preset != null ? preset.getFrequencyText()
            : new RadioChannel("", t.getFrequencyHz(), false).getFrequencyText();
        lines.add(new Line(t.getModel().getProduct() + "  " + t.getLabel() + "  " + frequency,
            TEXT_COLOR, -1));
      }
    }
    if (on.size() > 1) {
      lines.add(new Line(I18n.format("csm.radio.hud.more", on.size() - 1), DIM_COLOR, -1));
    }
    if (RadioClient.isTransmitting()) {
      long seconds = (System.currentTimeMillis() - RadioClient.transmitStartMs()) / 1000L;
      String time = seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
      if (RadioClient.isMorseTransmitting()) {
        lines.add(new Line("TX CW  " + time + "  " + RadioClient.keyedText(), TX_COLOR, -1));
      } else if (RadioClient.isMicUnavailable()) {
        lines.add(new Line(I18n.format("csm.radio.hud.no_mic"), TX_COLOR, -1));
      } else {
        lines.add(new Line("TX  " + time, TX_COLOR, -1));
      }
    }
    for (RadioClient.Heard heard : RadioClient.heard()) {
      if (heard.reception == null || heard.reception.kind != RadioReception.OWN
          || heard.voice.isEnded() || !heard.selected) {
        continue;
      }
      String unit = heard.unitId == null || heard.unitId.isEmpty() ? "" : "  " + heard.unitId;
      lines.add(new Line("RX " + heard.reception.label + unit, RX_COLOR,
          heard.reception.signal));
    }
    int width = maxWidth(mc);
    for (RadioClient.Message m : messages) {
      String body = m.morse ? m.keyedSoFar() : m.text;
      if (m.morse && body.length() < m.text.length()) {
        body = body + "_";
      }
      String head = (m.sent ? "> " : "") + "[" + m.label + "] " + m.from + ": ";
      // A message wraps, up to four lines (a full 100 characters), rather than being cut
      // at the panel's edge.
      List<String> parts = mc.fontRenderer.listFormattedStringToWidth(head + body,
          width - 6);
      for (int i = 0; i < parts.size() && i < MESSAGE_LINES; i++) {
        String part = parts.get(i);
        if (i == MESSAGE_LINES - 1 && parts.size() > MESSAGE_LINES) {
          part = mc.fontRenderer.trimStringToWidth(part, width - 18) + "...";
        }
        lines.add(new Line((i == 0 ? "" : "  ") + part, m.sent ? DIM_COLOR : TEXT_COLOR, -1));
      }
    }
    draw(mc, lines);
  }

  private static void fmLines(List<Line> lines, RadioCarried.Radio radio) {
    if (!RadioFm.isAvailable()) {
      lines.add(new Line(I18n.format("csm.radio.hud.fm_none"), DIM_COLOR, -1));
      return;
    }
    String key = RadioClient.ownKey(radio.slot);
    String[] playing = RadioFm.nowPlaying(key);
    int signal = RadioFm.signal(key);
    if (playing == null || signal <= 0) {
      lines.add(new Line(I18n.format("csm.radio.hud.fm_no_signal"), DIM_COLOR, -1));
      return;
    }
    lines.add(new Line(playing.length > 0 ? playing[0] : "", RX_COLOR, signal));
    String title = playing.length > 1 ? playing[1] : "";
    String artist = playing.length > 2 ? playing[2] : "";
    if (!title.isEmpty() || !artist.isEmpty()) {
      lines.add(new Line(artist.isEmpty() ? title : title + " - " + artist, TEXT_COLOR, -1));
    }
  }

  /** The most lines one message takes on the panel. */
  private static final int MESSAGE_LINES = 4;

  /** The panel's widest, in scaled pixels: clear of the hotbar. */
  private static int maxWidth(Minecraft mc) {
    return Math.min(240, new ScaledResolution(mc).getScaledWidth() / 2 - 100);
  }

  private static void draw(Minecraft mc, List<Line> lines) {
    if (lines.isEmpty()) {
      return;
    }
    FontRenderer font = mc.fontRenderer;
    ScaledResolution res = new ScaledResolution(mc);
    int maxWidth = maxWidth(mc);
    int width = 0;
    List<String> texts = new ArrayList<>();
    for (Line line : lines) {
      String text = font.trimStringToWidth(line.text, maxWidth - (line.signal >= 0 ? 14 : 0));
      texts.add(text);
      width = Math.max(width, font.getStringWidth(text) + (line.signal >= 0 ? 14 : 0));
    }
    int height = lines.size() * 10 + 4;
    int x1 = res.getScaledWidth() - 4;
    int x0 = x1 - width - 6;
    int y1 = res.getScaledHeight() - 46;
    int y0 = y1 - height;
    Gui.drawRect(x0, y0, x1, y1, 0x90101214);
    for (int i = 0; i < lines.size(); i++) {
      Line line = lines.get(i);
      int y = y0 + 3 + i * 10;
      font.drawStringWithShadow(texts.get(i), x0 + 3, y, line.color);
      if (line.signal >= 0) {
        int bars = Math.max(1, (int) Math.ceil(line.signal / 25.0));
        int bx = x1 - 12;
        for (int b = 0; b < 4; b++) {
          int h = 2 + b * 2;
          Gui.drawRect(bx + b * 2 + b, y + 8 - h, bx + b * 2 + b + 2, y + 8,
              b < bars ? line.color : 0x60FFFFFF);
        }
      }
    }
  }
}

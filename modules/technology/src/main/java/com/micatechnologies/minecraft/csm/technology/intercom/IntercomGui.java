package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.codeutils.CsmTts;
import com.micatechnologies.minecraft.csm.technology.CsmTechnology;
import com.micatechnologies.minecraft.csm.technology.radio.RadioBand;
import com.micatechnologies.minecraft.csm.technology.radio.RadioChannel;
import com.micatechnologies.minecraft.csm.technology.radio.RadioClient;
import com.micatechnologies.minecraft.csm.technology.radio.RadioConfig;
import com.micatechnologies.minecraft.csm.technology.radio.RadioFm;
import com.micatechnologies.minecraft.csm.technology.radio.RadioMic;
import com.micatechnologies.minecraft.csm.technology.radio.RadioModel;
import com.micatechnologies.minecraft.csm.technology.radio.RadioTuning;
import com.micatechnologies.minecraft.csm.technology.radio.RadioVoiceCodec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

/**
 * An intercom's screen, on two tabs. <b>Page</b>: the zone keys choose who is paged, Talk is held
 * to speak (or the radio's talk key), and a typed page is read out. <b>Zones</b>: each zone's
 * name and what it plays between pages, with its frequency and volume.
 *
 * <p>There is no Save: every change is sent as it is made, and a typed name or frequency when
 * Enter is pressed or the field is left.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class IntercomGui extends GuiScreen {

  private static final int WIDTH = 280;
  private static final int HEIGHT = 208;

  private static final int ID_TAB_PAGE = 1;
  private static final int ID_TAB_ZONES = 2;
  private static final int ID_ALL = 3;
  private static final int ID_TALK = 4;
  private static final int ID_SEND = 5;
  private static final int ID_VOICE = 6;
  private static final int ID_CHIME = 7;
  private static final int ID_LOCK = 8;
  private static final int ID_SOURCE = 9;
  private static final int ID_DOWN = 10;
  private static final int ID_UP = 11;
  private static final int ID_QUIETER = 12;
  private static final int ID_LOUDER = 13;
  private static final int ID_ZONE = 20;

  private static final int COLOUR_BODY = 0xFF2A2D31;
  private static final int COLOUR_FRAME = 0xFF9AA0A6;
  private static final int COLOUR_LCD = 0xFF12301F;
  private static final int COLOUR_LCD_TEXT = 0xFF7CF2A4;
  private static final int COLOUR_TEXT = 0xFFE8E8E8;
  private static final int COLOUR_DIM = 0xFF9AA0A6;
  private static final int COLOUR_LED_ON = 0xFF38E070;
  private static final int COLOUR_LED_BUSY = 0xFFFF4A3A;
  private static final int COLOUR_LED_OFF = 0xFF45494E;

  /** Remembered between openings, as the keys on a real panel stay where they were left. */
  private static int mask = 1;
  private static String typed = "";

  private final TileEntityIntercom intercom;
  private boolean zonesTab;
  private int zone;
  private GuiTextField message;
  private GuiTextField name;
  private GuiTextField frequency;
  private GuiButton talkButton;
  private int left;
  private int top;
  private String status = "";
  private long statusUntilMs;

  private boolean talking;
  /** Talk pressed on the button, as against the key. */
  private boolean buttonHeld;
  /** What the fields were filled with, to tell an edit from somebody else's change. */
  private String filledName = "";
  private String filledFrequency = "";
  private int talkTicks;
  /** Refused or timed out: wait for Talk to be let go before trying again. */
  private boolean letGoFirst;

  public IntercomGui(TileEntityIntercom intercom) {
    this.intercom = intercom;
  }

  IntercomData getData() {
    return intercom.getData();
  }

  private IntercomSettings settings() {
    return getData().getSettings();
  }

  private BlockPos pos() {
    return getData().getPos();
  }

  /** Applies a change here at once and sends it. */
  private void send(IntercomSettings now) {
    getData().setSettings(now);
    CsmTechnology.NETWORK.sendToServer(new IntercomSettingsPacket(pos(), now));
  }

  private void say(String text) {
    status = text;
    statusUntilMs = System.currentTimeMillis() + 5000L;
  }

  /** The server would not carry a page, and why. */
  void refused(String why) {
    say(why);
    if (talking) {
      stopTalking(false);
      letGoFirst = true;
    }
  }

  // --- layout --------------------------------------------------------------------------------

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    left = (width - WIDTH) / 2;
    top = (height - HEIGHT) / 2;
    build();
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
    apply();
    if (message != null) {
      typed = message.getText();
    }
    if (talking) {
      stopTalking(true);
    }
  }

  private void build() {
    if (message != null) {
      typed = message.getText();
    }
    buttonList.clear();
    message = null;
    name = null;
    frequency = null;
    talkButton = null;
    GuiButton page = new GuiButton(ID_TAB_PAGE, left + 8, top + 34, 130, 20,
        I18n.format("csm.intercom.gui.tab_page"));
    GuiButton zones = new GuiButton(ID_TAB_ZONES, left + 142, top + 34, 130, 20,
        I18n.format("csm.intercom.gui.tab_zones"));
    page.enabled = zonesTab;
    zones.enabled = !zonesTab;
    buttonList.add(page);
    buttonList.add(zones);
    int w = zonesTab ? 64 : 50;
    for (int i = 0; i < IntercomSettings.ZONES; i++) {
      GuiButton key = new GuiButton(ID_ZONE + i, left + 8 + i * (w + 2), top + 66, w, 20,
          fit(zoneLabel(i), w - 6));
      key.enabled = !zonesTab || i != zone;
      buttonList.add(key);
    }
    if (zonesTab) {
      buildZones();
    } else {
      buildPage();
    }
  }

  private void buildPage() {
    buttonList.add(new GuiButton(ID_ALL, left + 8 + 4 * 52, top + 66, 56, 20,
        I18n.format("csm.intercom.gui.all")));
    talkButton = new GuiButton(ID_TALK, left + 8, top + 92, 264, 20,
        I18n.format("csm.intercom.gui.talk", keyName()));
    talkButton.enabled = RadioConfig.isMicrophoneEnabled();
    buttonList.add(talkButton);
    message = new GuiTextField(0, fontRenderer, left + 9, top + 130, 262, 16);
    message.setMaxStringLength(IntercomSettings.MAX_PAGE);
    message.setText(typed);
    GuiButton voice = new GuiButton(ID_VOICE, left + 8, top + 150, 154, 20,
        fit(I18n.format("csm.intercom.gui.voice", CsmTts.getDisplayName(voice())), 148));
    voice.enabled = CsmTts.hasEngine();
    buttonList.add(voice);
    buttonList.add(new GuiButton(ID_SEND, left + 166, top + 150, 106, 20,
        I18n.format("csm.intercom.gui.send")));
    buttonList.add(new GuiButton(ID_CHIME, left + 8, top + 182, 130, 20,
        I18n.format(settings().isChime() ? "csm.intercom.gui.chime_on"
            : "csm.intercom.gui.chime_off")));
    GuiButton lock = new GuiButton(ID_LOCK, left + 142, top + 182, 130, 20,
        I18n.format(settings().isLocked() ? "csm.intercom.gui.locked"
            : "csm.intercom.gui.unlocked"));
    lock.enabled = getData().getOwner() == null
        || mc.player.getUniqueID().equals(getData().getOwner())
        || mc.player.canUseCommand(2, "");
    buttonList.add(lock);
  }

  private void buildZones() {
    IntercomZone z = settings().zone(zone);
    name = new GuiTextField(1, fontRenderer, left + 79, top + 96, 192, 16);
    name.setMaxStringLength(IntercomZone.MAX_NAME);
    name.setText(z.getName());
    filledName = name.getText();
    buttonList.add(new GuiButton(ID_SOURCE, left + 78, top + 116, 194, 20,
        I18n.format("csm.intercom.gui.source_" + z.getSource().name().toLowerCase(
            java.util.Locale.ROOT))));
    boolean plays = z.getSource() != IntercomZone.Source.OFF;
    if (plays) {
      frequency = new GuiTextField(2, fontRenderer, left + 103, top + 142, 60, 16);
      frequency.setMaxStringLength(9);
      frequency.setText(tuned(z));
      filledFrequency = frequency.getText();
      buttonList.add(new GuiButton(ID_DOWN, left + 78, top + 140, 20, 20, "<"));
      buttonList.add(new GuiButton(ID_UP, left + 168, top + 140, 20, 20, ">"));
      buttonList.add(new GuiButton(ID_QUIETER, left + 78, top + 164, 20, 20, "-"));
      buttonList.add(new GuiButton(ID_LOUDER, left + 168, top + 164, 20, 20, "+"));
    }
  }

  private static String tuned(IntercomZone z) {
    return z.getSource() == IntercomZone.Source.FM ? z.fmText() : z.radioText();
  }

  private String voice() {
    String v = settings().getVoice();
    return v.isEmpty() ? CsmTts.getDefaultVoice() : v;
  }

  private static String keyName() {
    return GameSettings.getKeyDisplayString(RadioClient.TALK.getKeyCode());
  }

  private String zoneLabel(int i) {
    String n = settings().zone(i).getName();
    return n.isEmpty() ? I18n.format("csm.intercom.gui.zone", i + 1) : (i + 1) + " " + n;
  }

  private String fit(String s, int w) {
    return fontRenderer.getStringWidth(s) <= w ? s
        : fontRenderer.trimStringToWidth(s, w - fontRenderer.getStringWidth("..")) + "..";
  }

  // --- buttons and fields --------------------------------------------------------------------

  /** Sends a name or frequency typed and not yet entered. */
  private void apply() {
    if (name == null) {
      return;
    }
    IntercomZone was = settings().zone(zone);
    IntercomZone now = was;
    // Only what was edited here: somebody else may have changed the rest meanwhile.
    if (!name.getText().equals(filledName)) {
      now = now.withName(name.getText());
      filledName = name.getText();
    }
    if (frequency != null && !frequency.getText().equals(filledFrequency)) {
      filledFrequency = frequency.getText();
      long hz = RadioTuning.parseMegahertz(frequency.getText());
      if (was.getSource() == IntercomZone.Source.FM) {
        if (hz > 0 && RadioBand.BROADCAST_FM.contains(hz)) {
          now = now.withFm((int) hz);
        } else {
          say(I18n.format("csm.intercom.gui.bad_fm"));
        }
      } else if (hz > 0 && IntercomZone.tuneRadio(hz) > 0) {
        now = now.withRadio((int) hz);
      } else {
        say(I18n.format("csm.intercom.gui.bad_radio"));
      }
    }
    if (!was.getName().equals(now.getName()) || was.getFmHz() != now.getFmHz()
        || was.getRadioHz() != now.getRadioHz()) {
      send(settings().withZone(zone, now));
    }
  }

  private void set(IntercomZone now) {
    send(settings().withZone(zone, now));
    build();
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    int id = button.id;
    if (id == ID_TALK) {
      buttonHeld = true;
      return;
    }
    apply();
    IntercomZone z = settings().zone(zone);
    if (id >= ID_ZONE) {
      if (zonesTab) {
        zone = id - ID_ZONE;
        build();
      } else {
        mask ^= 1 << (id - ID_ZONE);
      }
      return;
    }
    switch (id) {
      case ID_TAB_PAGE:
      case ID_TAB_ZONES:
        zonesTab = id == ID_TAB_ZONES;
        build();
        break;
      case ID_ALL:
        mask = mask == IntercomSettings.ALL_ZONES ? 0 : IntercomSettings.ALL_ZONES;
        break;
      case ID_SEND:
        sendText();
        break;
      case ID_VOICE:
        List<String> voices = CsmTts.getAvailableVoiceIds();
        if (!voices.isEmpty()) {
          send(settings().withVoice(
              voices.get((voices.indexOf(voice()) + 1) % voices.size())));
          build();
        }
        break;
      case ID_CHIME:
        send(settings().withChime(!settings().isChime()));
        build();
        break;
      case ID_LOCK:
        send(settings().withLocked(!settings().isLocked()));
        build();
        break;
      case ID_SOURCE:
        set(z.withSource(nextSource(z.getSource())));
        break;
      case ID_DOWN:
      case ID_UP:
        step(z, id == ID_UP ? 1 : -1);
        break;
      case ID_QUIETER:
        set(z.withVolume(z.getVolume() - 1));
        break;
      case ID_LOUDER:
        set(z.withVolume(z.getVolume() + 1));
        break;
      default:
        break;
    }
  }

  /** Off, FM (only with LDEncore to play it), radio, and round again. */
  private static IntercomZone.Source nextSource(IntercomZone.Source source) {
    if (source == IntercomZone.Source.OFF) {
      return RadioFm.isAvailable() ? IntercomZone.Source.FM : IntercomZone.Source.RADIO;
    }
    return source == IntercomZone.Source.FM ? IntercomZone.Source.RADIO
        : IntercomZone.Source.OFF;
  }

  /**
   * The arrows: for FM, the next station received at the intercom, or the next channel when none
   * is; for radio, the next of the two-way radios' own channels.
   */
  private void step(IntercomZone z, int way) {
    if (z.getSource() == IntercomZone.Source.FM) {
      int[] stations = stations();
      int best = 0;
      int wrap = 0;
      for (int s : stations) {
        if ((s - z.getFmTenths()) * way > 0 && (best == 0 || (best - s) * way > 0)) {
          best = s;
        }
        if (wrap == 0 || (wrap - s) * way > 0) {
          wrap = s;
        }
      }
      int to = best != 0 ? best : wrap;
      set(z.withFm(to != 0 ? to * 100_000 : RadioBand.BROADCAST_FM.step(z.getFmHz(), way)));
      return;
    }
    List<RadioChannel> talkgroups = RadioModel.HARROW_XG100.getChannels();
    List<RadioChannel> consumer = RadioModel.MICAROLLA_EM1000.getChannels();
    int n = talkgroups.size() + consumer.size();
    int at = -1;
    for (int i = 0; i < n && at < 0; i++) {
      if (channel(talkgroups, consumer, i) == z.getRadioHz()) {
        at = i;
      }
    }
    set(z.withRadio(channel(talkgroups, consumer,
        at < 0 ? 0 : Math.floorMod(at + way, n))));
  }

  private static int channel(List<RadioChannel> a, List<RadioChannel> b, int i) {
    return (i < a.size() ? a.get(i) : b.get(i - a.size())).getFrequencyHz();
  }

  private int[] stations() {
    return RadioFm.receivable(pos().getX() + 0.5, pos().getY() + 0.5, pos().getZ() + 0.5);
  }

  private void sendText() {
    if (mask == 0) {
      say(I18n.format("csm.intercom.gui.pick_zone"));
    } else if (CsmText.clean(message.getText(), IntercomSettings.MAX_PAGE).isEmpty()) {
      say(I18n.format("csm.intercom.gui.type_first"));
    } else {
      CsmTechnology.NETWORK.sendToServer(
          IntercomTalkPacket.text(pos(), mask, message.getText()));
      say(I18n.format("csm.intercom.gui.sent"));
    }
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    boolean enter = keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER;
    if (message != null && message.isFocused()) {
      if (enter) {
        sendText();
        return;
      }
      if (message.textboxKeyTyped(typedChar, keyCode)) {
        return;
      }
    }
    for (GuiTextField f : new GuiTextField[]{name, frequency}) {
      if (f != null && f.isFocused()) {
        if (enter) {
          apply();
          build();
          return;
        }
        if (f.textboxKeyTyped(typedChar, keyCode)) {
          return;
        }
      }
    }
    super.keyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    boolean editing = name != null && (name.isFocused()
        || frequency != null && frequency.isFocused());
    for (GuiTextField f : new GuiTextField[]{message, name, frequency}) {
      if (f != null) {
        f.mouseClicked(mouseX, mouseY, mouseButton);
      }
    }
    if (editing && !name.isFocused() && (frequency == null || !frequency.isFocused())) {
      apply();
    }
    super.mouseClicked(mouseX, mouseY, mouseButton);
  }

  @Override
  protected void mouseReleased(int mouseX, int mouseY, int state) {
    super.mouseReleased(mouseX, mouseY, state);
    buttonHeld = false;
  }

  // --- talking -------------------------------------------------------------------------------

  @Override
  public void updateScreen() {
    for (GuiTextField f : new GuiTextField[]{message, name, frequency}) {
      if (f != null) {
        f.updateCursorCounter();
      }
    }
    if (intercom.isInvalid()) {
      mc.displayGuiScreen(null);
      return;
    }
    if (zonesTab && name != null && !name.isFocused()
        && (frequency == null || !frequency.isFocused())) {
      IntercomZone z = settings().zone(zone);
      if (name.getText().equals(filledName) && !z.getName().equals(filledName)
          || (z.getSource() != IntercomZone.Source.OFF) != (frequency != null)
          || frequency != null && frequency.getText().equals(filledFrequency)
          && !tuned(z).equals(filledFrequency)) {
        // Changed by somebody else.
        build();
      }
    }
    if (!Display.isActive()) {
      // The release of a button let go in another window never arrives here.
      buttonHeld = false;
    }
    int key = RadioClient.TALK.getKeyCode();
    boolean keyHeld = !zonesTab && !message.isFocused() && key > 0
        && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key);
    boolean wants = !zonesTab && RadioConfig.isMicrophoneEnabled() && (buttonHeld || keyHeld);
    if (!wants) {
      letGoFirst = false;
      if (talking) {
        stopTalking(true);
      }
      return;
    }
    if (!talking) {
      if (letGoFirst) {
        return;
      }
      if (mask == 0) {
        say(I18n.format("csm.intercom.gui.pick_zone"));
        letGoFirst = true;
        return;
      }
      talking = true;
      talkTicks = 0;
      status = "";
      CsmTechnology.NETWORK.sendToServer(IntercomTalkPacket.start(pos(), mask));
      return;
    }
    talkTicks++;
    if (talkTicks == chimeTicks()) {
      RadioMic.start();
    }
    if (talkTicks > chimeTicks()) {
      ByteArrayOutputStream out = new ByteArrayOutputStream(RadioVoiceCodec.FRAME_SAMPLES * 2);
      byte[] frame;
      while ((frame = RadioMic.poll()) != null) {
        if (out.size() + frame.length <= RadioVoiceCodec.MAX_PACKET_BYTES) {
          out.write(frame, 0, frame.length);
        }
      }
      if (out.size() > 0) {
        CsmTechnology.NETWORK.sendToServer(IntercomTalkPacket.voice(out.toByteArray()));
      }
    }
  }

  /** How long after Talk the speaking starts: once the chime has rung. */
  private int chimeTicks() {
    return settings().isChime() ? IntercomServer.CHIME_TICKS : 1;
  }

  private void stopTalking(boolean tell) {
    talking = false;
    RadioMic.stop();
    if (tell) {
      CsmTechnology.NETWORK.sendToServer(IntercomTalkPacket.end());
    }
  }

  // --- drawing -------------------------------------------------------------------------------

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    drawRect(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, COLOUR_FRAME);
    drawRect(left, top, left + WIDTH, top + HEIGHT, COLOUR_BODY);
    drawRect(left + 8, top + 6, left + WIDTH - 8, top + 30, COLOUR_LCD);
    fontRenderer.drawString(fit(lcdTop(), WIDTH - 24), left + 12, top + 9, COLOUR_LCD_TEXT);
    fontRenderer.drawString(fit(lcdBottom(), WIDTH - 24), left + 12, top + 19, COLOUR_LCD_TEXT);
    int w = zonesTab ? 64 : 50;
    for (int i = 0; i < IntercomSettings.ZONES; i++) {
      int x = left + 8 + i * (w + 2);
      boolean on = zonesTab ? i == zone : (mask & 1 << i) != 0;
      drawRect(x + 1, top + 60, x + w - 1, top + 64,
          !on ? COLOUR_LED_OFF : talking ? COLOUR_LED_BUSY : COLOUR_LED_ON);
    }
    if (zonesTab) {
      drawZones();
    } else {
      fontRenderer.drawString(I18n.format("csm.intercom.gui.message"), left + 9, top + 119,
          COLOUR_DIM);
    }
    for (GuiTextField f : new GuiTextField[]{message, name, frequency}) {
      if (f != null) {
        f.drawTextBox();
      }
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  private void drawZones() {
    IntercomZone z = settings().zone(zone);
    label("csm.intercom.gui.name", 100);
    label("csm.intercom.gui.plays", 122);
    if (z.getSource() == IntercomZone.Source.OFF) {
      return;
    }
    label("csm.intercom.gui.frequency", 146);
    label("csm.intercom.gui.volume", 170);
    fontRenderer.drawString(I18n.format("csm.intercom.gui.mhz"), left + 194, top + 146,
        COLOUR_DIM);
    for (int i = 0; i < IntercomZone.MAX_VOLUME; i++) {
      drawRect(left + 103 + i * 6, top + 170, left + 107 + i * 6, top + 178,
          i < z.getVolume() ? COLOUR_LED_ON : COLOUR_LED_OFF);
    }
    fontRenderer.drawString(fit(receiving(z), WIDTH - 20), left + 10, top + 192, COLOUR_TEXT);
  }

  private void label(String key, int y) {
    fontRenderer.drawString(I18n.format(key), left + 10, top + y, COLOUR_DIM);
  }

  /** What the zone being set is receiving. */
  private String receiving(IntercomZone z) {
    if (z.getSource() == IntercomZone.Source.RADIO) {
      return I18n.format("csm.intercom.gui.listening", z.radioLabel());
    }
    if (!RadioFm.isAvailable()) {
      return I18n.format("csm.intercom.gui.needs_ldencore");
    }
    if (getData().countIn(zone) == 0) {
      return I18n.format("csm.intercom.gui.no_links");
    }
    String[] now = RadioFm.nowPlaying(IntercomClient.key(pos(), zone));
    if (now == null) {
      return I18n.format("csm.intercom.gui.no_station");
    }
    StringBuilder out = new StringBuilder(now[0]);
    if (!now[1].isEmpty()) {
      out.append(": ").append(now[1]);
    }
    if (now.length > 2 && !now[2].isEmpty()) {
      out.append(" - ").append(now[2]);
    }
    return out.toString();
  }

  private String lcdTop() {
    if (zonesTab) {
      return I18n.format("csm.intercom.gui.lcd_zone", zoneLabel(zone), getData().countIn(zone));
    }
    if (mask == 0) {
      return I18n.format("csm.intercom.gui.lcd_none");
    }
    if (mask == IntercomSettings.ALL_ZONES) {
      return I18n.format("csm.intercom.gui.lcd_all", getData().countInAll(IntercomSettings.ALL_ZONES));
    }
    StringBuilder names = new StringBuilder();
    int speakers = 0;
    for (int i = 0; i < IntercomSettings.ZONES; i++) {
      if ((mask & 1 << i) != 0) {
        names.append(names.length() > 0 ? ", " : "").append(zoneLabel(i));
        speakers += getData().countIn(i);
      }
    }
    return I18n.format("csm.intercom.gui.lcd_zone", names.toString(), speakers);
  }

  private String lcdBottom() {
    if (IntercomClient.isAlarm()) {
      return I18n.format("csm.intercom.gui.alarm");
    }
    if (talking) {
      if (talkTicks > chimeTicks() && RadioMic.isUnavailable()) {
        return I18n.format("csm.intercom.gui.no_mic");
      }
      return I18n.format(talkTicks < chimeTicks() + 2 ? "csm.intercom.gui.wait"
          : "csm.intercom.gui.speak");
    }
    if (!status.isEmpty() && System.currentTimeMillis() < statusUntilMs) {
      return status;
    }
    if (getData().countInAll(IntercomSettings.ALL_ZONES) == 0) {
      return I18n.format("csm.intercom.gui.link_first");
    }
    if (!zonesTab && !RadioConfig.isMicrophoneEnabled()) {
      return I18n.format("csm.intercom.gui.mic_off");
    }
    return I18n.format("csm.intercom.gui.ready");
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

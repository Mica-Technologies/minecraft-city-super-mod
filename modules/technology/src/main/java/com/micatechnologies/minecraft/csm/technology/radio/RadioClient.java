package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.codeutils.CsmTts;
import com.micatechnologies.minecraft.csm.technology.CsmTechnology;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomClient;
import java.io.ByteArrayOutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * The radios on the client: the talk, message and Morse keys, what is being received and from
 * where, the hand key's sidetone, and broadcast FM.
 *
 * <p>Push to talk opens the microphone only while the key is held ({@link RadioMic}) and sends a
 * frame a tick. The Morse key sends a 700 Hz tone instead, for as long as it is held, and keeps
 * the transmission open through the gaps between letters; the sender hears it as sidetone and
 * sees what they keyed read back. Received voice plays through {@link RadioAudioOut}: in the
 * listener's ear from their own radio, or from the radio another player carries or one standing
 * nearby, fading with distance and panned to its side. When two transmissions reach one radio at
 * once the stronger is heard, as an FM receiver captures the stronger signal.</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class RadioClient {

  private static final String CATEGORY = "key.categories.csm_technology";
  public static final KeyBinding TALK = new KeyBinding("key.csm_technology.radio_talk", Keyboard.KEY_V,
      CATEGORY);
  static final KeyBinding MESSAGE = new KeyBinding("key.csm_technology.radio_message",
      Keyboard.KEY_B, CATEGORY);
  static final KeyBinding MORSE = new KeyBinding("key.csm_technology.radio_morse",
      Keyboard.KEY_N, CATEGORY);

  /** How long the Morse key keeps a transmission open after it is let go, in ticks. */
  private static final int MORSE_HANG_TICKS = 30;
  /** How long a typed message stays on the display, in milliseconds. */
  static final long MESSAGE_MS = 20_000L;

  // --- transmitting --------------------------------------------------------------------------

  private enum Tx { NONE, VOICE, MORSE }

  private static Tx tx = Tx.NONE;
  private static long txStartMs;
  private static int morseIdleTicks;
  @Nullable
  private static RadioAudioOut.ToneVoice sidetone;
  private static final MorseKeyer KEYER = new MorseKeyer();
  private static boolean messageWasDown;

  // --- receiving -----------------------------------------------------------------------------

  /** A transmission being heard. */
  static final class Heard {

    final int stream;
    final RadioAudioOut.StreamVoice voice = new RadioAudioOut.StreamVoice();
    RadioReception reception;
    String unitId;
    long lastMs;
    /** Whether this is the stream its radio plays: the strongest on it. Volume does not count. */
    boolean selected = true;

    Heard(int stream) {
      this.stream = stream;
    }
  }

  /** A message on the display. */
  static final class Message {

    final String label;
    final String from;
    final String text;
    final boolean morse;
    final boolean sent;
    final long atMs;
    final int durationMs;

    Message(String label, String from, String text, boolean morse, boolean sent) {
      this.label = label;
      this.from = from;
      this.text = text;
      this.morse = morse;
      this.sent = sent;
      this.atMs = System.currentTimeMillis();
      this.durationMs = morse ? RadioMorse.durationMs(text) : 0;
      if (morse) {
        StringBuilder keyed = new StringBuilder();
        List<Long> ends = new ArrayList<>();
        long at = 0;
        for (RadioMorse.Element e : RadioMorse.key(text)) {
          at += e.units;
          if (e.completes != 0) {
            keyed.append(e.completes);
            ends.add(at);
          }
        }
        this.keyed = keyed.toString();
        this.keyedEnds = new long[ends.size()];
        for (int i = 0; i < keyedEnds.length; i++) {
          keyedEnds[i] = ends.get(i);
        }
      } else {
        this.keyed = text;
        this.keyedEnds = new long[0];
      }
    }

    /** The characters a Morse message completes, and the unit each one is finished at. */
    private final String keyed;
    private final long[] keyedEnds;

    /** How much of a Morse message has been keyed so far: the characters finished. */
    String keyedSoFar() {
      if (!morse) {
        return text;
      }
      long units = (System.currentTimeMillis() - atMs) / RadioMorse.UNIT_MS;
      int done = 0;
      while (done < keyedEnds.length && keyedEnds[done] <= units) {
        done++;
      }
      return done == keyed.length() ? keyed : keyed.substring(0, done);
    }
  }

  private static final Map<Integer, Heard> HEARD = new HashMap<>();
  private static final Deque<Message> MESSAGES = new ArrayDeque<>();

  private RadioClient() {
  }

  /** From the client proxy's pre-initialisation. */
  public static void register() {
    ClientRegistry.registerKeyBinding(TALK);
    ClientRegistry.registerKeyBinding(MESSAGE);
    ClientRegistry.registerKeyBinding(MORSE);
    MinecraftForge.EVENT_BUS.register(new RadioClient.Events());
    MinecraftForge.EVENT_BUS.register(new RadioHud());
  }

  // --- what the display reads ----------------------------------------------------------------

  static boolean isTransmitting() {
    return tx != Tx.NONE;
  }

  static boolean isMorseTransmitting() {
    return tx == Tx.MORSE;
  }

  static long transmitStartMs() {
    return txStartMs;
  }

  /** What the hand key has keyed this transmission, read back. */
  static String keyedText() {
    return KEYER.text();
  }

  /** The transmissions being heard now. */
  static List<Heard> heard() {
    return new ArrayList<>(HEARD.values());
  }

  /** The messages still on the display, newest last. */
  static List<Message> messages() {
    long now = System.currentTimeMillis();
    while (!MESSAGES.isEmpty()
        && now - MESSAGES.peekFirst().atMs > MESSAGE_MS + MESSAGES.peekFirst().durationMs) {
      MESSAGES.pollFirst();
    }
    return new ArrayList<>(MESSAGES);
  }

  private static void addMessage(Message message) {
    MESSAGES.addLast(message);
    while (MESSAGES.size() > 4) {
      MESSAGES.pollFirst();
    }
  }

  // --- packets in ----------------------------------------------------------------------------

  static void onVoice(RadioVoiceDownPacket packet) {
    Heard heard = HEARD.get(packet.getStream());
    if (packet.isEnd()) {
      if (heard != null) {
        heard.voice.end();
      }
      return;
    }
    if (heard == null || heard.voice.isEnded()) {
      heard = new Heard(packet.getStream());
      HEARD.put(packet.getStream(), heard);
      RadioAudioOut.play(heard.voice);
    }
    heard.reception = packet.getReception();
    heard.unitId = packet.getUnitId();
    heard.lastMs = System.currentTimeMillis();
    heard.voice.signal = heard.reception.signal / 100.0;
    heard.voice.offer(packet.getData());
    // How loud is the tick's to say: another call or a page may come before this one.
  }

  static void onText(RadioTextDownPacket packet) {
    RadioReception reception = packet.getReception();
    addMessage(new Message(reception.label, packet.getFrom(), packet.getText(),
        packet.isMorse(), false));
    if (packet.isMorse()) {
      RadioAudioOut.ToneVoice tone = RadioAudioOut.ToneVoice.morse(packet.getText());
      updateGain(tone, reception);
      RadioAudioOut.play(tone);
    } else if (RadioConfig.isSpeakMessages() && CsmTts.hasEngine()
        && reception.kind == RadioReception.OWN) {
      CsmTts.say(packet.getFrom() + ". " + packet.getText(), CsmTts.getDefaultVoice());
    }
  }

  /** Sends a typed message from the radio that talks (the message screen calls this). */
  static void sendText(String text, boolean morse) {
    EntityPlayerSP player = Minecraft.getMinecraft().player;
    RadioCarried.Radio radio = player == null ? null : RadioCarried.transmitter(player);
    String clean = CsmText.clean(text, RadioTextUpPacket.MAX_LENGTH);
    if (radio == null || clean.isEmpty()) {
      return;
    }
    CsmTechnology.NETWORK.sendToServer(new RadioTextUpPacket(clean, morse));
    String unit = radio.tuning.getSettings().getUnitId();
    addMessage(new Message(radio.tuning.getLabel(), unit.isEmpty() ? player.getName() : unit,
        clean, morse, true));
    if (morse) {
      RadioAudioOut.ToneVoice tone = RadioAudioOut.ToneVoice.morse(clean);
      tone.gain = masterGain() * 0.35F;
      RadioAudioOut.play(tone);
    }
  }

  // --- gain and pan --------------------------------------------------------------------------

  /** The game's Master and Voice/Speech sliders times the config's radio volume. */
  public static float masterGain() {
    return CsmTts.getVolume() * RadioConfig.getVolume();
  }

  /** Where a reception is heard from, or null if it cannot be placed (an entity not loaded). */
  @Nullable
  private static double[] sourceOf(RadioReception reception, World world) {
    if (reception.kind == RadioReception.CARRIED) {
      Entity entity = world.getEntityByID(reception.entityId);
      return entity == null ? null
          : new double[]{entity.posX, entity.posY + entity.getEyeHeight() * 0.7, entity.posZ};
    }
    if (reception.kind == RadioReception.STANDING) {
      BlockPos pos = reception.pos;
      return new double[]{pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5};
    }
    return null;
  }

  private static void updateGain(RadioAudioOut.Voice voice, RadioReception reception) {
    Minecraft mc = Minecraft.getMinecraft();
    EntityPlayerSP me = mc.player;
    float volume = reception.volume / (float) RadioSettings.MAX_VOLUME;
    if (me == null || mc.world == null) {
      voice.gain = 0F;
      return;
    }
    if (reception.kind == RadioReception.OWN) {
      voice.gain = masterGain() * volume;
      voice.pan = 0F;
      return;
    }
    double[] at = sourceOf(reception, mc.world);
    if (at == null) {
      voice.gain = 0F;
      return;
    }
    double dx = at[0] - me.posX;
    double dz = at[2] - me.posZ;
    double distance = Math.sqrt(dx * dx + (at[1] - me.posY - me.getEyeHeight())
        * (at[1] - me.posY - me.getEyeHeight()) + dz * dz);
    float falloff = (float) RadioCoverage.falloff(distance, RadioReception.HEARING_RANGE);
    voice.gain = masterGain() * volume * falloff * falloff;
    voice.pan = panTo(me, at[0], at[2]);
  }

  /** Which side of the player something is: the angle between where they look and it. */
  public static float panTo(EntityPlayerSP me, double x, double z) {
    double dx = x - me.posX;
    double dz = z - me.posZ;
    double yaw = Math.toRadians(me.rotationYaw);
    double rightX = -Math.cos(yaw);
    double rightZ = -Math.sin(yaw);
    double length = Math.max(1e-6, Math.sqrt(dx * dx + dz * dz));
    return (float) MathHelper.clamp(-(dx * rightX + dz * rightZ) / length * 0.7, -0.7, 0.7);
  }

  // --- the tick ------------------------------------------------------------------------------

  /** The client tick, on the Forge bus. */
  public static final class Events {

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
        return;
      }
      Minecraft mc = Minecraft.getMinecraft();
      EntityPlayerSP player = mc.player;
      if (player == null || mc.world == null) {
        return;
      }
      tickTransmit(mc, player);
      tickReceive(mc);
      IntercomClient.tick(player);
      tickFm(mc, player);
      boolean messageDown = mc.currentScreen == null && isDown(MESSAGE);
      if (messageDown && !messageWasDown) {
        if (RadioCarried.transmitter(player) == null) {
          player.sendStatusMessage(new TextComponentTranslation("csm.radio.no_transmitter"),
              true);
        } else {
          mc.displayGuiScreen(new RadioMessageGui());
        }
      }
      messageWasDown = messageDown;
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
      Minecraft.getMinecraft().addScheduledTask(RadioClient::reset);
    }
  }

  private static void reset() {
    RadioMic.stop();
    tx = Tx.NONE;
    sidetone = null;
    HEARD.clear();
    MESSAGES.clear();
    RadioAudioOut.stopAll();
    IntercomClient.reset();
    RadioFm.releaseAll();
  }

  /**
   * Whether a key is held: the binding's own state, or its key read straight from the keyboard,
   * which keeps a held talk key down through anything that resets bindings mid-hold.
   */
  private static boolean isDown(KeyBinding key) {
    if (key.isKeyDown()) {
      return true;
    }
    int code = key.getKeyCode();
    return code > 0 && code < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(code);
  }

  private static void tickTransmit(Minecraft mc, EntityPlayerSP player) {
    boolean free = mc.currentScreen == null;
    boolean talkKey = free && isDown(TALK);
    boolean talk = talkKey && RadioConfig.isMicrophoneEnabled();
    boolean morse = free && isDown(MORSE);
    RadioCarried.Radio radio = RadioCarried.transmitter(player);
    if (talkKey && !talk && tx == Tx.NONE && !wasTalkWarned) {
      // Say why nothing happens, once a press: the microphone is turned off in the config.
      player.sendStatusMessage(new TextComponentTranslation("csm.radio.mic_off"), true);
      wasTalkWarned = true;
    }

    if (tx == Tx.NONE && (talk || morse)) {
      if (radio == null) {
        if (talk && !wasTalkWarned) {
          player.sendStatusMessage(new TextComponentTranslation("csm.radio.no_transmitter"),
              true);
        }
        wasTalkWarned = true;
        return;
      }
      tx = morse ? Tx.MORSE : Tx.VOICE;
      txStartMs = System.currentTimeMillis();
      morseIdleTicks = 0;
      KEYER.reset();
      if (tx == Tx.VOICE) {
        RadioMic.start();
      } else {
        sidetone = new RadioAudioOut.ToneVoice(RadioMorse.TONE_HZ);
        sidetone.gain = masterGain() * 0.35F;
        RadioAudioOut.play(sidetone);
      }
      if (radio.tuning.getModel().hasTalkPermit()) {
        // Ask at once: the microphone may take a moment to give its first frame.
        permitAsked = true;
        CsmTechnology.NETWORK.sendToServer(new RadioVoiceUpPacket(false, new byte[0]));
      }
    }
    if (!talkKey && !morse) {
      wasTalkWarned = false;
    }
    if (tx == Tx.NONE) {
      return;
    }

    boolean keep = radio != null && (tx == Tx.VOICE ? talk : morseIdleTicks < MORSE_HANG_TICKS);
    if (!keep) {
      stopTransmit();
      return;
    }

    if (tx == Tx.VOICE) {
      ByteArrayOutputStream out = new ByteArrayOutputStream(RadioVoiceCodec.FRAME_SAMPLES * 2);
      byte[] frame;
      while ((frame = RadioMic.poll()) != null
          && out.size() + frame.length <= RadioVoiceCodec.MAX_PACKET_BYTES) {
        out.write(frame, 0, frame.length);
      }
      if (out.size() > 0) {
        CsmTechnology.NETWORK.sendToServer(new RadioVoiceUpPacket(false, out.toByteArray()));
      }
    } else {
      morseIdleTicks = morse ? 0 : morseIdleTicks + 1;
      if (sidetone != null) {
        sidetone.keyDown = morse;
        sidetone.gain = masterGain() * 0.35F;
      }
      KEYER.update(morse, System.currentTimeMillis());
      CsmTechnology.NETWORK.sendToServer(new RadioVoiceUpPacket(false, MorseKeyer.frame(morse)));
    }
  }

  /** The server's answer to the key going down: the talk-permit chirp, or out of range. */
  static void onPermit(boolean granted) {
    if (tx == Tx.NONE || !permitAsked) {
      return;
    }
    permitAsked = false;
    RadioAudioOut.ToneVoice tone = granted ? RadioAudioOut.ToneVoice.talkPermit()
        : RadioAudioOut.ToneVoice.outOfRange();
    tone.gain = masterGain() * 0.25F;
    RadioAudioOut.play(tone);
    EntityPlayerSP player = Minecraft.getMinecraft().player;
    if (!granted && player != null) {
      player.sendStatusMessage(new TextComponentTranslation("csm.radio.out_of_range"), true);
    }
  }

  private static boolean wasTalkWarned;
  /** Whether this transmission is still to be answered: once, however often it breaks up. */
  private static boolean permitAsked;

  private static void stopTransmit() {
    if (tx == Tx.VOICE) {
      RadioMic.stop();
    }
    if (sidetone != null) {
      sidetone.keyDown = false;
      sidetone.release();
      sidetone = null;
    }
    KEYER.update(false, System.currentTimeMillis() + 10_000L);
    tx = Tx.NONE;
    CsmTechnology.NETWORK.sendToServer(new RadioVoiceUpPacket(true, new byte[0]));
  }

  /** Whether the microphone failed to open for this transmission. */
  static boolean isMicUnavailable() {
    return RadioMic.isUnavailable();
  }

  private static void tickReceive(Minecraft mc) {
    long now = System.currentTimeMillis();
    // Capture: on each radio, only the strongest transmission is heard.
    Map<String, Heard> strongest = new HashMap<>();
    Iterator<Heard> it = HEARD.values().iterator();
    while (it.hasNext()) {
      Heard heard = it.next();
      if (heard.voice.isEnded() && now - heard.lastMs > 2000L || now - heard.lastMs > 5000L) {
        heard.voice.end();
        it.remove();
        continue;
      }
      if (heard.voice.isEnded()) {
        continue;
      }
      String radio = heard.reception.kind + ":" + heard.reception.entityId + ":"
          + heard.reception.pos.toLong();
      Heard best = strongest.get(radio);
      if (best == null || heard.reception.signal > best.reception.signal) {
        strongest.put(radio, heard);
      }
    }
    for (Heard heard : HEARD.values()) {
      String radio = heard.reception.kind + ":" + heard.reception.entityId + ":"
          + heard.reception.pos.toLong();
      heard.selected = strongest.get(radio) == heard;
      if (heard.reception.kind == RadioReception.STANDING
          && heard.reception.entityId == RadioReception.SPEAKER
          && IntercomClient.isTaken(heard.reception.pos)) {
        // An intercom's speaker (not a desk radio) that a page or an alarm message comes before.
        heard.voice.gain = 0F;
      } else if (heard.selected || heard.voice.isEnded()) {
        updateGain(heard.voice, heard.reception);
      } else {
        heard.voice.gain = 0F;
      }
    }
  }

  // --- broadcast FM --------------------------------------------------------------------------

  /** The key LDEncore knows a carried radio of the local player by. */
  static String ownKey(int slot) {
    return "csm:inv:" + slot;
  }

  private static void tickFm(Minecraft mc, EntityPlayerSP me) {
    if (!RadioFm.isAvailable()) {
      return;
    }
    float master = RadioConfig.getVolume();
    for (RadioCarried.Radio radio : RadioCarried.onRadios(me)) {
      if (radio.tuning.isBroadcast()) {
        RadioFm.tune(ownKey(radio.slot), radio.tuning.getFmTenths(), fmVolume(radio.tuning,
            master), me.posX, me.posY + me.getEyeHeight(), me.posZ, true);
      }
    }
    double hearingSq = RadioReception.HEARING_RANGE * RadioReception.HEARING_RANGE;
    for (EntityPlayer other : mc.world.playerEntities) {
      if (other == me || me.getDistanceSq(other) > hearingSq) {
        continue;
      }
      for (RadioCarried.Radio radio : RadioCarried.heldRadios(other)) {
        if (radio.tuning.isBroadcast()) {
          RadioFm.tune("csm:ent:" + other.getEntityId() + ":" + radio.slot,
              radio.tuning.getFmTenths(), fmVolume(radio.tuning, master), other.posX,
              other.posY + other.getEyeHeight() * 0.7, other.posZ, false);
        }
      }
    }
    for (TileEntityRadio standing : RadioRegistry.standing(mc.world)) {
      BlockPos pos = standing.getPos();
      if (me.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > hearingSq) {
        continue;
      }
      RadioTuning tuning = RadioCarried.standing(mc.world, pos);
      if (tuning != null && tuning.isOn() && tuning.isBroadcast()) {
        RadioFm.tune("csm:blk:" + pos.toLong(), tuning.getFmTenths(), fmVolume(tuning, master),
            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, false);
      }
    }
    RadioFm.endTick();
  }

  private static float fmVolume(RadioTuning tuning, float master) {
    return Math.min(1F, tuning.getSettings().getVolume() / (float) RadioSettings.MAX_VOLUME
        * master);
  }

  // --- the hand key --------------------------------------------------------------------------

  /** Reads the hand key's presses back as letters, for the sender's display. */
  static final class MorseKeyer {

    private final StringBuilder text = new StringBuilder();
    private final StringBuilder letter = new StringBuilder();
    private boolean down;
    private long changedMs;
    private boolean wordPending;

    void reset() {
      text.setLength(0);
      letter.setLength(0);
      down = false;
      changedMs = System.currentTimeMillis();
      wordPending = false;
    }

    void update(boolean keyDown, long nowMs) {
      if (keyDown != down) {
        if (down) {
          letter.append(RadioMorse.classify(nowMs - changedMs));
        } else {
          if (wordPending && text.length() > 0) {
            text.append(' ');
          }
          wordPending = false;
        }
        down = keyDown;
        changedMs = nowMs;
        return;
      }
      if (!down) {
        long gap = nowMs - changedMs;
        if (letter.length() > 0 && gap >= 2L * RadioMorse.UNIT_MS) {
          text.append(RadioMorse.decode(letter.toString()));
          letter.setLength(0);
        }
        if (gap >= 5L * RadioMorse.UNIT_MS && text.length() > 0) {
          wordPending = true;
        }
      }
      if (text.length() > 40) {
        text.delete(0, text.length() - 40);
      }
    }

    String text() {
      return text.toString() + (letter.length() > 0 ? " " + letter : "");
    }

    /** A tick of the transmitted tone: 700 Hz while the key is down, silence otherwise. */
    static byte[] frame(boolean keyDown) {
      short[] samples = new short[RadioVoiceCodec.FRAME_SAMPLES];
      if (keyDown) {
        for (int i = 0; i < samples.length; i++) {
          samples[i] = (short) (Math.sin(2 * Math.PI * RadioMorse.TONE_HZ
              * (tonePhase + i) / RadioVoiceCodec.SAMPLE_RATE) * 12000);
        }
        tonePhase = (tonePhase + samples.length) % RadioVoiceCodec.SAMPLE_RATE;
      }
      return RadioVoiceCodec.encode(samples, samples.length);
    }

    private static int tonePhase;
  }
}

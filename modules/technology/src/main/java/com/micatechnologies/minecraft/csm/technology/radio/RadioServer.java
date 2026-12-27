package com.micatechnologies.minecraft.csm.technology.radio;

import com.micatechnologies.minecraft.csm.codeutils.CsmRadioRepeaters;
import com.micatechnologies.minecraft.csm.technology.CsmTechnology;
import com.micatechnologies.minecraft.csm.technology.intercom.IntercomServer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The radio network, on the server: takes each player's transmission, works out which radios
 * hear it and how well ({@link RadioCoverage}), and sends it on to every player who hears one of
 * those radios, whether it is their own, one a player beside them carries, or one standing
 * nearby.
 *
 * <p>Who hears a transmission is worked out when it starts and again every half second while it
 * lasts, not on every frame. A radio is half duplex: one that is talking hears nothing, and a
 * talker never hears their own transmission back. A transmission is cut at the configured
 * time-out, as a real radio's timer cuts it, and ends by itself if its frames stop coming.</p>
 *
 * <p>Server thread only.</p>
 *
 * @since 2026.12
 */
public final class RadioServer {

  /** How often the audience of a running transmission is worked out again, in ticks. */
  private static final int AUDIENCE_TICKS = 10;
  /** A transmission whose frames stop for this long has ended, in ticks. */
  private static final int SILENT_END_TICKS = 10;
  /** The least time between two typed messages from one player, in ticks. */
  private static final int TEXT_GAP_TICKS = 20;
  /** The most echo tests waiting to play back to one player. */
  private static final int MAX_PLAYBACKS = 3;

  /** One player's transmission in progress. */
  static final class Session {

    final EntityPlayerMP talker;
    final int frequencyHz;
    final int code;
    final String unitId;
    final RadioTuning tuning;
    final long startTick;
    long lastTick;
    /** When the audience was last worked out; at first, long enough ago that it is due. */
    long audienceTick;
    boolean timedOut;
    Map<EntityPlayerMP, RadioReception> audience = new HashMap<>();
    /** What an echo-testing player said, to play back to them when they let go. */
    java.io.ByteArrayOutputStream recording;

    Session(EntityPlayerMP talker, RadioTuning tuning, long tick) {
      this.talker = talker;
      this.tuning = tuning;
      this.frequencyHz = tuning.getFrequencyHz();
      this.code = tuning.getSettings().getPrivacyCode();
      this.unitId = tuning.getSettings().getUnitId();
      this.startTick = tick;
      this.lastTick = tick;
      this.audienceTick = tick - AUDIENCE_TICKS;
    }

    /** Whether to work out again who is listening: at once, and then every half second. */
    boolean isAudienceDue(long tick) {
      return tick - audienceTick >= AUDIENCE_TICKS;
    }
  }

  private static final Map<UUID, Session> SESSIONS = new HashMap<>();
  /** What each player may transmit; it outlives their transmissions. */
  private static final Map<UUID, TalkLimit> LIMITS = new HashMap<>();
  private static final Map<UUID, Long> LAST_TEXT = new HashMap<>();
  /** Players with the echo test on ({@code /csm radio echo}). */
  private static final java.util.Set<UUID> ECHO = new java.util.HashSet<>();
  private static final List<Playback> PLAYBACKS = new ArrayList<>();
  /** The most of a transmission the echo test keeps: 30 seconds. */
  private static final int MAX_ECHO_BYTES = RadioVoiceCodec.SAMPLE_RATE * 30;
  /** How long after letting go the echo plays back, in ticks. */
  private static final int ECHO_DELAY_TICKS = 20;

  /** An echo test playing a transmission back to its talker, a frame a tick. */
  private static final class Playback {

    final EntityPlayerMP player;
    final byte[] data;
    final RadioReception reception;
    final String unitId;
    long startTick;
    int offset;

    Playback(EntityPlayerMP player, byte[] data, RadioReception reception, String unitId,
        long startTick) {
      this.player = player;
      this.data = data;
      this.reception = reception;
      this.unitId = unitId;
      this.startTick = startTick;
    }
  }

  /**
   * Turns a player's echo test on or off: like an amateur "parrot" repeater, everything they
   * transmit is played back to their own radio a second after they let go, and their typed
   * messages come back to them, so they can hear how they sound on the air. A radio that uses
   * repeaters hears it at the signal of the one it reaches best, and nothing where it reaches none.
   *
   * @param player the player
   * @param on     on, off, or null to toggle
   *
   * @return whether it is on now
   */
  static boolean setEcho(EntityPlayerMP player, Boolean on) {
    UUID id = player.getUniqueID();
    boolean now = on != null ? on : !ECHO.contains(id);
    if (now) {
      ECHO.add(id);
    } else {
      ECHO.remove(id);
    }
    return now;
  }
  private static long tick;

  private RadioServer() {
  }

  /**
   * Forgets every transmission, echo and message timer, as the server stops: they hold players
   * and so their worlds, and in single player the next world's server would otherwise keep them
   * until its first tick.
   */
  public static void clearAll() {
    SESSIONS.clear();
    LIMITS.clear();
    PLAYBACKS.clear();
    LAST_TEXT.clear();
    ECHO.clear();
  }

  /** Whether a player has the echo test on. */
  public static boolean isEcho(EntityPlayer player) {
    return ECHO.contains(player.getUniqueID());
  }

  /** Whether a player is transmitting now. */
  static boolean isTransmitting(EntityPlayer player) {
    Session session = SESSIONS.get(player.getUniqueID());
    return session != null && !session.timedOut;
  }

  // --- voice ---------------------------------------------------------------------------------

  static void onVoice(EntityPlayerMP player, RadioVoiceUpPacket packet) {
    UUID id = player.getUniqueID();
    Session session = SESSIONS.get(id);
    RadioCarried.Radio radio = RadioCarried.transmitter(player);
    if (!RadioConfig.isVoiceAllowed() || radio == null) {
      if (session != null) {
        end(session);
      }
      return;
    }
    RadioTuning tuning = radio.tuning;
    if (session != null && (session.frequencyHz != tuning.getFrequencyHz()
        || session.code != tuning.getSettings().getPrivacyCode())) {
      // Turned to another channel while talking: that is a new transmission.
      end(session);
      session = null;
    }
    if (packet.isEnd()) {
      if (session != null) {
        end(session);
      }
      return;
    }
    TalkLimit limit = LIMITS.computeIfAbsent(id, key -> new TalkLimit());
    if (session == null) {
      if (!limit.mayStart(tick)) {
        return;   // a held key goes on sending, so it starts a moment later
      }
      session = new Session(player, tuning, tick);
      if (ECHO.contains(id)) {
        session.recording = new java.io.ByteArrayOutputStream();
      }
      SESSIONS.put(id, session);
      session.audience = audience(player, radio);
      session.audienceTick = tick;
      if (tuning.getModel().hasTalkPermit()) {
        // Whether anything will carry it: a repeater, or a radio in range of this one.
        CsmTechnology.NETWORK.sendTo(new RadioPermitPacket(!session.audience.isEmpty()
            || RadioCoverage.repeaterSignal(ears(player), sites(player.world)) > 0), player);
      }
    }
    session.lastTick = tick;
    if (session.timedOut) {
      return;
    }
    if (tick - session.startTick > RadioConfig.getMaxTransmitTicks()) {
      session.timedOut = true;
      sendEnd(session);
      player.sendStatusMessage(new TextComponentTranslation("csm.radio.timeout"), true);
      return;
    }
    if (!limit.takes(tick, voiceCost(packet.getData()))) {
      return;
    }
    if (session.recording != null && session.recording.size() < MAX_ECHO_BYTES) {
      session.recording.write(packet.getData(), 0, packet.getData().length);
    }
    if (session.isAudienceDue(tick)) {
      session.audience = audience(player, radio);
      session.audienceTick = tick;
    }
    if (packet.getData().length == 0) {
      return;   // the key going down, ahead of any voice
    }
    for (Map.Entry<EntityPlayerMP, RadioReception> e : session.audience.entrySet()) {
      if (e.getKey().connection == null) {
        // Logged out since the audience was worked out (it is refreshed every few ticks).
        continue;
      }
      CsmTechnology.NETWORK.sendTo(new RadioVoiceDownPacket(player.getEntityId(), false,
          e.getValue(), session.unitId, packet.getData()), e.getKey());
    }
  }

  /** What some voice counts against a second's budget: tiny packets cost others a packet too. */
  public static int voiceCost(byte[] data) {
    return Math.max(data.length, RadioVoiceCodec.FRAME_SAMPLES / 2);
  }

  private static void end(Session session) {
    if (!session.timedOut) {
      sendEnd(session);
    }
    UUID id = session.talker.getUniqueID();
    SESSIONS.remove(id);
    LIMITS.computeIfAbsent(id, key -> new TalkLimit()).ended(tick);
    if (session.recording != null && session.recording.size() > 0 && !session.talker.isDead
        && PLAYBACKS.stream().filter(p -> p.player == session.talker).count() < MAX_PLAYBACKS) {
      RadioReception echo = echo(session.talker, session.tuning);
      if (echo != null) {
        PLAYBACKS.add(new Playback(session.talker, session.recording.toByteArray(), echo,
            session.unitId, tick + ECHO_DELAY_TICKS));
      }
    }
  }

  /**
   * How a player's radio hears their own echo: at the signal of the repeater that would carry it
   * here, or in full on a radio that uses none. Null, with the player told why, when they would
   * hear nothing: out of every repeater's range, or too weak for the radio's squelch.
   */
  @Nullable
  private static RadioReception echo(EntityPlayerMP player, RadioTuning tuning) {
    int signal = 100;
    if (tuning.getModel().usesRepeaters()) {
      double carried = RadioCoverage.repeaterSignal(ears(player), sites(player.world));
      signal = (int) Math.ceil(carried * 100);
      if (carried <= 0) {
        player.sendStatusMessage(new TextComponentTranslation("csm.radio.echo_no_repeater"),
            true);
        return null;
      }
      if (carried < tuning.squelchThreshold()) {
        player.sendStatusMessage(new TextComponentTranslation("csm.radio.echo_squelched",
            signal), true);
        return null;
      }
    }
    return new RadioReception(RadioReception.OWN, player.getEntityId(), BlockPos.ORIGIN, signal,
        Math.max(1, tuning.getSettings().getVolume()), "ECHO");
  }

  /** Where a player's radio is, for coverage. */
  private static double[] ears(EntityPlayer player) {
    return new double[]{player.posX, player.posY + player.getEyeHeight(), player.posZ};
  }

  /** A dimension's repeaters, as coverage needs them. */
  static List<RadioCoverage.Site> sites(World world) {
    List<RadioCoverage.Site> sites = new ArrayList<>();
    for (CsmRadioRepeaters.Repeater r : CsmRadioRepeaters.list(world)) {
      sites.add(new RadioCoverage.Site(r.pos.getX() + 0.5, r.pos.getY() + 0.5,
          r.pos.getZ() + 0.5, r.range));
    }
    return sites;
  }

  private static void tickPlaybacks() {
    Iterator<Playback> it = PLAYBACKS.iterator();
    while (it.hasNext()) {
      Playback p = it.next();
      if (tick < p.startTick) {
        continue;
      }
      // Negative: never the stream id of a live talker.
      int stream = -1 - p.player.getEntityId();
      if (p.player.connection == null || p.player.isDead) {
        it.remove();
        continue;
      }
      if (p.offset >= p.data.length) {
        CsmTechnology.NETWORK.sendTo(new RadioVoiceDownPacket(stream, true, p.reception, p.unitId,
            new byte[0]), p.player);
        it.remove();
        continue;
      }
      int length = Math.min(RadioVoiceCodec.FRAME_SAMPLES, p.data.length - p.offset);
      byte[] frame = java.util.Arrays.copyOfRange(p.data, p.offset, p.offset + length);
      p.offset += length;
      CsmTechnology.NETWORK.sendTo(new RadioVoiceDownPacket(stream, false, p.reception, p.unitId,
          frame), p.player);
    }
  }

  private static void sendEnd(Session session) {
    for (Map.Entry<EntityPlayerMP, RadioReception> e : session.audience.entrySet()) {
      if (e.getKey().connection != null) {
        CsmTechnology.NETWORK.sendTo(new RadioVoiceDownPacket(session.talker.getEntityId(), true,
            e.getValue(), session.unitId, new byte[0]), e.getKey());
      }
    }
  }

  // --- typed messages ------------------------------------------------------------------------

  static void onText(EntityPlayerMP player, RadioTextUpPacket packet) {
    if (!RadioConfig.isTextAllowed()) {
      return;
    }
    Long last = LAST_TEXT.get(player.getUniqueID());
    if (last != null && tick - last < TEXT_GAP_TICKS) {
      return;
    }
    String text = clean(packet.getText());
    if (text.isEmpty()) {
      return;
    }
    RadioCarried.Radio radio = RadioCarried.transmitter(player);
    if (radio == null) {
      return;
    }
    LAST_TEXT.put(player.getUniqueID(), tick);
    String unit = radio.tuning.getSettings().getUnitId();
    String from = unit.isEmpty() ? player.getName() : unit;
    for (Map.Entry<EntityPlayerMP, RadioReception> e : audience(player, radio).entrySet()) {
      CsmTechnology.NETWORK.sendTo(new RadioTextDownPacket(player.getEntityId(), e.getValue(),
          from, text, packet.isMorse()), e.getKey());
    }
    if (ECHO.contains(player.getUniqueID())) {
      RadioReception echo = echo(player, radio.tuning);
      if (echo != null) {
        CsmTechnology.NETWORK.sendTo(new RadioTextDownPacket(player.getEntityId(), echo, from,
            text, packet.isMorse()), player);
      }
    }
  }

  /** The message with formatting codes and control characters taken out, and cut to length. */
  static String clean(String raw) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < raw.length() && out.length() < RadioTextUpPacket.MAX_LENGTH; i++) {
      char c = raw.charAt(i);
      if (c == '\u00a7') {
        i++;
        continue;
      }
      if (c >= ' ' && c != 127) {
        out.append(c);
      }
    }
    return out.toString().trim();
  }

  // --- who hears it --------------------------------------------------------------------------

  /** One radio that hears the transmission, and where it is. */
  private static final class Receiver {

    final RadioReception reception;
    final EntityPlayerMP owner;
    final double x;
    final double y;
    final double z;

    Receiver(RadioReception reception, EntityPlayerMP owner, double x, double y, double z) {
      this.reception = reception;
      this.owner = owner;
      this.x = x;
      this.y = y;
      this.z = z;
    }
  }

  /**
   * Every player who hears a transmission, and the radio each one hears it on: their own first,
   * else the nearest within {@link RadioReception#HEARING_RANGE} of them.
   */
  private static Map<EntityPlayerMP, RadioReception> audience(EntityPlayerMP talker,
      RadioCarried.Radio radio) {
    World world = talker.world;
    RadioTuning tx = radio.tuning;
    int frequency = tx.getFrequencyHz();
    int code = tx.getSettings().getPrivacyCode();
    double txRange = RadioConfig.rangeOf(tx.getModel());
    double[] txPos = ears(talker);
    List<RadioCoverage.Site> sites = tx.getModel().usesRepeaters() ? sites(world)
        : java.util.Collections.emptyList();

    List<Receiver> receivers = new ArrayList<>();
    for (EntityPlayer other : world.playerEntities) {
      if (other == talker || !(other instanceof EntityPlayerMP) || isTransmitting(other)) {
        continue;
      }
      double[] rxPos = ears(other);
      RadioReception best = null;
      for (RadioCarried.Radio rx : RadioCarried.onRadios(other)) {
        RadioReception r = hear(rx.tuning, frequency, code, txPos, txRange, rxPos, sites, tx,
            RadioReception.OWN, other.getEntityId(), BlockPos.ORIGIN);
        if (r != null && (best == null || r.signal > best.signal)) {
          best = r;
        }
      }
      if (best != null) {
        receivers.add(new Receiver(best, (EntityPlayerMP) other, rxPos[0], rxPos[1], rxPos[2]));
      }
    }
    for (TileEntityRadio standing : RadioRegistry.standing(world)) {
      BlockPos pos = standing.getPos();
      RadioTuning rx = RadioCarried.standing(world, pos);
      if (rx == null) {
        continue;
      }
      double[] rxPos = {pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5};
      RadioReception r = hear(rx, frequency, code, txPos, txRange, rxPos, sites, tx,
          RadioReception.STANDING, 0, pos);
      if (r != null) {
        receivers.add(new Receiver(r, null, rxPos[0], rxPos[1], rxPos[2]));
      }
    }

    // Intercom zones tuned to the channel: received at the intercom, heard from its speakers.
    Map<EntityPlayerMP, RadioReception> paged = new HashMap<>();
    Map<EntityPlayerMP, Double> pagedSq = new HashMap<>();
    for (IntercomServer.Receiver zone : IntercomServer.radioListeners(world, frequency)) {
      double[] rxPos = {zone.pos.getX() + 0.5, zone.pos.getY() + 0.5, zone.pos.getZ() + 0.5};
      double signal = RadioCoverage.signal(txPos, txRange, rxPos,
          RadioConfig.rangeOf(RadioModel.HARROW_XG100), sites, tx.getModel().usesRepeaters());
      if (signal <= 0) {
        continue;
      }
      for (Map.Entry<EntityPlayerMP, BlockPos> e : zone.listeners.entrySet()) {
        double d = e.getKey().getDistanceSqToCenter(e.getValue());
        Double have = pagedSq.get(e.getKey());
        if (e.getKey() != talker && (have == null || d < have)) {
          pagedSq.put(e.getKey(), d);
          paged.put(e.getKey(), new RadioReception(RadioReception.STANDING, RadioReception.SPEAKER, e.getValue(),
              (int) Math.ceil(signal * 100), zone.volume, zone.label));
        }
      }
    }

    Map<EntityPlayerMP, RadioReception> out = new HashMap<>();
    Map<EntityPlayerMP, Double> nearest = new HashMap<>();
    double hearingSq = RadioReception.HEARING_RANGE * RadioReception.HEARING_RANGE;
    for (Receiver receiver : receivers) {
      if (receiver.owner != null) {
        out.put(receiver.owner, receiver.reception.asOwn());
        nearest.put(receiver.owner, -1.0);
      }
    }
    for (Receiver receiver : receivers) {
      for (EntityPlayer other : world.playerEntities) {
        if (other == talker || other == receiver.owner || !(other instanceof EntityPlayerMP)) {
          continue;
        }
        double d = other.getDistanceSq(receiver.x, receiver.y, receiver.z);
        if (d > hearingSq) {
          continue;
        }
        Double have = nearest.get(other);
        if (have == null || d < have) {
          nearest.put((EntityPlayerMP) other, d);
          out.put((EntityPlayerMP) other, receiver.reception.asBystander());
        }
      }
    }
    for (Map.Entry<EntityPlayerMP, RadioReception> e : paged.entrySet()) {
      // One's own radio wins; otherwise whichever is nearer, a speaker or somebody else's radio.
      Double have = nearest.get(e.getKey());
      if (have == null || pagedSq.get(e.getKey()) < have) {
        out.put(e.getKey(), e.getValue());
      }
    }
    return out;
  }

  /** How one radio hears the transmission, or null when it does not. */
  private static RadioReception hear(RadioTuning rx, int frequency, int code, double[] txPos,
      double txRange, double[] rxPos, List<RadioCoverage.Site> sites, RadioTuning tx, int kind,
      int entityId, BlockPos pos) {
    if (!rx.hears(frequency, code) || rx.getSettings().getVolume() <= 0) {
      return null;
    }
    boolean viaSites = tx.getModel().usesRepeaters() && rx.getModel().usesRepeaters();
    double signal = RadioCoverage.signal(txPos, txRange, rxPos,
        RadioConfig.rangeOf(rx.getModel()), sites, viaSites);
    if (signal <= 0 || signal < rx.squelchThreshold()) {
      return null;
    }
    return new RadioReception(kind, entityId, pos, (int) Math.ceil(signal * 100),
        rx.getSettings().getVolume(), rx.labelFor(frequency));
  }

  // --- housekeeping --------------------------------------------------------------------------

  /** Registered on the Forge event bus from the module's pre-initialisation. */
  public static final class Events {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
        return;
      }
      tick++;
      if (!PLAYBACKS.isEmpty()) {
        tickPlaybacks();
      }
      if (SESSIONS.isEmpty()) {
        return;
      }
      Iterator<Session> it = new ArrayList<>(SESSIONS.values()).iterator();
      while (it.hasNext()) {
        Session session = it.next();
        if (tick - session.lastTick > SILENT_END_TICKS || session.talker.isDead) {
          end(session);
        }
      }
    }

    /** On both sides: a world's standing radios go with it (see {@link RadioRegistry}). */
    @SubscribeEvent
    public void onWorldUnload(net.minecraftforge.event.world.WorldEvent.Unload event) {
      RadioRegistry.clear(event.getWorld());
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
      Session session = SESSIONS.get(event.player.getUniqueID());
      if (session != null) {
        end(session);
      }
      LIMITS.remove(event.player.getUniqueID());
      LAST_TEXT.remove(event.player.getUniqueID());
      ECHO.remove(event.player.getUniqueID());
    }
  }
}

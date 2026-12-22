package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.technology.CsmTechnology;
import com.micatechnologies.minecraft.csm.technology.TechnologySounds;
import com.micatechnologies.minecraft.csm.technology.TileEntitySpeaker;
import com.micatechnologies.minecraft.csm.technology.radio.RadioConfig;
import com.micatechnologies.minecraft.csm.technology.radio.RadioServer;
import com.micatechnologies.minecraft.csm.technology.radio.RadioVoiceCodec;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.SPacketSoundEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The intercoms, on the server: carries pages to whoever is under a speaker of the zones paged,
 * and tells each client which zones near it are playing broadcast FM.
 *
 * <p><b>A page</b> is one person's voice, or one typed announcement, on some of an intercom's
 * zones. Every listener is told when it starts, which holds those zones' programmes on their
 * client, and when it ends; who is listening is worked out again every half second, so people
 * may walk in and out of it. One zone carries one page at a time. A page is cut at the radios'
 * time-out, and ends by itself if its frames stop coming.</p>
 *
 * <p><b>Programmes.</b> Every half second each player is sent the FM zones they are under, when
 * that has changed. The sound is the client's business (LDEncore's). A zone on a two-way channel
 * is a receiver at the intercom, which {@link RadioServer} asks {@link #radioListeners} about.</p>
 *
 * <p>Costs nothing in a dimension with no intercoms. Links are read only where their chunks are
 * loaded, and never load one. Server thread only.</p>
 *
 * @since 2026.12
 */
public final class IntercomServer {

  /** How far a speaker carries, in blocks. */
  public static final double SPEAKER_RANGE = 16.0;
  /** The most speakers one listener is told of: the nearest ones. */
  static final int MAX_HEARD = 16;
  /** From the chime to the words, in ticks. */
  static final int CHIME_TICKS = 32;

  private static final int WORK_TICKS = 10;
  private static final int PRUNE_TICKS = 200;
  /** Checks in a row that must find no speaker before a link is dropped: three minutes. */
  private static final int PRUNE_CHECKS = 18;
  /** Frames missing for this long end a voice page; the talker is told. */
  private static final int SILENT_END_TICKS = 60;
  /** The same before the first one, after the chime: some microphones are slow to open. */
  private static final int FIRST_FRAME_TICKS = 160;
  /** The least time between two voice pages from one player. */
  private static final int VOICE_GAP_TICKS = 10;
  /** How often a listener is told again of a page they still hear. */
  private static final int KEEP_TICKS = 400;
  private static final int TEXT_GAP_TICKS = 40;
  private static final int ECHO_DELAY_TICKS = 20;
  private static final int MAX_ECHO_BYTES = RadioVoiceCodec.SAMPLE_RATE * 30;
  private static final int MAX_BYTES_PER_SECOND = RadioVoiceCodec.SAMPLE_RATE * 2;

  private enum Kind { VOICE, TEXT, ECHO }

  /** A page in progress. */
  private static final class Page {

    final int id;
    final Kind kind;
    final World world;
    final IntercomData data;
    final int mask;
    final EntityPlayerMP by;
    final long startTick;
    long lastTick;
    /** Everyone told of it, and the speakers they were last told they hear it from. */
    final Map<EntityPlayerMP, List<BlockPos>> audience = new HashMap<>();
    String text = "";
    boolean spoken;
    boolean framed;
    long endTick = Long.MAX_VALUE;
    long budgetSecond;
    int budgetBytes;
    ByteArrayOutputStream recording;
    byte[] playback;
    int offset;

    Page(Kind kind, IntercomData data, int mask, EntityPlayerMP by) {
      this.id = ++lastId;
      this.kind = kind;
      this.world = by.world;
      this.data = data;
      this.mask = mask;
      this.by = by;
      this.startTick = tick;
      this.lastTick = tick;
    }
  }

  private static final List<Page> PAGES = new ArrayList<>();
  private static final Map<UUID, Long> LAST_TEXT = new HashMap<>();
  private static final Map<UUID, Long> LAST_VOICE = new HashMap<>();
  /** The FM zones each player was last told of. */
  private static final Map<UUID, List<IntercomProgramPacket.Entry>> TOLD = new HashMap<>();
  private static int lastId;
  private static long tick;

  private IntercomServer() {
  }

  /** Forgets everything as the server stops: pages hold players, and so their worlds. */
  public static void clearAll() {
    PAGES.clear();
    LAST_TEXT.clear();
    LAST_VOICE.clear();
    TOLD.clear();
  }

  // --- requests ------------------------------------------------------------------------------

  /** The intercom a player may use where a packet says, or null. */
  @Nullable
  private static TileEntityIntercom usable(EntityPlayerMP player, BlockPos pos) {
    if (!CsmPacketUtils.canPlayerReach(player, pos)) {
      return null;
    }
    TileEntity te = player.world.getTileEntity(pos);
    if (!(te instanceof TileEntityIntercom)) {
      return null;
    }
    TileEntityIntercom intercom = (TileEntityIntercom) te;
    return intercom.getData().mayUse(player.getUniqueID(), player.canUseCommand(2, ""))
        ? intercom : null;
  }

  static void onSettings(EntityPlayerMP player, BlockPos pos, IntercomSettings settings) {
    TileEntityIntercom intercom = usable(player, pos);
    if (intercom == null) {
      return;
    }
    IntercomData data = intercom.getData();
    if (settings.isLocked() != data.getSettings().isLocked()) {
      if (data.getOwner() == null) {
        data.setOwner(player.getUniqueID(), player.getName());
      } else if (!player.getUniqueID().equals(data.getOwner())
          && !player.canUseCommand(2, "")) {
        // Only its owner or an operator locks it; the rest of what was sent still stands.
        settings = settings.withLocked(data.getSettings().isLocked());
      }
    }
    data.setSettings(settings);
    intercom.changed();
  }

  static void onTalk(EntityPlayerMP player, IntercomTalkPacket packet) {
    Page page = pageBy(player, Kind.VOICE);
    if (packet.getAction() == IntercomTalkPacket.END) {
      if (page != null) {
        end(page);
      }
      return;
    }
    if (packet.getAction() == IntercomTalkPacket.START) {
      if (page != null) {
        end(page);
      }
      if (!RadioConfig.isVoiceAllowed()) {
        refuse(player, "csm.intercom.voice_off");
        return;
      }
      Long last = LAST_VOICE.get(player.getUniqueID());
      if (last != null && tick - last < VOICE_GAP_TICKS) {
        refuse(player, "csm.intercom.busy");
        return;
      }
      LAST_VOICE.put(player.getUniqueID(), tick);
      page = begin(player, packet.getPos(), packet.getMask(), Kind.VOICE);
      if (page != null && RadioServer.isEcho(player)) {
        page.recording = new ByteArrayOutputStream();
      }
      return;
    }
    if (page == null) {
      return;
    }
    if (packet.getAction() == IntercomTalkPacket.DATA) {
      voice(page, packet.getData());
    }
  }

  static void onText(EntityPlayerMP player, IntercomTalkPacket packet) {
    if (!RadioConfig.isTextAllowed()) {
      refuse(player, "csm.intercom.text_off");
      return;
    }
    String text = IntercomSettings.clean(packet.getText(), IntercomSettings.MAX_PAGE);
    Long last = LAST_TEXT.get(player.getUniqueID());
    if (text.isEmpty() || last != null && tick - last < TEXT_GAP_TICKS) {
      return;
    }
    Page page = begin(player, packet.getPos(), packet.getMask(), Kind.TEXT);
    if (page != null) {
      LAST_TEXT.put(player.getUniqueID(), tick);
      page.text = text;
    }
  }

  /** Starts a page, or tells the player why not. */
  @Nullable
  private static Page begin(EntityPlayerMP player, BlockPos pos, int mask, Kind kind) {
    TileEntityIntercom intercom = usable(player, pos);
    if (intercom == null) {
      return null;
    }
    IntercomData data = intercom.getData();
    if (data.countInAll(mask) == 0) {
      refuse(player, "csm.intercom.no_speakers");
      return null;
    }
    if (isPaging(player.world, pos, mask)) {
      refuse(player, "csm.intercom.busy");
      return null;
    }
    Page page = new Page(kind, data, mask, player);
    PAGES.add(page);
    refreshAudience(page);
    if (data.getSettings().isChime() && TechnologySounds.SCHOOL_CHIME.getSoundEvent() != null) {
      for (Map.Entry<EntityPlayerMP, List<BlockPos>> e : page.audience.entrySet()) {
        if (!e.getValue().isEmpty()) {
          BlockPos at = e.getValue().get(0);
          e.getKey().connection.sendPacket(new SPacketSoundEffect(
              TechnologySounds.SCHOOL_CHIME.getSoundEvent(), SoundCategory.VOICE,
              at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
              (float) (SPEAKER_RANGE / 16.0), 1.0F));
        }
      }
    }
    return page;
  }

  private static void refuse(EntityPlayerMP player, String key) {
    CsmTechnology.NETWORK.sendTo(IntercomPagePacket.refused(key), player);
  }

  @Nullable
  private static Page pageBy(EntityPlayerMP player, Kind kind) {
    for (Page page : PAGES) {
      if (page.kind == kind && page.by == player) {
        return page;
      }
    }
    return null;
  }

  /** Whether any of an intercom's zones is carrying a page. */
  private static boolean isPaging(World world, BlockPos pos, int mask) {
    for (Page page : PAGES) {
      if (page.world == world && (page.mask & mask) != 0 && page.data.getPos().equals(pos)) {
        return true;
      }
    }
    return false;
  }

  // --- a page's life -------------------------------------------------------------------------

  private static void voice(Page page, byte[] data) {
    if (data.length == 0) {
      return;
    }
    page.lastTick = tick;
    page.framed = true;
    long second = tick / 20;
    if (second != page.budgetSecond) {
      page.budgetSecond = second;
      page.budgetBytes = 0;
    }
    page.budgetBytes += RadioServer.voiceCost(data);
    if (page.budgetBytes > MAX_BYTES_PER_SECOND) {
      return;
    }
    if (page.recording != null && page.recording.size() < MAX_ECHO_BYTES) {
      page.recording.write(data, 0, data.length);
    }
    sendVoice(page, data);
  }

  /** To everyone listening; the person talking hears themselves only in an echo test. */
  private static void sendVoice(Page page, byte[] data) {
    IntercomVoicePacket packet = new IntercomVoicePacket(page.id, data);
    for (Map.Entry<EntityPlayerMP, List<BlockPos>> e : page.audience.entrySet()) {
      EntityPlayerMP player = e.getKey();
      if (player.connection != null && !e.getValue().isEmpty()
          && (player != page.by || page.kind == Kind.ECHO)) {
        CsmTechnology.NETWORK.sendTo(packet, player);
      }
    }
  }

  /**
   * Tells whoever has come under the zones' speakers, or moved to others, what they hear. One who
   * walks in halfway through a typed page loses the music until it ends, and gets no words.
   */
  private static void refreshAudience(Page page) {
    for (EntityPlayer p : page.world.playerEntities) {
      if (!(p instanceof EntityPlayerMP) || page.kind == Kind.ECHO && p != page.by) {
        continue;
      }
      EntityPlayerMP player = (EntityPlayerMP) p;
      List<BlockPos> now = heard(page.world, page.data, page.mask, player);
      List<BlockPos> before = page.audience.get(player);
      boolean again = !now.isEmpty() && tick > page.startTick
          && (tick - page.startTick) % KEEP_TICKS == 0;
      if (!again && (before == null ? now.isEmpty() : before.equals(now))) {
        continue;
      }
      page.audience.put(player, now);
      CsmTechnology.NETWORK.sendTo(IntercomPagePacket.heard(page.id, page.data.getPos(),
          page.mask, now), player);
    }
    for (Iterator<EntityPlayerMP> it = page.audience.keySet().iterator(); it.hasNext(); ) {
      EntityPlayerMP p = it.next();
      if (p.connection == null || p.isDead || p.world != page.world) {
        // Somebody who died comes back as another entity, which may never hear the end of it.
        it.remove();
        if (p.connection != null) {
          CsmTechnology.NETWORK.sendTo(IntercomPagePacket.end(page.id), p);
        }
      }
    }
  }

  /** The loaded speakers of some zones that a player is under, nearest first. */
  private static List<BlockPos> heard(World world, IntercomData data, int mask,
      EntityPlayerMP player) {
    double reach = IntercomData.MAX_LINK_DISTANCE + SPEAKER_RANGE + 1;
    if (IntercomData.distanceSq(data.getPos(), player.posX, player.posY, player.posZ)
        > reach * reach) {
      return Collections.emptyList();
    }
    List<BlockPos> near = data.heardFrom(mask, player.posX, player.posY + player.getEyeHeight(),
        player.posZ, SPEAKER_RANGE, MAX_HEARD);
    near.removeIf(p -> !world.isBlockLoaded(p)
        || !(world.getTileEntity(p) instanceof TileEntitySpeaker));
    return near;
  }

  private static void end(Page page) {
    PAGES.remove(page);
    IntercomPagePacket packet = IntercomPagePacket.end(page.id);
    for (EntityPlayerMP player : page.audience.keySet()) {
      if (player.connection != null) {
        CsmTechnology.NETWORK.sendTo(packet, player);
      }
    }
    if (page.recording != null && page.recording.size() > 0 && page.by.connection != null) {
      Page echo = new Page(Kind.ECHO, page.data, page.mask, page.by);
      echo.playback = page.recording.toByteArray();
      PAGES.add(echo);
      refreshAudience(echo);
    }
  }

  private static void tickPage(Page page) {
    if (page.by.connection == null || page.by.isDead && page.kind != Kind.TEXT) {
      end(page);
      return;
    }
    if ((tick - page.startTick) % WORK_TICKS == 0) {
      refreshAudience(page);
    }
    int words = page.data.getSettings().isChime() ? CHIME_TICKS : 2;
    switch (page.kind) {
      case VOICE:
        if (tick - page.startTick > RadioConfig.getMaxTransmitTicks() + words) {
          refuse(page.by, "csm.intercom.timeout");
          end(page);
        } else if (tick - page.lastTick > (page.framed ? SILENT_END_TICKS
            : FIRST_FRAME_TICKS) || page.by.world != page.world) {
          refuse(page.by, "csm.intercom.lost");
          end(page);
        }
        break;
      case TEXT:
        if (!page.spoken && tick - page.startTick >= words) {
          page.spoken = true;
          page.endTick = tick + speakingTicks(page.text);
          IntercomPagePacket packet = IntercomPagePacket.text(page.id, page.text,
              page.data.getSettings().getVoice());
          for (Map.Entry<EntityPlayerMP, List<BlockPos>> e : page.audience.entrySet()) {
            if (e.getKey().connection != null && !e.getValue().isEmpty()) {
              CsmTechnology.NETWORK.sendTo(packet, e.getKey());
            }
          }
        } else if (tick >= page.endTick) {
          end(page);
        }
        break;
      default:
        if (tick - page.startTick < ECHO_DELAY_TICKS) {
          break;
        }
        if (page.offset >= page.playback.length) {
          end(page);
          break;
        }
        int to = Math.min(page.playback.length, page.offset + RadioVoiceCodec.FRAME_SAMPLES);
        sendVoice(page, Arrays.copyOfRange(page.playback, page.offset, to));
        page.offset = to;
        break;
    }
  }

  /** About how long some text takes to say, in ticks. */
  static int speakingTicks(String text) {
    return 30 + text.length() * 20 / 13;
  }

  // --- programmes ----------------------------------------------------------------------------

  /** A zone's receiver that hears a two-way transmission. */
  public static final class Receiver {

    public final BlockPos pos;
    public final int volume;
    public final String label;
    /** Each player under one of its speakers, and the nearest of them. */
    public final Map<EntityPlayerMP, BlockPos> listeners;

    Receiver(BlockPos pos, int volume, String label, Map<EntityPlayerMP, BlockPos> listeners) {
      this.pos = pos;
      this.volume = volume;
      this.label = label;
      this.listeners = listeners;
    }
  }

  /**
   * The zones tuned to a two-way frequency with someone under their speakers.
   *
   * @param world       the world
   * @param frequencyHz the frequency being transmitted on, in hertz
   *
   * @return the receivers, whose signal the caller works out at the intercom
   */
  public static List<Receiver> radioListeners(World world, int frequencyHz) {
    IntercomNetwork network = IntercomNetwork.of(world);
    if (network.isEmpty()) {
      return Collections.emptyList();
    }
    List<Receiver> out = new ArrayList<>();
    for (IntercomData data : network.all()) {
      for (int i = 0; i < IntercomSettings.ZONES; i++) {
        IntercomZone zone = data.getSettings().zone(i);
        if (zone.getSource() != IntercomZone.Source.RADIO || zone.getRadioHz() != frequencyHz
            || zone.getVolume() <= 0) {
          continue;
        }
        Map<EntityPlayerMP, BlockPos> listeners = new HashMap<>();
        for (EntityPlayer p : world.playerEntities) {
          if (p instanceof EntityPlayerMP) {
            List<BlockPos> near = heard(world, data, 1 << i, (EntityPlayerMP) p);
            if (!near.isEmpty()) {
              listeners.put((EntityPlayerMP) p, near.get(0));
            }
          }
        }
        if (!listeners.isEmpty()) {
          out.add(new Receiver(data.getPos(), zone.getVolume(), zone.radioLabel(), listeners));
        }
      }
    }
    return out;
  }

  private static void tellProgrammes(WorldServer world) {
    IntercomNetwork network = IntercomNetwork.of(world);
    if (network.isEmpty() && TOLD.isEmpty()) {
      return;
    }
    if (tick % PRUNE_TICKS == 0) {
      network.prune(world);
      for (IntercomData data : new ArrayList<>(network.all())) {
        pruneLinks(world, data);
      }
    }
    for (EntityPlayer p : world.playerEntities) {
      if (!(p instanceof EntityPlayerMP) || ((EntityPlayerMP) p).connection == null) {
        continue;
      }
      EntityPlayerMP player = (EntityPlayerMP) p;
      List<IntercomProgramPacket.Entry> now = new ArrayList<>();
      for (IntercomData data : network.all()) {
        for (int i = 0; i < IntercomSettings.ZONES
            && now.size() < IntercomProgramPacket.MAX_ENTRIES; i++) {
          IntercomZone zone = data.getSettings().zone(i);
          if (zone.getSource() != IntercomZone.Source.FM || zone.getVolume() <= 0) {
            continue;
          }
          List<BlockPos> near = heard(world, data, 1 << i, player);
          if (!near.isEmpty()) {
            now.add(new IntercomProgramPacket.Entry(data.getPos(), i, zone.getFmTenths(),
                zone.getVolume(), near));
          }
        }
      }
      List<IntercomProgramPacket.Entry> before = TOLD.get(player.getUniqueID());
      if (before == null ? now.isEmpty() : before.equals(now)) {
        continue;
      }
      if (now.isEmpty()) {
        TOLD.remove(player.getUniqueID());
      } else {
        TOLD.put(player.getUniqueID(), now);
      }
      CsmTechnology.NETWORK.sendTo(new IntercomProgramPacket(now), player);
    }
  }

  /**
   * Unlinks positions whose loaded chunk has held no speaker for some minutes. A speaker may be
   * missing for a moment: while a building is being pasted, or one block swapped for another.
   */
  private static void pruneLinks(World world, IntercomData data) {
    List<BlockPos> stale = new ArrayList<>();
    for (BlockPos p : data.getLinks().keySet()) {
      if (world.isBlockLoaded(p) && data.missing(p,
          !(world.getTileEntity(p) instanceof TileEntitySpeaker)) >= PRUNE_CHECKS) {
        stale.add(p);
      }
    }
    if (stale.isEmpty()) {
      return;
    }
    for (BlockPos p : stale) {
      data.unlink(p);
    }
    TileEntityIntercom.changed(world, data);
  }

  // --- the tick ------------------------------------------------------------------------------

  /** Registered on the Forge event bus from the module's pre-initialisation. */
  public static final class Events {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
        return;
      }
      tick++;
      if (!PAGES.isEmpty()) {
        for (Page page : new ArrayList<>(PAGES)) {
          tickPage(page);
        }
      }
      if (tick % WORK_TICKS == 0) {
        for (WorldServer world : FMLCommonHandler.instance().getMinecraftServerInstance()
            .worlds) {
          if (!world.playerEntities.isEmpty()) {
            tellProgrammes(world);
          }
        }
      }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
      forget(event.player);
      LAST_TEXT.remove(event.player.getUniqueID());
      LAST_VOICE.remove(event.player.getUniqueID());
    }

    /** A new player entity, or another world: nothing they were told of holds there. */
    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
      forget(event.player);
      CsmTechnology.NETWORK.sendTo(new IntercomProgramPacket(Collections.emptyList()),
          (EntityPlayerMP) event.player);
    }

    private static void forget(EntityPlayer player) {
      TOLD.remove(player.getUniqueID());
      for (Iterator<Page> it = new ArrayList<>(PAGES).iterator(); it.hasNext(); ) {
        Page page = it.next();
        if (page.by == player && page.kind != Kind.TEXT) {
          page.recording = null;
          end(page);
        } else if (page.audience.remove(player) != null) {
          CsmTechnology.NETWORK.sendTo(IntercomPagePacket.end(page.id), (EntityPlayerMP) player);
        }
      }
    }
  }
}

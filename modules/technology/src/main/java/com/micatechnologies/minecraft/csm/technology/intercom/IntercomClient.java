package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmTts;
import com.micatechnologies.minecraft.csm.codeutils.CsmVoiceAlarms;
import com.micatechnologies.minecraft.csm.technology.TechnologySounds;
import com.micatechnologies.minecraft.csm.technology.radio.RadioAudioOut;
import com.micatechnologies.minecraft.csm.technology.radio.RadioClient;
import com.micatechnologies.minecraft.csm.technology.radio.RadioConfig;
import com.micatechnologies.minecraft.csm.technology.radio.RadioFm;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The intercom speakers on the client: plays the pages the server says this player hears, and
 * hands LDEncore the zones playing broadcast FM. While a page is on, its zones' programmes are
 * held silent, and a typed page holds them until its last word has been spoken here.
 *
 * <p>A page plays once, from the nearest of its speakers, as loud as the distance to it allows
 * and panned to its side; the server names the speakers, so none of this needs their chunks or
 * the intercom's to be loaded here.</p>
 *
 * <p>An alarm's voice message comes before all of it: where one is heard, pages, music and radio
 * channels alike are silent ({@link CsmVoiceAlarms}).</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public final class IntercomClient {

  /** A page with no news for this long is over, whatever the server meant to say. */
  private static final long LOST_MS = 90_000L;

  /** A page being heard. */
  private static final class Heard {

    BlockPos intercom = BlockPos.ORIGIN;
    int mask;
    List<BlockPos> speakers = Collections.emptyList();
    RadioAudioOut.StreamVoice voice;
    long lastMs = System.currentTimeMillis();
    boolean ended;
    /** While a typed page is being read: when to give up waiting to hear it has finished. */
    volatile long speakingUntilMs;
    /** How loud its nearest speaker is here; read by the speech thread. */
    volatile float gain;
  }

  private static final Map<Integer, Heard> PAGES = new HashMap<>();
  private static List<IntercomProgramPacket.Entry> programmes = Collections.emptyList();
  /** Whether an alarm's voice message is heard where the player is. */
  private static boolean alarm;

  private IntercomClient() {
  }

  /** On leaving a world. */
  public static void reset() {
    for (Heard page : PAGES.values()) {
      page.gain = 0F;
    }
    PAGES.clear();
    alarm = false;
    programmes = Collections.emptyList();
  }

  // --- packets in ----------------------------------------------------------------------------

  static void onProgrammes(List<IntercomProgramPacket.Entry> now) {
    programmes = now;
  }

  static void onPage(IntercomPagePacket packet) {
    if (packet.action == IntercomPagePacket.REFUSED) {
      String why = I18n.format(packet.text);
      Minecraft mc = Minecraft.getMinecraft();
      if (mc.currentScreen instanceof IntercomGui) {
        ((IntercomGui) mc.currentScreen).refused(why);
      } else if (mc.ingameGUI != null) {
        mc.ingameGUI.setOverlayMessage(why, false);
      }
      return;
    }
    if (packet.action == IntercomPagePacket.HEARD) {
      Heard page = PAGES.computeIfAbsent(packet.page, id -> new Heard());
      page.intercom = packet.intercom;
      page.mask = packet.mask;
      page.speakers = packet.speakers;
      page.lastMs = System.currentTimeMillis();
      return;
    }
    Heard page = PAGES.get(packet.page);
    if (page == null) {
      return;
    }
    if (packet.action == IntercomPagePacket.END) {
      page.ended = true;
      if (page.voice != null) {
        page.voice.end();
      }
    } else if (packet.action == IntercomPagePacket.CHIME) {
      Minecraft mc = Minecraft.getMinecraft();
      if (!alarm && mc.world != null && !page.speakers.isEmpty()
          && TechnologySounds.SCHOOL_CHIME.getSoundEvent() != null) {
        BlockPos at = page.speakers.get(0);
        mc.world.playSound(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5,
            TechnologySounds.SCHOOL_CHIME.getSoundEvent(), SoundCategory.VOICE,
            (float) (IntercomServer.SPEAKER_RANGE / 16.0), 1.0F, false);
      }
    } else if (packet.action == IntercomPagePacket.TEXT) {
      place(page);
      long now = System.currentTimeMillis();
      long estimate = IntercomServer.speakingTicks(packet.text) * 50L;
      String voice = packet.voice.isEmpty() ? CsmTts.getDefaultVoice() : packet.voice;
      page.speakingUntilMs = now + LOST_MS;
      if (!CsmTts.say(packet.text, voice, () -> page.gain, () -> page.speakingUntilMs = 0L)) {
        // The system narrator never says when it is done.
        page.speakingUntilMs = now + estimate;
      }
    }
  }

  static void onVoice(int id, byte[] data) {
    Heard page = PAGES.get(id);
    if (page == null || page.ended) {
      return;
    }
    if (page.voice == null || page.voice.isEnded()) {
      page.voice = RadioAudioOut.StreamVoice.wired();
      RadioAudioOut.play(page.voice);
    }
    page.lastMs = System.currentTimeMillis();
    page.voice.offer(data);
    place(page);
  }

  // --- the tick ------------------------------------------------------------------------------

  /** Once a client tick, before the FM bridge's own end of tick. */
  public static void tick(EntityPlayerSP me) {
    alarm = CsmVoiceAlarms.isHeardAt(me.posX, me.posY, me.posZ);
    long now = System.currentTimeMillis();
    for (Iterator<Heard> it = PAGES.values().iterator(); it.hasNext(); ) {
      Heard page = it.next();
      if (page.ended && now >= page.speakingUntilMs || now - page.lastMs > LOST_MS) {
        if (page.voice != null) {
          page.voice.end();
        }
        it.remove();
      } else {
        place(page);
      }
    }
    if (!RadioFm.isAvailable()) {
      return;
    }
    Minecraft mc = Minecraft.getMinecraft();
    if (mc.currentScreen instanceof IntercomGui) {
      // The screen names what each zone is receiving, whether or not its speakers are near.
      IntercomData data = ((IntercomGui) mc.currentScreen).getData();
      for (int i = 0; i < IntercomSettings.ZONES; i++) {
        IntercomZone zone = data.getSettings().zone(i);
        if (zone.getSource() == IntercomZone.Source.FM && !isProgramme(data.getPos(), i)) {
          // Received, silently, only to be named.
          tune(data.getPos(), i, zone.getFmTenths(), 0,
              Collections.singletonList(data.getPos()));
        }
      }
    }
    for (IntercomProgramPacket.Entry e : programmes) {
      tune(e.intercom, e.zone, e.fmTenths, e.volume, e.speakers);
    }
  }

  /** Whether a zone is one of those the server says are heard here. */
  private static boolean isProgramme(BlockPos intercom, int zone) {
    for (IntercomProgramPacket.Entry e : programmes) {
      if (e.zone == zone && e.intercom.equals(intercom)) {
        return true;
      }
    }
    return false;
  }

  private static void tune(BlockPos intercom, int zone, int tenths, int volume,
      List<BlockPos> speakers) {
    RadioFm.tuneSpeakers(key(intercom, zone), tenths, alarm || isHeld(intercom, zone) ? 0F
            : Math.min(1F, volume / (float) IntercomZone.MAX_VOLUME * RadioConfig.getVolume()),
        intercom, speakers, (float) IntercomServer.SPEAKER_RANGE);
  }

  /** The key LDEncore knows a zone by. */
  static String key(BlockPos intercom, int zone) {
    return "csm:pa:" + intercom.toLong() + ":" + zone;
  }

  /** Whether a zone's programme is held for a page. */
  private static boolean isHeld(BlockPos intercom, int zone) {
    for (Heard page : PAGES.values()) {
      if ((page.mask & 1 << zone) != 0 && page.intercom.equals(intercom)) {
        return true;
      }
    }
    return false;
  }

  /** Whether an alarm's voice message is silencing the intercoms here. */
  static boolean isAlarm() {
    return alarm;
  }

  /**
   * Whether a speaker is wanted for something a two-way channel playing on it gives way to: a
   * page, or an alarm's voice message.
   */
  public static boolean isTaken(BlockPos speaker) {
    if (alarm) {
      return true;
    }
    for (Heard page : PAGES.values()) {
      if (page.speakers.contains(speaker)) {
        return true;
      }
    }
    return false;
  }

  /** Sets how loud a page is here, and from which side, by the nearest of its speakers. */
  private static void place(Heard page) {
    EntityPlayerSP me = Minecraft.getMinecraft().player;
    BlockPos best = null;
    double bestSq = Double.MAX_VALUE;
    if (me != null && !alarm) {
      for (BlockPos p : page.speakers) {
        double d = IntercomData.distanceSq(p, me.posX, me.posY + me.getEyeHeight(), me.posZ);
        if (d < bestSq) {
          best = p;
          bestSq = d;
        }
      }
    }
    if (best == null) {
      page.gain = 0F;
      if (page.voice != null) {
        page.voice.setPlace(0F, 0F);
      }
      return;
    }
    double near = 1 - Math.sqrt(bestSq) / IntercomServer.SPEAKER_RANGE;
    // Loud enough to follow anywhere under the speaker, and gone at the edge of its reach.
    page.gain = (float) Math.min(1.0, Math.max(0.0, near) * 1.6);
    if (page.voice != null) {
      page.voice.setPlace(RadioClient.masterGain() * page.gain,
          RadioClient.panTo(me, best.getX() + 0.5, best.getZ() + 0.5));
    }
  }
}

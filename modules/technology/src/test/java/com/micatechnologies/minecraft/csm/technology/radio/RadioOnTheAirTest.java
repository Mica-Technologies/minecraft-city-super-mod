package com.micatechnologies.minecraft.csm.technology.radio;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** What the radios do on the air: tuning, bands, coverage, the voice codec, Morse and packets. */
class RadioOnTheAirTest {

  private static RadioSettings on(int channel) {
    return RadioSettings.DEFAULT.withOn(true).withChannel(channel);
  }

  // --- tuning --------------------------------------------------------------------------------

  @Test
  void makesMatchOnFrequencyNotOnPresetName() {
    // The BF-5's first memory is the consumer radio's channel 1.
    RadioTuning bf5 = new RadioTuning(RadioModel.BOWFENG_BF5, on(0));
    RadioTuning em = new RadioTuning(RadioModel.MICAROLLA_EM1000, on(0));
    assertTrue(em.hears(bf5.getFrequencyHz(), 0));
    assertTrue(bf5.hears(em.getFrequencyHz(), 0));
    // The two public-safety makes share their talkgroups.
    RadioTuning xg = new RadioTuning(RadioModel.HARROW_XG100, on(4));
    RadioTuning apex = new RadioTuning(RadioModel.MICAROLLA_APEX8000, on(4));
    assertTrue(apex.hears(xg.getFrequencyHz(), 0));
    assertEquals("FIRE", apex.getLabel());
    assertFalse(apex.hears(new RadioTuning(RadioModel.HARROW_XG100, on(5)).getFrequencyHz(), 0));
  }

  @Test
  void privacyCodesOpenOnlyTheirOwnCode() {
    RadioTuning coded = new RadioTuning(RadioModel.MICAROLLA_EM1000, on(0).withPrivacyCode(7));
    RadioTuning open = new RadioTuning(RadioModel.MICAROLLA_EM1000, on(0));
    int f = open.getFrequencyHz();
    assertTrue(coded.hears(f, 7));
    assertFalse(coded.hears(f, 0));
    assertFalse(coded.hears(f, 8));
    assertTrue(open.hears(f, 7), "a radio with no code hears every code");
  }

  @Test
  void aRadioThatIsOffHearsNothingAndCannotTalk() {
    RadioTuning off = new RadioTuning(RadioModel.MICAROLLA_EM1000, RadioSettings.DEFAULT);
    assertFalse(off.hears(off.getFrequencyHz(), 0));
    assertFalse(off.canTransmit());
  }

  @Test
  void scanHearsEveryPreset() {
    RadioTuning scanning = new RadioTuning(RadioModel.HARROW_XG100, on(0).withScan(true));
    int ems = RadioModel.HARROW_XG100.getChannels().get(6).getFrequencyHz();
    assertTrue(scanning.hears(ems, 0));
    assertEquals("EMS", scanning.labelFor(ems));
    assertFalse(new RadioTuning(RadioModel.HARROW_XG100, on(0)).hears(ems, 0));
  }

  @Test
  void weatherAndBroadcastAreReceiveOnly() {
    RadioTuning weather = new RadioTuning(RadioModel.BOWFENG_BF5, on(10));
    assertFalse(weather.canTransmit());
    RadioTuning fm = new RadioTuning(RadioModel.BOWFENG_BF5,
        on(0).withVfo(true).withFrequencyHz(101_100_000));
    assertTrue(fm.isBroadcast());
    assertFalse(fm.canTransmit());
    assertEquals(1011, fm.getFmTenths());
    assertEquals("FM 101.1", fm.getLabel());
    assertFalse(fm.hears(101_100_000, 0), "broadcast is LDEncore's, not a talk channel");
    RadioTuning simplex = new RadioTuning(RadioModel.BOWFENG_BF5,
        on(0).withVfo(true).withFrequencyHz(146_520_000));
    assertTrue(simplex.canTransmit());
    assertFalse(simplex.isBroadcast());
  }

  @Test
  void onlyTheProgrammableMakesHaveAVfo() {
    assertTrue(RadioModel.BOWFENG_BF5.hasVfo());
    assertTrue(RadioModel.HARROW_XG100.hasVfo());
    assertFalse(RadioModel.MICAROLLA_EM1000.hasVfo());
    assertFalse(RadioModel.MICAROLLA_APEX8000.hasVfo());
    for (RadioModel model : RadioModel.values()) {
      if (model.hasVfo()) {
        assertTrue(model.getBands().get(0).isBroadcast(), model.name());
        RadioBand home = model.bandOf(model.getDefaultVfoHz());
        assertTrue(home != null && home.isTransmit(), model.name());
      }
    }
    assertFalse(RadioModel.MICAROLLA_EM1000.usesRepeaters(), "consumer radios talk direct");
  }

  @Test
  void theFmDialSitsOnOddTenths() {
    RadioBand fm = RadioBand.BROADCAST_FM;
    assertEquals(101_100_000, fm.snap(101_150_000));
    assertEquals(101_100_000, fm.snap(101_000_001));
    assertEquals(87_900_000, fm.snap(80_000_000));
    assertEquals(107_900_000, fm.snap(200_000_000));
    assertEquals(87_900_000, fm.step(107_900_000, 1), "the dial wraps");
    assertEquals(107_900_000, fm.step(87_900_000, -1));
    assertEquals(101_300_000, fm.step(101_100_000, 1));
  }

  @Test
  void aTypedFrequencyLandsWhereItIsTyped() {
    RadioBand vhf = RadioModel.BOWFENG_BF5.bandOf(146_520_000);
    RadioBand uhf = RadioModel.BOWFENG_BF5.bandOf(462_562_500);
    // the 5 kHz amateur grid, the 6.25 kHz FRS one and the 12.5 kHz land-mobile one
    assertEquals(146_520_000, vhf.tune(146_520_000));
    assertEquals(462_562_500, uhf.tune(462_562_500));
    assertEquals(155_475_000, vhf.tune(155_475_000));
    assertEquals(146_520_000, vhf.tune(146_520_400), "to 1.25 kHz");
    assertEquals(174_000_000, vhf.tune(190_000_000), "inside the band");
    assertEquals(101_100_000, RadioBand.BROADCAST_FM.tune(101_150_000), "FM keeps its dial");
    assertEquals(146_520_000, on(0).withVfo(true)
        .withFrequencyHz(146_520_000).forModel(RadioModel.BOWFENG_BF5).getFrequencyHz(),
        "a saved typed frequency is not moved onto the channel grid");
  }

  @Test
  void typedFrequenciesAreRead() {
    assertEquals(101_100_000L, RadioTuning.parseMegahertz("101.1"));
    assertEquals(462_562_500L, RadioTuning.parseMegahertz(" 462.5625 "));
    assertEquals(146_000_000L, RadioTuning.parseMegahertz("146"));
    assertEquals(-1L, RadioTuning.parseMegahertz("1o1.1"));
    assertEquals(-1L, RadioTuning.parseMegahertz(""));
    assertEquals(-1L, RadioTuning.parseMegahertz("1.2.3"));
    assertEquals(-1L, RadioTuning.parseMegahertz("99999999"));
    assertEquals("101.1", RadioTuning.fmText(101_100_000));
  }

  // --- coverage ------------------------------------------------------------------------------

  @Test
  void signalFallsOffToNothingAtTheRange() {
    double[] a = {0, 64, 0};
    List<RadioCoverage.Site> none = Collections.emptyList();
    assertEquals(1.0, RadioCoverage.signal(a, 500, a, 500, none, false), 1e-9);
    assertEquals(0.5, RadioCoverage.signal(a, 500, new double[]{250, 64, 0}, 500, none, false),
        1e-9);
    assertEquals(0.0, RadioCoverage.signal(a, 500, new double[]{600, 64, 0}, 500, none, false));
    // A pair's range is the mean of its two radios'.
    assertEquals(0.0, RadioCoverage.signal(a, 250, new double[]{500, 64, 0}, 750, none, false),
        1e-9);
  }

  @Test
  void theBestRepeaterIsTheStrongestNotTheNearest() {
    List<RadioCoverage.Site> sites = Arrays.asList(new RadioCoverage.Site(100, 64, 0, 120),
        new RadioCoverage.Site(-400, 64, 0, 2000));
    double[] here = {0, 64, 0};
    assertEquals(1, RadioCoverage.best(here, sites));
    assertEquals(0.8, RadioCoverage.repeaterSignal(here, sites), 1e-9);
    assertEquals(-1, RadioCoverage.best(new double[]{5000, 64, 0}, sites));
    assertEquals(0.0, RadioCoverage.repeaterSignal(new double[]{5000, 64, 0}, sites));
    assertEquals(0.0, RadioCoverage.repeaterSignal(here, Collections.emptyList()));
  }

  @Test
  void linkedRepeatersCarryAcrossTheCity() {
    double[] west = {-3000, 64, 0};
    double[] east = {3000, 64, 0};
    List<RadioCoverage.Site> sites = Arrays.asList(
        new RadioCoverage.Site(-2800, 120, 0, 2000),
        new RadioCoverage.Site(2800, 120, 0, 2000));
    double direct = RadioCoverage.signal(west, 1000, east, 1000, sites, false);
    double repeated = RadioCoverage.signal(west, 1000, east, 1000, sites, true);
    assertEquals(0.0, direct);
    assertTrue(repeated > 0.8, "each radio is close to its own tower: " + repeated);
    // The weaker leg is what is heard.
    double[] far = {4700, 64, 0};
    double weak = RadioCoverage.signal(west, 1000, far, 1000, sites, true);
    assertTrue(weak > 0 && weak < 0.1, String.valueOf(weak));
  }

  // --- the voice codec -----------------------------------------------------------------------

  @Test
  void muLawRoundTripsCloseEnough() {
    for (int s = -32000; s <= 32000; s += 37) {
      short back = RadioVoiceCodec.decode(RadioVoiceCodec.encode(s));
      // G.711 keeps about 13 bits: the error grows with the level.
      int allowed = Math.max(16, Math.abs(s) / 16);
      assertTrue(Math.abs(back - s) <= allowed, s + " came back as " + back);
    }
    assertEquals(0, RadioVoiceCodec.decode(RadioVoiceCodec.encode(0)), 8);
  }

  @Test
  void resamplingKeepsTheLength() {
    short[] in = new short[2400];
    Arrays.fill(in, (short) 1000);
    short[] out = RadioVoiceCodec.resampleTo8k(in, in.length, 48000);
    assertEquals(400, out.length);
    assertEquals(1000, out[200]);
    assertEquals(400, RadioVoiceCodec.resampleTo8k(new short[882], 882, 17640).length);
    assertEquals(10, RadioVoiceCodec.resampleTo8k(new short[10], 10, 8000).length);
  }

  @Test
  void fadingSignalsHissAndDropOut() {
    assertTrue(RadioVoiceCodec.noiseFor(1.0) < 0.05F);
    assertTrue(RadioVoiceCodec.noiseFor(0.05) > 0.4F);
    assertFalse(RadioVoiceCodec.dropsOut(0.5, 0.0));
    assertTrue(RadioVoiceCodec.dropsOut(0.02, 0.1));
  }

  // --- Morse ---------------------------------------------------------------------------------

  @Test
  void morseIsInternationalCode() {
    assertEquals("... --- ...", RadioMorse.toCode("sos"));
    assertEquals(".-. / -.-.", RadioMorse.toCode("R C"));
    assertEquals("-.-. ... --", RadioMorse.toCode("C~S#M"), "characters with no code are skipped");
    assertEquals('S', RadioMorse.decode("..."));
    assertEquals('*', RadioMorse.decode("........"));
    assertNull(RadioMorse.codeOf('#'));
  }

  @Test
  void morseTimingIsStandard() {
    // E is one unit; "E E" is dot, a word gap of seven, dot.
    assertEquals(RadioMorse.UNIT_MS, RadioMorse.durationMs("E"));
    assertEquals(9 * RadioMorse.UNIT_MS, RadioMorse.durationMs("E E"));
    // A: dot, gap, dash = 5 units. "AA": 5 + 3 + 5.
    assertEquals(13 * RadioMorse.UNIT_MS, RadioMorse.durationMs("AA"));
    List<RadioMorse.Element> key = RadioMorse.key("ET");
    assertEquals(3, key.size());
    assertEquals('E', key.get(0).completes);
    assertEquals('T', key.get(2).completes);
    assertEquals('.', RadioMorse.classify(RadioMorse.UNIT_MS));
    assertEquals('-', RadioMorse.classify(3L * RadioMorse.UNIT_MS));
  }

  // --- packets -------------------------------------------------------------------------------

  @Test
  void voicePacketsRoundTrip() {
    byte[] frame = new byte[RadioVoiceCodec.FRAME_SAMPLES];
    for (int i = 0; i < frame.length; i++) {
      frame[i] = (byte) i;
    }
    ByteBuf buf = Unpooled.buffer();
    new RadioVoiceUpPacket(false, frame).toBytes(buf);
    RadioVoiceUpPacket up = new RadioVoiceUpPacket();
    up.fromBytes(buf);
    assertFalse(up.isEnd());
    assertArrayEquals(frame, up.getData());

    RadioReception at = new RadioReception(RadioReception.STANDING, 0, new BlockPos(5, 70, -9),
        64, 7, "TAC 2");
    buf = Unpooled.buffer();
    new RadioVoiceDownPacket(42, false, at, "ENG-51", frame).toBytes(buf);
    RadioVoiceDownPacket down = new RadioVoiceDownPacket();
    down.fromBytes(buf);
    assertEquals(42, down.getStream());
    assertEquals(RadioReception.STANDING, down.getReception().kind);
    assertEquals(new BlockPos(5, 70, -9), down.getReception().pos);
    assertEquals(64, down.getReception().signal);
    assertEquals(7, down.getReception().volume);
    assertEquals("TAC 2", down.getReception().label);
    assertEquals("ENG-51", down.getUnitId());
    assertArrayEquals(frame, down.getData());
  }

  @Test
  void textPacketsRoundTripAndAreCleaned() {
    ByteBuf buf = Unpooled.buffer();
    new RadioTextUpPacket("10-4, en route", true).toBytes(buf);
    RadioTextUpPacket up = new RadioTextUpPacket();
    up.fromBytes(buf);
    assertTrue(up.isMorse());
    assertEquals("10-4, en route", up.getText());

    RadioReception own = new RadioReception(RadioReception.OWN, 3, BlockPos.ORIGIN, 100, 5, "CH 1");
    buf = Unpooled.buffer();
    new RadioTextDownPacket(3, own, "Steve", "hello", false).toBytes(buf);
    RadioTextDownPacket down = new RadioTextDownPacket();
    down.fromBytes(buf);
    assertEquals("Steve", down.getFrom());
    assertEquals("hello", down.getText());
    assertFalse(down.isMorse());

    assertEquals("red", CsmText.clean("  \u00a7cred\u0007  ", RadioTextUpPacket.MAX_LENGTH));
    StringBuilder longText = new StringBuilder();
    for (int i = 0; i < 300; i++) {
      longText.append('x');
    }
    assertEquals(RadioTextUpPacket.MAX_LENGTH,
        CsmText.clean(longText.toString(), RadioTextUpPacket.MAX_LENGTH).length());
  }

  /** It once never was: nobody but the talker heard any voice. */
  @Test
  void whoIsListeningIsWorkedOutWithTheFirstVoice() {
    for (long tick : new long[]{0, 5, 100_000}) {
      RadioServer.Session session = new RadioServer.Session(null,
          new RadioTuning(RadioModel.BOWFENG_BF5, on(0)), tick);
      assertTrue(session.isAudienceDue(tick));
      session.audienceTick = tick;
      assertFalse(session.isAudienceDue(tick + 1));
      assertTrue(session.isAudienceDue(tick + 10));
    }
  }

  @Test
  void aLongStringIsCutOnACharacterBoundary() {
    ByteBuf buf = Unpooled.buffer();
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < 40; i++) {
      s.append('\u00e9');
    }
    CsmPacketUtils.writeBoundedString(buf, s.toString(), 9);
    int length = buf.readInt();
    assertEquals(8, length, "four two-byte characters fit in nine bytes");
  }
}

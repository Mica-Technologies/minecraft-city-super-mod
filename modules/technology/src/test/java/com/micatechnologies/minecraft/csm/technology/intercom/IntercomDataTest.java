package com.micatechnologies.minecraft.csm.technology.intercom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** The intercom's settings, links and packets, without a world. */
class IntercomDataTest {

  private static IntercomSettings sample() {
    return IntercomSettings.DEFAULT
        .withZone(0, new IntercomZone("Lobby", IntercomZone.Source.FM, 101_100_000,
            462_562_500, 7))
        .withZone(3, new IntercomZone("Gate A", IntercomZone.Source.RADIO, 98_100_000,
            851_012_500, 3))
        .withChime(false).withVoice("cmu-rms-hsmm").withLocked(true);
  }

  private static void assertSample(IntercomSettings s) {
    assertEquals("Lobby", s.zone(0).getName());
    assertEquals(IntercomZone.Source.FM, s.zone(0).getSource());
    assertEquals(1011, s.zone(0).getFmTenths());
    assertEquals(7, s.zone(0).getVolume());
    assertEquals(IntercomZone.Source.OFF, s.zone(1).getSource());
    assertEquals("DISPATCH", s.zone(3).radioLabel());
    assertEquals("851.0125", s.zone(3).radioText());
    assertFalse(s.isChime());
    assertEquals("cmu-rms-hsmm", s.getVoice());
    assertTrue(s.isLocked());
  }

  @Test
  void settingsSurviveSavingAndSending() {
    assertSample(IntercomSettings.read(sample().write(new NBTTagCompound())));
    ByteBuf buf = Unpooled.buffer();
    sample().write(buf);
    assertSample(IntercomSettings.read(buf));
    assertEquals(0, buf.readableBytes());
    // A block placed by a command has no settings of its own.
    assertTrue(IntercomSettings.read(new NBTTagCompound()).isChime());
  }

  @Test
  void aZoneKeepsWhatItIsGivenWithinReach() {
    IntercomZone z = new IntercomZone("\u00a7cA name far too long for a zone key",
        null, 1, 12, 99);
    assertEquals("A name far too l", z.getName());
    assertEquals(IntercomZone.Source.OFF, z.getSource());
    assertEquals("87.9", z.fmText());
    assertEquals(IntercomZone.DEFAULT_RADIO_HZ, z.getRadioHz());
    assertEquals(IntercomZone.MAX_VOLUME, z.getVolume());
    // The broadcast band is not a two-way channel, and even tenths are not FM channels.
    assertEquals(-1, IntercomZone.tuneRadio(101_100_000));
    assertEquals(1, z.withFm(98_000_000).getFmTenths() % 2);
    assertEquals("146.52", z.withRadio(146_520_000).radioText());
    assertEquals("155.0", z.withRadio(155_000_000).radioText());
  }

  @Test
  void aSpeakerIsInOneZoneAndLinksRunOut() {
    IntercomData data = new IntercomData();
    BlockPos p = new BlockPos(1, 2, 3);
    assertTrue(data.link(p, 0));
    assertTrue(data.link(p, 2));
    assertEquals(2, data.zoneOf(p));
    assertEquals(0, data.countIn(0));
    assertFalse(data.link(p, 4));
    for (int i = 1; i < IntercomData.MAX_LINKS; i++) {
      assertTrue(data.link(new BlockPos(i, 50, 0), 1));
    }
    assertFalse(data.link(new BlockPos(0, 60, 0), 1));
    assertTrue(data.link(p, 1), "a linked one still moves when it is full");
    assertTrue(data.unlink(p));
    assertFalse(data.unlink(p));
    assertEquals(IntercomData.MAX_LINKS - 1, data.clearLinks());
  }

  @Test
  void onlyTheZonesPagedAreHeardNearestFirst() {
    IntercomData data = new IntercomData();
    BlockPos near = new BlockPos(2, 0, 0);
    BlockPos far = new BlockPos(9, 0, 0);
    data.link(far, 0);
    data.link(near, 0);
    data.link(new BlockPos(0, 0, 0), 1);
    data.link(new BlockPos(40, 0, 0), 0);
    assertEquals(Arrays.asList(near, far), data.heardFrom(1, 0.5, 0.5, 0.5, 16, 16));
    assertEquals(Collections.singletonList(near), data.heardFrom(1, 0.5, 0.5, 0.5, 16, 1));
    assertEquals(3, data.heardFrom(3, 0.5, 0.5, 0.5, 16, 16).size());
    assertTrue(data.heardFrom(8, 0.5, 0.5, 0.5, 16, 16).isEmpty());
  }

  @Test
  void whicheverChangedLastCounts() {
    IntercomNetwork network = new IntercomNetwork("t");
    IntercomData saved = new IntercomData();
    saved.setPos(new BlockPos(0, 64, 0));
    saved.touch();
    saved.link(new BlockPos(900, 70, 0), 1);
    network.put(saved);
    IntercomData stale = new IntercomData();
    stale.setPos(saved.getPos());
    assertSame(saved, network.join(stale), "speakers linked while the chunk was not loaded");
    stale.touch();
    assertSame(stale, network.join(stale));
    assertSame(stale, network.get(saved.getPos()));
    assertTrue(saved.reaches(new BlockPos(1024, 64, 0)));
    assertFalse(saved.reaches(new BlockPos(1025, 64, 0)));
  }

  /** The network's file is written whole, and every intercom joins it each time it loads. */
  @Test
  void anUnchangedIntercomLoadingSavesNothing() {
    IntercomNetwork network = new IntercomNetwork("t");
    IntercomData first = new IntercomData();
    first.setPos(new BlockPos(0, 64, 0));
    network.join(first);
    assertTrue(network.isDirty(), "a new one is saved");
    network.setDirty(false);
    IntercomData again = new IntercomData();
    again.setPos(first.getPos());
    assertSame(again, network.join(again));
    assertSame(again, network.get(first.getPos()), "both share the loaded one");
    assertFalse(network.isDirty());
    IntercomData later = new IntercomData();
    later.setPos(first.getPos());
    later.touch();
    network.join(later);
    assertTrue(network.isDirty());
  }

  @Test
  void aCopiedIntercomDrivesTheCopysSpeakers() {
    IntercomData data = new IntercomData();
    data.setPos(new BlockPos(0, 64, 0));
    data.link(new BlockPos(5, 68, 5), 1);
    data.link(new BlockPos(9, 68, 5), 2);
    IntercomData copy = new IntercomData();
    copy.read(data.write(new NBTTagCompound()));
    copy.setPos(new BlockPos(100, 64, 0));
    assertTrue(copy.settle(p -> p.equals(new BlockPos(109, 68, 5))));
    assertEquals(1, copy.zoneOf(new BlockPos(105, 68, 5)));
    assertEquals(1, copy.getLinks().size(), "one there is already on another intercom");
    IntercomData same = new IntercomData();
    same.read(data.write(new NBTTagCompound()));
    same.setPos(data.getPos());
    assertFalse(same.settle(p -> false));
    assertEquals(2, same.getLinks().size());
    // Put back by an undo, after another intercom took one of its speakers.
    IntercomData back = new IntercomData();
    back.read(data.write(new NBTTagCompound()));
    back.setPos(data.getPos());
    assertTrue(back.settle(p -> p.equals(new BlockPos(5, 68, 5))));
    assertEquals(-1, back.zoneOf(new BlockPos(5, 68, 5)));
    assertEquals(1, back.getLinks().size());
  }

  @Test
  void aSpeakerMissingForAMomentIsCountedAfresh() {
    IntercomData data = new IntercomData();
    BlockPos p = new BlockPos(1, 2, 3);
    data.link(p, 0);
    assertEquals(1, data.missing(p, true));
    assertEquals(2, data.missing(p, true));
    assertEquals(0, data.missing(p, false));
    assertEquals(1, data.missing(p, true));
  }

  @Test
  void aClientIsSentOnlyTheCounts() {
    IntercomData data = new IntercomData();
    for (int i = 0; i < IntercomData.MAX_LINKS; i++) {
      data.link(new BlockPos(i, 70, 0), i % 3);
    }
    IntercomData client = new IntercomData();
    client.read(data.writeForClient(new NBTTagCompound()));
    assertTrue(client.getLinks().isEmpty());
    assertEquals(IntercomData.MAX_LINKS, client.countInAll(IntercomSettings.ALL_ZONES));
    assertEquals(data.countIn(1), client.countIn(1));
    assertEquals(0, client.countIn(3));
  }

  @Test
  void savingLeavesTheBlocksOwnPositionAlone() {
    NBTTagCompound tag = new NBTTagCompound();
    tag.setString("id", "csm:tileentityintercom");
    tag.setInteger("x", 11);
    tag.setInteger("y", 12);
    tag.setInteger("z", 13);
    IntercomData data = new IntercomData();
    data.setSettings(sample());
    data.write(tag);
    data.writeForClient(tag);
    assertEquals("csm:tileentityintercom", tag.getString("id"));
    assertEquals(11, tag.getInteger("x"));
    assertEquals(12, tag.getInteger("y"));
    assertEquals(13, tag.getInteger("z"));
  }

  @Test
  void aLockKeepsOthersOut() {
    UUID owner = new UUID(1, 2);
    UUID other = new UUID(3, 4);
    IntercomData data = new IntercomData();
    data.setOwner(owner, "Owner");
    assertTrue(data.mayUse(other, false));
    data.setSettings(data.getSettings().withLocked(true));
    assertTrue(data.mayUse(owner, false));
    assertTrue(data.mayUse(other, true));
    assertFalse(data.mayUse(other, false));
  }

  @Test
  void theNetworkSavesEveryIntercom() {
    IntercomNetwork network = new IntercomNetwork("t");
    IntercomData data = new IntercomData();
    data.setPos(new BlockPos(10, 64, -10));
    data.setSettings(sample());
    data.setOwner(new UUID(1, 2), "Owner");
    BlockPos speaker = new BlockPos(12, 67, -10);
    data.link(speaker, 3);
    network.put(data);
    IntercomNetwork back = new IntercomNetwork("t");
    back.readFromNBT(network.writeToNBT(new NBTTagCompound()));
    IntercomData read = back.ownerOf(speaker);
    assertEquals(data.getPos(), read.getPos());
    assertEquals(3, read.zoneOf(speaker));
    assertEquals(new UUID(1, 2), read.getOwner());
    assertSample(read.getSettings());
    back.remove(data.getPos());
    assertTrue(back.isEmpty());
  }

  @Test
  void packetsArriveAsSent() {
    ByteBuf buf = Unpooled.buffer();
    StringBuilder longest = new StringBuilder();
    for (int i = 0; i < IntercomSettings.MAX_PAGE + 20; i++) {
      longest.append('\u20ac');
    }
    IntercomTalkPacket.text(new BlockPos(1, 2, 3), 5, longest.toString()).toBytes(buf);
    IntercomTalkPacket talk = new IntercomTalkPacket();
    talk.fromBytes(buf);
    assertEquals(new BlockPos(1, 2, 3), talk.getPos());
    assertEquals(5, talk.getMask());
    assertEquals(IntercomSettings.MAX_PAGE, talk.getText().length());

    IntercomProgramPacket.Entry entry = new IntercomProgramPacket.Entry(new BlockPos(4, 5, 6),
        2, 1011, 7, Arrays.asList(new BlockPos(7, 8, 9), new BlockPos(-1, 2, -3)));
    ByteBuf programme = Unpooled.buffer();
    new IntercomProgramPacket(Collections.singletonList(entry)).toBytes(programme);
    IntercomProgramPacket read = new IntercomProgramPacket();
    read.fromBytes(programme);
    assertEquals(Collections.singletonList(entry), read.getEntries());

    ByteBuf hostile = Unpooled.buffer();
    hostile.writeByte(IntercomTalkPacket.DATA);
    hostile.writeInt(Integer.MAX_VALUE);
    assertThrows(IndexOutOfBoundsException.class,
        () -> new IntercomTalkPacket().fromBytes(hostile));
  }
}

package com.micatechnologies.minecraft.csm.healthcare;

import static org.junit.jupiter.api.Assertions.*;

import com.micatechnologies.minecraft.csm.healthcare.codeblue.CodeBlueNetwork;
import com.micatechnologies.minecraft.csm.healthcare.nursecall.NurseCallNetwork;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.junit.jupiter.api.Test;

class HealthcareLinksTest {

  private static final long PANEL = new BlockPos(0, 64, 0).toLong();
  private static final long DOME = new BlockPos(20, 64, 0).toLong();
  private static final long OTHER_DOME = new BlockPos(24, 64, 0).toLong();
  private static final long DEVICE = new BlockPos(40, 64, 0).toLong();
  private static final long MONITOR = new BlockPos(1, 64, 5).toLong();

  private static NBTTagList longs(long... values) {
    NBTTagList list = new NBTTagList();
    for (long v : values) {
      list.appendTag(new NBTTagLong(v));
    }
    return list;
  }

  private static NBTTagCompound entry(String parentKey, long parent, String key,
      long... children) {
    NBTTagCompound c = new NBTTagCompound();
    c.setLong(parentKey, parent);
    c.setTag(key, longs(children));
    return c;
  }

  private static NurseCallNetwork ward() {
    NBTTagList links = new NBTTagList();
    links.appendTag(entry("p", PANEL, "c", DOME, OTHER_DOME));
    links.appendTag(entry("p", DOME, "c", DEVICE));
    NBTTagList monitors = new NBTTagList();
    monitors.appendTag(entry("p", PANEL, "m", MONITOR));
    NBTTagCompound nbt = new NBTTagCompound();
    nbt.setTag("links", links);
    nbt.setTag("monitors", monitors);
    nbt.setTag("calling", longs(DEVICE));
    NurseCallNetwork net = new NurseCallNetwork();
    net.readFromNBT(nbt);
    return net;
  }

  @Test
  void aDomeLightThatIsGoneFreesItsRoomOnThePanel() {
    NurseCallNetwork net = ward();
    assertTrue(net.drop(DOME));
    assertEquals(Collections.singletonList(OTHER_DOME), net.childrenOf(PANEL));
    assertNull(net.parentOf(BlockPos.fromLong(DEVICE)));
    assertEquals(0, net.panelMask(PANEL));
    assertTrue(net.isDirty());
    assertFalse(net.drop(DOME), "nothing left to forget");
  }

  @Test
  void aPanelThatIsGoneLetsGoOfItsRoomsAndMonitors() {
    NurseCallNetwork net = ward();
    assertTrue(net.drop(PANEL));
    assertNull(net.parentOf(BlockPos.fromLong(DOME)));
    assertNull(net.panelOfMonitor(BlockPos.fromLong(MONITOR)));
    assertEquals(Collections.singletonList(DEVICE), net.childrenOf(DOME));
  }

  @Test
  void aDeviceThatIsGoneIsNoLongerCalling() {
    NurseCallNetwork net = ward();
    assertTrue(net.roomCalling(DOME));
    assertTrue(net.drop(DEVICE));
    assertFalse(net.isCalling(BlockPos.fromLong(DEVICE)));
    assertFalse(net.roomCalling(DOME));
  }

  @Test
  void codeBlueForgetsAButtonAndAnAnnunciator() {
    long button = new BlockPos(1, 2, 3).toLong();
    long other = new BlockPos(4, 5, 6).toLong();
    BlockPos sounder = new BlockPos(7, 8, 9);
    NBTTagList links = new NBTTagList();
    links.appendTag(entry("b", button, "a", sounder.toLong()));
    links.appendTag(entry("b", other, "a", sounder.toLong()));
    NBTTagCompound nbt = new NBTTagCompound();
    nbt.setTag("links", links);
    nbt.setTag("active", longs(button));
    CodeBlueNetwork net = new CodeBlueNetwork();
    net.readFromNBT(nbt);
    assertTrue(net.annunciatorCalled(sounder));
    assertTrue(net.drop(button));
    assertFalse(net.annunciatorCalled(sounder));
    assertEquals(Collections.singletonList(BlockPos.fromLong(other)), net.buttonsOf(sounder));
    assertTrue(net.drop(sounder.toLong()));
    assertTrue(net.annunciatorsOf(BlockPos.fromLong(other)).isEmpty());
    assertFalse(net.drop(sounder.toLong()));
  }

  @Test
  void positionsAreSortedByTheChunksTheyDependOn() {
    BlockPos a = new BlockPos(-3, 64, -19);
    BlockPos b = new BlockPos(-8, 10, -24);
    BlockPos c = new BlockPos(1, 64, 8);
    Map<Long, List<BlockPos>> chunks = HealthcareLinkCatchUp.byChunk(
        Arrays.asList(a.toLong(), b.toLong(), c.toLong()));
    assertEquals(3, chunks.size());
    assertEquals(Arrays.asList(a, b), chunks.get(ChunkPos.asLong(-1, -2)));
    assertEquals(Collections.singletonList(c), chunks.get(ChunkPos.asLong(0, 0)));
    assertEquals(Collections.singletonList(c), chunks.get(ChunkPos.asLong(-1, 0)),
        "a block on the edge is looked at again when the chunk beside it loads");
  }
}

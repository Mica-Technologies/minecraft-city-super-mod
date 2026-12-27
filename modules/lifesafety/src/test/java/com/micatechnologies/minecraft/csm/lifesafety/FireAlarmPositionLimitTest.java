package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** A channel with more positions than a packet carries sends the ones nearest the listener. */
class FireAlarmPositionLimitTest {

  private static List<BlockPos> row(int count) {
    List<BlockPos> row = new ArrayList<>();
    for (int i = 0; i < count; i++) {
      row.add(new BlockPos(i, 64, 0));
    }
    return row;
  }

  @Test
  void theNearestAreKept() {
    List<BlockPos> row = row(10);
    assertSame(row, FireAlarmNacChannels.nearest(row, 0, 64, 0, 10));
    assertEquals(Arrays.asList(new BlockPos(9, 64, 0), new BlockPos(8, 64, 0)),
        FireAlarmNacChannels.nearest(row, 20, 64, 0, 2));
  }

  @Test
  void anOverlongListIsCutRatherThanRefused() {
    int max = FireAlarmSoundPacket.MAX_POSITIONS;
    io.netty.buffer.ByteBuf buf = Unpooled.buffer();
    FireAlarmSoundPacket.start("c", "csm:x", 32F, row(max + 5)).toBytes(buf);
    FireAlarmSoundPacket read = new FireAlarmSoundPacket();
    read.fromBytes(buf);
    assertEquals(max, read.getSpeakerPositions().size());
    assertEquals(0, buf.readableBytes());
  }
}

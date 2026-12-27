package com.micatechnologies.minecraft.csm.venues.av;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class VenueTextPacketTest {

  private static VenueTextPacket roundTrip(String[] lines, int[] choices) {
    ByteBuf buf = Unpooled.buffer();
    new VenueTextPacket(new BlockPos(-3, 70, 12), lines, choices).toBytes(buf);
    VenueTextPacket back = new VenueTextPacket();
    back.fromBytes(buf);
    assertEquals(0, buf.readableBytes());
    assertEquals(new BlockPos(-3, 70, 12), back.getPos());
    return back;
  }

  @Test
  void unchangedLinesAndChoicesStayUnset() {
    String[] lines = {null, "HAWKS", null, "", null, null, "LAST"};
    int[] choices = {IVenueTextHolder.UNCHANGED, 0, 15};
    VenueTextPacket back = roundTrip(lines, choices);
    assertArrayEquals(lines, back.lines);
    assertArrayEquals(choices, back.choices);
  }

  @Test
  void aPacketMayCarryNothing() {
    VenueTextPacket back = roundTrip(new String[]{null}, new int[0]);
    assertArrayEquals(new String[]{null}, back.lines);
    assertEquals(0, back.choices.length);
  }
}

package com.micatechnologies.minecraft.csm.technology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class ComputerNotepadTest {

  private static ComputerNotepadPacket sent(String text, boolean shutdown) {
    ByteBuf buf = Unpooled.buffer();
    new ComputerNotepadPacket(new BlockPos(3, 70, -9), text, shutdown).toBytes(buf);
    ComputerNotepadPacket packet = new ComputerNotepadPacket();
    packet.fromBytes(buf);
    assertEquals(0, buf.readableBytes());
    assertEquals(new BlockPos(3, 70, -9), packet.getPos());
    return packet;
  }

  @Test
  void aShutdownWithNothingTypedCarriesNoText() {
    ComputerNotepadPacket packet = sent(null, true);
    assertNull(packet.getNotepadText());
    assertTrue(packet.isShutdown());
    // Emptied by the player is not the same as unchanged.
    assertEquals("", sent("", false).getNotepadText());
    assertFalse(sent("", false).isShutdown());
  }

  @Test
  void theFullestNotepadIsSentAndKeptWhole() {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < TileEntityComputer.MAX_NOTEPAD_CHARS; i++) {
      text.append('\u6f22');
    }
    assertEquals(text.toString(), sent(text.toString(), false).getNotepadText());
    TileEntityComputer computer = new TileEntityComputer();
    computer.setNotepadText(text + "more");
    assertEquals(text.toString(), computer.getNotepadText());
  }
}

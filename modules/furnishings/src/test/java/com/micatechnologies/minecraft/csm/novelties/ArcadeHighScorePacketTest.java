package com.micatechnologies.minecraft.csm.novelties;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** A posted score reads back as it was written, for every game a cabinet has. */
class ArcadeHighScorePacketTest {

  @Test
  void readsBackWhatWasWritten() {
    for (String game : ArcadeCatalog.GAME_IDS) {
      ByteBuf buf = Unpooled.buffer();
      new ArcadeHighScorePacket(new BlockPos(-120, 64, 3000), game, 12_345).toBytes(buf);
      ArcadeHighScorePacket back = new ArcadeHighScorePacket();
      back.fromBytes(buf);
      assertEquals(new BlockPos(-120, 64, 3000), back.getPos());
      assertEquals(game, back.getGameId());
      assertEquals(12_345, back.getScore());
      assertEquals(0, buf.readableBytes());
    }
  }
}

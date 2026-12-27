package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.micatechnologies.minecraft.csm.trafficaccessories.packets.TileEntityPortableMessageSignUpdatePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** A message sign's text is sent to every player who loads it, so its size is held everywhere. */
class PortableMessageSignTextTest {

  private static final int LIMIT = TileEntityPortableMessageSign.MAX_LINE_BYTES;

  private static String text(int length) {
    return String.join("", Collections.nCopies(length, "A"));
  }

  private static NBTTagCompound page(String line) {
    NBTTagCompound page = new NBTTagCompound();
    page.setString("l0", line);
    return page;
  }

  @Test
  void aSavedSignIsCutToTheLineAndPageLimits() {
    NBTTagList pages = new NBTTagList();
    for (int i = 0; i < 40; i++) {
      pages.appendTag(page(text(5000)));
    }
    NBTTagCompound saved = new NBTTagCompound();
    saved.setTag("pages", pages);
    TileEntityPortableMessageSign sign = new TileEntityPortableMessageSign();
    sign.readNBT(saved);
    assertEquals(8, sign.getPageCount());
    assertEquals(LIMIT, sign.getPage(7)[0].length());
    assertEquals("", sign.getPage(7)[2]);
  }

  @Test
  void theWidestLineTheScreensTakeIsKeptInAnyScript() {
    String wide = String.join("", Collections.nCopies(16, "\u6f22"));
    NBTTagList pages = new NBTTagList();
    pages.appendTag(page(wide));
    NBTTagCompound saved = new NBTTagCompound();
    saved.setTag("pages", pages);
    TileEntityPortableMessageSign sign = new TileEntityPortableMessageSign();
    sign.readNBT(saved);
    assertEquals(wide, sign.getPage(0)[0]);
  }

  @Test
  void thePacketCarriesEveryPageAndCutsLongLines() {
    List<String[]> pages = new ArrayList<>();
    pages.add(new String[]{"ROAD WORK", "", "AHEAD"});
    pages.add(new String[]{text(500), null, ""});
    ByteBuf buf = Unpooled.buffer();
    new TileEntityPortableMessageSignUpdatePacket(new BlockPos(1, 2, 3), pages, 1, 4, 2, 3, 5)
        .toBytes(buf);
    TileEntityPortableMessageSignUpdatePacket read =
        new TileEntityPortableMessageSignUpdatePacket();
    read.fromBytes(buf);
    assertEquals(new BlockPos(1, 2, 3), read.getPos());
    assertEquals(2, read.getPages().size());
    assertArrayEquals(new String[]{"ROAD WORK", "", "AHEAD"}, read.getPages().get(0));
    assertEquals(LIMIT, read.getPages().get(1)[0].length());
    assertEquals(5, read.getHousingColor());
    assertEquals(0, buf.readableBytes());
  }
}

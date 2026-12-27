package com.micatechnologies.minecraft.csm.technology.intercom;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client: a page on the speakers near the player. {@link #HEARD} says it is on, and
 * from which speakers, and is sent again as they move; {@link #TEXT} is a typed page's words;
 * {@link #END} is its end; {@link #REFUSED} tells the person paging why nothing happened.
 *
 * @since 2026.12
 */
public class IntercomPagePacket implements IMessage {

  static final int HEARD = 0;
  static final int TEXT = 1;
  static final int END = 2;
  static final int REFUSED = 3;
  static final int CHIME = 4;
  private static final int MAX_KEY = 64;

  int action;
  int page;
  BlockPos intercom = BlockPos.ORIGIN;
  int mask;
  List<BlockPos> speakers = Collections.emptyList();
  /** The words, or for {@link #REFUSED} the language key of the reason. */
  String text = "";
  String voice = "";

  public IntercomPagePacket() {
    // Required by Forge
  }

  private IntercomPagePacket(int action, int page) {
    this.action = action;
    this.page = page;
  }

  static IntercomPagePacket heard(int page, BlockPos intercom, int mask,
      List<BlockPos> speakers) {
    IntercomPagePacket p = new IntercomPagePacket(HEARD, page);
    p.intercom = intercom;
    p.mask = mask;
    p.speakers = speakers;
    return p;
  }

  static IntercomPagePacket text(int page, String text, String voice) {
    IntercomPagePacket p = new IntercomPagePacket(TEXT, page);
    p.text = text;
    p.voice = voice;
    return p;
  }

  static IntercomPagePacket end(int page) {
    return new IntercomPagePacket(END, page);
  }

  static IntercomPagePacket chime(int page) {
    return new IntercomPagePacket(CHIME, page);
  }

  static IntercomPagePacket refused(String key) {
    IntercomPagePacket p = new IntercomPagePacket(REFUSED, 0);
    p.text = key;
    return p;
  }

  static void writeSpeakers(ByteBuf buf, List<BlockPos> speakers) {
    buf.writeByte(speakers.size());
    for (BlockPos p : speakers) {
      buf.writeLong(p.toLong());
    }
  }

  static List<BlockPos> readSpeakers(ByteBuf buf) {
    int n = Math.min(IntercomServer.MAX_HEARD, buf.readUnsignedByte());
    List<BlockPos> out = new ArrayList<>(n);
    for (int i = 0; i < n; i++) {
      out.add(BlockPos.fromLong(buf.readLong()));
    }
    return out;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    action = buf.readUnsignedByte();
    page = buf.readInt();
    if (action == HEARD) {
      intercom = BlockPos.fromLong(buf.readLong());
      mask = buf.readUnsignedByte();
      speakers = readSpeakers(buf);
    } else if (action == TEXT) {
      text = IntercomSettings.readString(buf, IntercomSettings.MAX_PAGE);
      voice = IntercomSettings.readString(buf, MAX_KEY);
    } else if (action == REFUSED) {
      text = IntercomSettings.readString(buf, MAX_KEY);
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeByte(action);
    buf.writeInt(page);
    if (action == HEARD) {
      buf.writeLong(intercom.toLong());
      buf.writeByte(mask);
      writeSpeakers(buf, speakers);
    } else if (action == TEXT) {
      IntercomSettings.writeString(buf, text, IntercomSettings.MAX_PAGE);
      IntercomSettings.writeString(buf, voice, MAX_KEY);
    } else if (action == REFUSED) {
      IntercomSettings.writeString(buf, text, MAX_KEY);
    }
  }

  /** Client side. */
  public static class Handler implements IMessageHandler<IntercomPagePacket, IMessage> {

    @Override
    public IMessage onMessage(IntercomPagePacket message, MessageContext ctx) {
      receive(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(IntercomPagePacket message) {
      Minecraft.getMinecraft().addScheduledTask(() -> IntercomClient.onPage(message));
    }
  }
}

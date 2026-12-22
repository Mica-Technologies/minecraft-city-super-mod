package com.micatechnologies.minecraft.csm.technology.intercom;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client: every zone playing broadcast FM that the player is under, in place of the
 * last list. Sent when it changes.
 *
 * @since 2026.12
 */
public class IntercomProgramPacket implements IMessage {

  /** The most zones one client plays. */
  static final int MAX_ENTRIES = 12;

  /** One zone: its intercom (where the station is received), its tuning, and its speakers. */
  public static final class Entry {

    final BlockPos intercom;
    final int zone;
    final int fmTenths;
    final int volume;
    final List<BlockPos> speakers;

    Entry(BlockPos intercom, int zone, int fmTenths, int volume, List<BlockPos> speakers) {
      this.intercom = intercom;
      this.zone = zone;
      this.fmTenths = fmTenths;
      this.volume = volume;
      this.speakers = speakers;
    }

    @Override
    public boolean equals(Object o) {
      if (!(o instanceof Entry)) {
        return false;
      }
      Entry e = (Entry) o;
      return zone == e.zone && fmTenths == e.fmTenths && volume == e.volume
          && intercom.equals(e.intercom) && speakers.equals(e.speakers);
    }

    @Override
    public int hashCode() {
      return intercom.hashCode() * 31 + zone;
    }
  }

  private List<Entry> entries = new ArrayList<>();

  public IntercomProgramPacket() {
    // Required by Forge
  }

  IntercomProgramPacket(List<Entry> entries) {
    this.entries = entries;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    int n = Math.min(MAX_ENTRIES, buf.readUnsignedByte());
    for (int i = 0; i < n; i++) {
      entries.add(new Entry(BlockPos.fromLong(buf.readLong()), buf.readUnsignedByte(),
          buf.readUnsignedShort(), buf.readUnsignedByte(), IntercomPagePacket.readSpeakers(buf)));
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeByte(entries.size());
    for (Entry e : entries) {
      buf.writeLong(e.intercom.toLong());
      buf.writeByte(e.zone);
      buf.writeShort(e.fmTenths);
      buf.writeByte(e.volume);
      IntercomPagePacket.writeSpeakers(buf, e.speakers);
    }
  }

  List<Entry> getEntries() {
    return entries;
  }

  /** Client side. */
  public static class Handler implements IMessageHandler<IntercomProgramPacket, IMessage> {

    @Override
    public IMessage onMessage(IntercomProgramPacket message, MessageContext ctx) {
      receive(message);
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void receive(IntercomProgramPacket message) {
      Minecraft.getMinecraft().addScheduledTask(
          () -> IntercomClient.onProgrammes(message.entries));
    }
  }
}

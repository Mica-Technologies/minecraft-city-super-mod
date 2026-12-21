package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: a diverter's or screening machine's filter and divert side, from its GUI.
 *
 * <p>Decoding caps the entry count ({@link ConveyorFilter#MAX_ENTRIES}) and each item id's
 * length before allocating, and throws on a lie. On the server's thread the player must reach
 * the block, which must still be a router; each entry's mode must be a mode, its item must exist
 * and its metadata be 0 to {@link ConveyorFilter#ANY_META}. The client sends only the item and
 * the mode: the ore names an ore entry matches are looked up here, from the item, so a client
 * cannot make a filter match names its item does not have.</p>
 *
 * @since 2026.12
 */
public class ConveyorFilterPacket implements IMessage {

  /** One entry as sent: mode, item id, metadata. */
  public static final class Sent {

    public final int mode;
    public final String itemId;
    public final int meta;

    public Sent(int mode, String itemId, int meta) {
      this.mode = mode;
      this.itemId = itemId;
      this.meta = meta;
    }
  }

  private BlockPos pos;
  private boolean right;
  private List<Sent> entries = new ArrayList<>();

  public ConveyorFilterPacket() {
    // Required by Forge
  }

  public ConveyorFilterPacket(BlockPos pos, boolean right, List<Sent> entries) {
    this.pos = pos;
    this.right = right;
    this.entries = entries;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    pos = BlockPos.fromLong(buf.readLong());
    right = buf.readBoolean();
    int n = CsmPacketUtils.readBoundedCount(buf, ConveyorFilter.MAX_ENTRIES, 1 + 4 + 2);
    entries = new ArrayList<>(n);
    for (int i = 0; i < n; i++) {
      int mode = buf.readByte();
      String id = CsmPacketUtils.readBoundedString(buf, ConveyorFilter.MAX_NAME_LENGTH);
      int meta = buf.readShort() & 0xFFFF;
      entries.add(new Sent(mode, id, meta));
    }
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(pos.toLong());
    buf.writeBoolean(right);
    int n = Math.min(entries.size(), ConveyorFilter.MAX_ENTRIES);
    buf.writeInt(n);
    for (int i = 0; i < n; i++) {
      Sent e = entries.get(i);
      buf.writeByte(e.mode);
      byte[] id = e.itemId.getBytes(StandardCharsets.UTF_8);
      buf.writeInt(id.length);
      buf.writeBytes(id);
      buf.writeShort(e.meta);
    }
  }

  /** Checks and applies the filter on the server's thread. */
  public static class Handler implements IMessageHandler<ConveyorFilterPacket, IMessage> {

    @Override
    public IMessage onMessage(ConveyorFilterPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(() -> apply(message, player));
      return null;
    }

    private static void apply(ConveyorFilterPacket message, EntityPlayerMP player) {
      if (!CsmPacketUtils.canPlayerReach(player, message.pos)) {
        return;
      }
      TileEntity te = player.world.getTileEntity(message.pos);
      if (!(te instanceof TileEntityConveyorRouter)) {
        return;
      }
      List<ConveyorFilter.Entry> entries = new ArrayList<>();
      for (Sent s : message.entries) {
        ConveyorFilter.Mode mode = ConveyorFilter.Mode.of(s.mode);
        if (mode == null || s.meta < 0 || s.meta > ConveyorFilter.ANY_META) {
          continue;
        }
        if (s.itemId.isEmpty() || s.itemId.indexOf(':') < 0) {
          continue;
        }
        Item item = Item.REGISTRY.getObject(new ResourceLocation(s.itemId));
        if (item == null) {
          continue;
        }
        ItemStack stack = new ItemStack(item, 1, s.meta == ConveyorFilter.ANY_META ? 0 : s.meta);
        ConveyorItemKey key = ConveyorWorld.keyOf(stack);
        entries.add(new ConveyorFilter.Entry(mode,
            new ConveyorItemKey(key.itemId, s.meta, key.oreNames)));
      }
      ((TileEntityConveyorRouter) te).setFilter(entries, message.right);
    }
  }
}

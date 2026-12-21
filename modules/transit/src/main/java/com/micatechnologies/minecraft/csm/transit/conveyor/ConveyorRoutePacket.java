package com.micatechnologies.minecraft.csm.transit.conveyor;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.item.EntityItem;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Server to client: a routing cell sent an item one way, so the client's prediction of the item
 * follows it rather than going straight on until the next position update. Sent once per item
 * per routing cell, to the players tracking that chunk; never on a cadence.
 *
 * <p>Fixed size, so decoding allocates nothing; the exit is checked on arrival and a packet
 * naming an entity the client does not have, or one that is not an item, is ignored.</p>
 *
 * @since 2026.12
 */
public class ConveyorRoutePacket implements IMessage {

  private int entityId;
  private long cell;
  private int exit;

  public ConveyorRoutePacket() {
    // Required by Forge
  }

  public ConveyorRoutePacket(int entityId, long cell, int exit) {
    this.entityId = entityId;
    this.cell = cell;
    this.exit = exit;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    entityId = buf.readInt();
    cell = buf.readLong();
    exit = buf.readByte();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeInt(entityId);
    buf.writeLong(cell);
    buf.writeByte(exit);
  }

  /** Applies a route on the client's thread. */
  public static class Handler implements IMessageHandler<ConveyorRoutePacket, IMessage> {

    @Override
    public IMessage onMessage(ConveyorRoutePacket message, MessageContext ctx) {
      if (ctx.side == Side.CLIENT && ConveyorDirs.valid(message.exit)) {
        apply(message);
      }
      return null;
    }

    @SideOnly(Side.CLIENT)
    private static void apply(ConveyorRoutePacket message) {
      Minecraft mc = Minecraft.getMinecraft();
      mc.addScheduledTask(() -> {
        if (mc.world == null) {
          return;
        }
        Entity e = mc.world.getEntityByID(message.entityId);
        if (e instanceof EntityItem) {
          BeltItem it = new BeltItem();
          it.routeCell = message.cell;
          it.routeExit = message.exit;
          ConveyorTransport.saveRoute((EntityItem) e, it);
          // a gate shows its moving part for an item it sends off
          BlockPos at = BlockPos.fromLong(message.cell);
          TileEntity te = mc.world.getTileEntity(at);
          IBlockState state = mc.world.getBlockState(at);
          if (te instanceof TileEntityConveyorGate && state.getBlock() instanceof BlockConveyor) {
            ConveyorCell cell = ((BlockConveyor) state.getBlock()).describe(mc.world, at, state);
            if (cell != null) {
              ((TileEntityConveyorGate) te).fired(message.exit, cell.exit,
                  mc.world.getTotalWorldTime());
            }
          }
        }
      });
    }
  }
}

package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * The server's side of a {@link CsmBlockPacket} that changes a tile entity. On the server thread
 * it checks that the player may ({@link #mayApply}) and that the block has a tile entity of the
 * right class, and only then calls {@link #apply}. A packet that fails either check is dropped
 * without a word.
 *
 * <p>Everything else in the packet is still what the client chose to send: {@link #apply} has to
 * check its actions and numbers.</p>
 *
 * @param <P> the packet
 * @param <T> what the tile entity has to be, a class or an interface
 *
 * @since 2026.12
 */
public abstract class CsmBlockPacketHandler<P extends CsmBlockPacket, T>
    implements IMessageHandler<P, IMessage> {

  private final Class<T> tileClass;

  /**
   * Constructs a handler. A subclass needs a public constructor with no arguments, for Forge.
   *
   * @param tileClass what the tile entity has to be
   */
  protected CsmBlockPacketHandler(Class<T> tileClass) {
    this.tileClass = tileClass;
  }

  @Override
  public final IMessage onMessage(P packet, MessageContext ctx) {
    EntityPlayerMP player = ctx.getServerHandler().player;
    player.server.addScheduledTask(() -> handle(player, packet));
    return null;
  }

  private void handle(EntityPlayerMP player, P packet) {
    if (!mayApply(player, packet)) {
      return;
    }
    TileEntity tile = player.world.getTileEntity(packet.getPos());
    if (tileClass.isInstance(tile)) {
      apply(player, tileClass.cast(tile), packet);
    }
  }

  /**
   * Whether the player may do what the packet asks. {@link CsmPacketUtils#mayEdit} unless
   * overridden; an override must check reach too, or a packet could load a far off chunk.
   *
   * @param player the player who sent it
   * @param packet the packet
   *
   * @return {@code true} to go on
   */
  protected boolean mayApply(EntityPlayerMP player, P packet) {
    return CsmPacketUtils.mayEdit(player, packet.getPos());
  }

  /**
   * Does what the packet asks. Called on the server thread.
   *
   * @param player the player who sent it
   * @param tile   the tile entity it is about
   * @param packet the packet
   */
  protected abstract void apply(EntityPlayerMP player, T tile, P packet);
}

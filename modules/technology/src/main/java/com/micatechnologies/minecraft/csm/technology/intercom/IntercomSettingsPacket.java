package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacket;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Client to server: an intercom's settings as its screen now has them.
 *
 * @since 2026.12
 */
public class IntercomSettingsPacket extends CsmBlockPacket {

  private IntercomSettings settings = IntercomSettings.DEFAULT;

  public IntercomSettingsPacket() {
    // Required by Forge
  }

  IntercomSettingsPacket(BlockPos pos, IntercomSettings settings) {
    super(pos);
    this.settings = settings;
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    super.fromBytes(buf);
    settings = IntercomSettings.read(buf);
  }

  @Override
  public void toBytes(ByteBuf buf) {
    super.toBytes(buf);
    settings.write(buf);
  }

  /** Server side, on the server thread; {@link IntercomServer} checks the player may. */
  public static class Handler implements IMessageHandler<IntercomSettingsPacket, IMessage> {

    @Override
    public IMessage onMessage(IntercomSettingsPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      player.server.addScheduledTask(
          () -> IntercomServer.onSettings(player, message.getPos(), message.settings));
      return null;
    }
  }
}

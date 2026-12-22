package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * Changes the settings of a built run, from the planner's screen opened on it: any cell of the
 * run and the options wanted. The server checks the player holds a planner, is in reach and may
 * edit every cell ({@link EscalatorRuns#change}).
 *
 * @version 1.0
 * @since 2026.12
 */
public class EscalatorChangePacket implements IMessage {

  private BlockPos cell;
  private int options;

  public EscalatorChangePacket() {
  }

  public EscalatorChangePacket(BlockPos cell, EscalatorOptions options) {
    this.cell = cell;
    this.options = options.pack();
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    cell = BlockPos.fromLong(buf.readLong());
    options = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(cell.toLong());
    buf.writeInt(options);
  }

  public static class Handler implements IMessageHandler<EscalatorChangePacket, IMessage> {

    @Override
    public IMessage onMessage(EscalatorChangePacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      if (message.cell != null) {
        player.server.addScheduledTask(() -> handle(player, message));
      }
      return null;
    }
  }

  private static void handle(EntityPlayerMP player, EscalatorChangePacket m) {
    ItemStack held = ItemEscalatorPlanner.held(player);
    EscalatorOptions options = EscalatorOptions.unpack(m.options);
    if (!player.capabilities.allowEdit || held.isEmpty() || options == null) {
      return;
    }
    RunPlan.Problem problem = CsmPacketUtils.canPlayerReach(player, m.cell)
        ? EscalatorRuns.change(player.world, m.cell, options,
            EscalatorRuns.probe(player.world, player, held))
        : new RunPlan.Problem("csm.escalator.err.change_reach", null);
    TextComponentTranslation text = problem != null
        ? new TextComponentTranslation(problem.key, problem.args)
        : new TextComponentTranslation("csm.escalator.changed");
    text.getStyle().setColor(problem != null ? TextFormatting.RED : TextFormatting.GREEN);
    player.sendStatusMessage(text, true);
  }
}

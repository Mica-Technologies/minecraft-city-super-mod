package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/**
 * The planner screen's Build: the two landings and the packed options. Fixed size (two longs and
 * an int), so nothing is allocated from what the client claims. The server trusts none of it:
 * the player must hold a planner whose first landing is the one sent, be able to edit blocks and
 * stand within reach of a landing; the options must unpack (every choice a value that exists,
 * and a slope and speed its kind may have: no steep walkway, no express escalator); the plan is
 * made and checked against the world again (every cell loaded, never loaded to look, and
 * editable by this player); a survival player must carry the modules; and a block place event is
 * posted for every cell, so a claim or another protection can refuse the run. The Building module's
 * channel.
 *
 * @version 1.0
 * @since 2026.12
 */
public class EscalatorBuildPacket implements IMessage {

  private BlockPos first;
  private BlockPos second;
  private int options;

  public EscalatorBuildPacket() {
  }

  public EscalatorBuildPacket(BlockPos first, BlockPos second, EscalatorOptions options) {
    this.first = first;
    this.second = second;
    this.options = options.pack();
  }

  @Override
  public void fromBytes(ByteBuf buf) {
    first = BlockPos.fromLong(buf.readLong());
    second = BlockPos.fromLong(buf.readLong());
    options = buf.readInt();
  }

  @Override
  public void toBytes(ByteBuf buf) {
    buf.writeLong(first.toLong());
    buf.writeLong(second.toLong());
    buf.writeInt(options);
  }

  /** The planner the player holds whose first landing is {@code first}, or {@code null}. */
  @Nullable
  static ItemStack heldPlanner(EntityPlayerMP player, BlockPos first) {
    for (EnumHand hand : EnumHand.values()) {
      ItemStack s = player.getHeldItem(hand);
      if (s.getItem() instanceof ItemEscalatorPlanner
          && first.equals(ItemEscalatorPlanner.first(s))) {
        return s;
      }
    }
    return null;
  }

  public static class Handler implements IMessageHandler<EscalatorBuildPacket, IMessage> {

    @Override
    public IMessage onMessage(EscalatorBuildPacket message, MessageContext ctx) {
      EntityPlayerMP player = ctx.getServerHandler().player;
      if (message.first == null || message.second == null) {
        return null;
      }
      player.server.addScheduledTask(() -> handle(player, message));
      return null;
    }
  }

  private static void handle(EntityPlayerMP player, EscalatorBuildPacket m) {
    if (!player.capabilities.allowEdit) {
      return;
    }
    ItemStack held = heldPlanner(player, m.first);
    if (held == null) {
      return;
    }
    EscalatorOptions options = EscalatorOptions.unpack(m.options);
    if (options == null) {
      return;
    }
    RunPlan plan = EscalatorPlanner.plan(m.first, m.second, options);
    if (plan.ok() && !reaches(player, plan)) {
      say(player, new TextComponentTranslation("csm.escalator.err.reach"));
      return;
    }
    RunPlan.Problem problem = EscalatorPlanner.check(plan,
        EscalatorRuns.probe(player.world, player, held));
    if (problem != null) {
      say(player, new TextComponentTranslation(problem.key, problem.args));
      return;
    }
    int need = plan.cells().size();
    if (!player.capabilities.isCreativeMode) {
      int have = EscalatorRuns.modulesCarried(player);
      if (have < need) {
        say(player, new TextComponentTranslation("csm.escalator.err.modules", need, have));
        return;
      }
    }
    EnumHand hand = player.getHeldItemMainhand() == held ? EnumHand.MAIN_HAND : EnumHand.OFF_HAND;
    for (RunPlan.Cell cell : plan.cells()) {
      if (ForgeEventFactory.onPlayerBlockPlace(player,
          BlockSnapshot.getBlockSnapshot(player.world, cell.pos), EnumFacing.UP, hand)
          .isCanceled()) {
        say(player, new TextComponentTranslation("csm.escalator.err.protected",
            EscalatorPlanner.fmt(cell.pos)));
        return;
      }
    }
    EscalatorRuns.build(player.world, player, plan);
    ItemEscalatorPlanner.clear(held);
    TextComponentTranslation done = new TextComponentTranslation("csm.escalator.built",
        new TextComponentTranslation("gui.csm.escalator.type." + options.kind().key()),
        plan.length() + 1, plan.rise());
    done.getStyle().setColor(TextFormatting.GREEN);
    player.sendStatusMessage(done, false);
  }

  /** Anywhere along the run will do: a long one is all loaded only from near its middle. */
  private static boolean reaches(EntityPlayerMP player, RunPlan plan) {
    for (RunPlan.Cell cell : plan.cells()) {
      if (CsmPacketUtils.canPlayerReach(player, cell.pos)) {
        return true;
      }
    }
    return false;
  }

  private static void say(EntityPlayerMP player, TextComponentTranslation text) {
    text.getStyle().setColor(TextFormatting.RED);
    player.sendStatusMessage(text, false);
  }
}

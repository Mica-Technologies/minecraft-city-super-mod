package com.micatechnologies.minecraft.csm.technology.school;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server side of {@link BellScheduleUpdatePacket}: on the main thread, for a player within reach
 * of a loaded controller, saves the schedule (if the player may edit the block) or rings the tone
 * (which anybody may, as they may press a button). A ring now is held to one every two seconds a
 * controller, so a held button cannot flood the players round it with sounds.
 *
 * @since 2026.10
 */
public class BellScheduleUpdateHandler
    extends CsmBlockPacketHandler<BellScheduleUpdatePacket, TileEntityBellController> {

  private static final long RING_COOLDOWN_TICKS = 40L;

  public BellScheduleUpdateHandler() {
    super(TileEntityBellController.class);
  }

  @Override
  protected boolean mayApply(EntityPlayerMP player, BellScheduleUpdatePacket packet) {
    return packet.getAction() == BellScheduleUpdatePacket.SAVE
        ? CsmPacketUtils.mayEdit(player, packet.getPos())
        : CsmPacketUtils.canPlayerReach(player, packet.getPos());
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityBellController controller,
      BellScheduleUpdatePacket packet) {
    if (packet.getAction() == BellScheduleUpdatePacket.SAVE) {
      controller.setSchedule(new BellSchedule(packet.getEntries()));
    } else if (packet.getAction() == BellScheduleUpdatePacket.RING) {
      long now = player.world.getTotalWorldTime();
      if (now - controller.lastRingNow >= RING_COOLDOWN_TICKS || now < controller.lastRingNow) {
        controller.lastRingNow = now;
        BellTone tone = packet.getRingTone();
        controller.ring(tone, tone.speaks() ? firstAnnouncement(controller) : "");
      }
    }
  }

  /** The text of the controller's first announcement, for an announcement rung now. */
  private static String firstAnnouncement(TileEntityBellController controller) {
    for (BellSchedule.Entry e : controller.getSchedule().getEntries()) {
      if (e.getTone().speaks() && !e.getText().isEmpty()) {
        return e.getText();
      }
    }
    return "";
  }
}

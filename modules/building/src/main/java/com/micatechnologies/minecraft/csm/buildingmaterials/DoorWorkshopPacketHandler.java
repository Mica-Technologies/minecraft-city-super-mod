package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a {@link DoorWorkshopPacket} on the server.
 *
 * <p>The conventions every CSM packet follows (see "Network safety" in
 * {@code assets/docs/PERFORMANCE_AND_SECURITY.md}): the work is scheduled onto the server thread,
 * the player must be able to reach the workshop, and must have its screen open -- the container
 * they are looking at must be this very workshop's. Materials come from the slots, never from the
 * packet, a player in creative uses nothing up, and the settings are clamped as they are
 * built.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class DoorWorkshopPacketHandler
    extends CsmBlockPacketHandler<DoorWorkshopPacket, TileEntityDoorWorkshop> {

  public DoorWorkshopPacketHandler() {
    super(TileEntityDoorWorkshop.class);
  }

  @Override
  protected boolean mayApply(EntityPlayerMP player, DoorWorkshopPacket message) {
    return CsmPacketUtils.canPlayerReach(player, message.getPos())
        && player.openContainer instanceof ContainerDoorWorkshop;
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityDoorWorkshop workshop,
      DoorWorkshopPacket message) {
    if (((ContainerDoorWorkshop) player.openContainer).getWorkshop() != workshop) {
      return;
    }
    boolean creative = player.capabilities.isCreativeMode;
    switch (message.getAction()) {
      case DoorWorkshopPacket.COPY:
        workshop.copy();
        break;
      case DoorWorkshopPacket.LOAD:
        workshop.loadDesign(message.getIndex());
        break;
      case DoorWorkshopPacket.DELETE:
        workshop.deleteDesign(message.getIndex());
        break;
      default:
        workshop.setBehaviour(message.getSettings());
        if (message.getAction() == DoorWorkshopPacket.MAKE) {
          workshop.make(creative);
        } else if (message.getAction() == DoorWorkshopPacket.MAKE_ALL) {
          workshop.makeAll(creative);
        } else if (message.getAction() == DoorWorkshopPacket.APPLY) {
          workshop.apply();
        } else if (message.getAction() == DoorWorkshopPacket.SAVE) {
          workshop.saveDesign(message.getName());
        }
    }
    player.openContainer.detectAndSendChanges();
  }
}

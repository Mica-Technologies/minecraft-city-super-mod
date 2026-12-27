package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for signal head configuration packets. Validates the tile entity and
 * applies the requested property change by calling the corresponding getNext*() method.
 */
public class SignalHeadConfigPacketHandler
    extends CsmBlockPacketHandler<SignalHeadConfigPacket, TileEntityTrafficSignalHead> {

  public SignalHeadConfigPacketHandler() {
    super(TileEntityTrafficSignalHead.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalHead signalHead,
      SignalHeadConfigPacket packet) {
    SignalHeadConfigAction action = packet.getAction(SignalHeadConfigAction.values());
    if (action == null) {
      return;
    }
    switch (action) {
      case CYCLE_BODY_COLOR:
        signalHead.getNextBodyPaintColor();
        break;
      case CYCLE_DOOR_COLOR:
        signalHead.getNextDoorPaintColor();
        break;
      case CYCLE_VISOR_COLOR:
        signalHead.getNextVisorPaintColor();
        break;
      case CYCLE_VISOR_TYPE:
        signalHead.getNextVisorType();
        break;
      case CYCLE_BODY_TILT:
        signalHead.getNextBodyTilt();
        break;
      case CYCLE_BULB_STYLE:
        signalHead.getNextBulbStyle();
        break;
      case CYCLE_BULB_TYPE:
        signalHead.getNextBulbType();
        break;
      case CYCLE_ALTERNATE_FLASH:
        signalHead.getNextFlashPattern();
        break;
      case TOGGLE_AGING:
        signalHead.toggleAging();
        break;
      case TOGGLE_HORIZONTAL:
        signalHead.toggleHorizontalFlip();
        break;
      case CYCLE_MOUNT_TYPE:
        signalHead.getNextMountType();
        break;
      case CYCLE_MOUNT_COLOR:
        signalHead.getNextMountColor();
        break;
      case CYCLE_BODY_STYLE:
        signalHead.getNextBodyStyle();
        break;
      case CLEAR_VISIBILITY_AREA:
        if (signalHead.hasVisibilityArea()) {
          signalHead.setVisibilityArea(null);
        }
        break;
      case CYCLE_BODY_PITCH:
        signalHead.getNextBodyPitch();
        break;
      case TOGGLE_VISOR_TILT:
        signalHead.toggleVisorsLevel();
        break;
    }
  }
}

package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link SignalHeadSectionConfigPacket}. Validates the tile entity and
 * the requested section index, then dispatches to the matching per-section mutator on the
 * signal head tile entity.
 */
public class SignalHeadSectionConfigPacketHandler
    extends CsmBlockPacketHandler<SignalHeadSectionConfigPacket, TileEntityTrafficSignalHead> {

  public SignalHeadSectionConfigPacketHandler() {
    super(TileEntityTrafficSignalHead.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityTrafficSignalHead signalHead,
      SignalHeadSectionConfigPacket packet) {
    SignalHeadSectionConfigAction action =
        CsmPacketUtils.enumAt(SignalHeadSectionConfigAction.values(), packet.getActionOrdinal());
    if (action == null) {
      return;
    }
    int sectionIndex = packet.getSectionIndex();
    if (sectionIndex < 0 || sectionIndex >= signalHead.getSectionCount()) {
      return;
    }

    switch (action) {
      case CYCLE_BODY_COLOR:
        signalHead.getNextBodyPaintColor(sectionIndex);
        break;
      case CYCLE_DOOR_COLOR:
        signalHead.getNextDoorPaintColor(sectionIndex);
        break;
      case CYCLE_VISOR_COLOR:
        signalHead.getNextVisorPaintColor(sectionIndex);
        break;
      case CYCLE_VISOR_TYPE:
        signalHead.getNextVisorType(sectionIndex);
        break;
      case CYCLE_BULB_STYLE:
        signalHead.getNextBulbStyle(sectionIndex);
        break;
      case CYCLE_BULB_TYPE:
        signalHead.getNextBulbType(sectionIndex);
        break;
      case CYCLE_BULB_AGING_STATE:
        signalHead.getNextBulbAgingState(sectionIndex);
        break;
      case CYCLE_BODY_STYLE:
        signalHead.getNextBodyStyle(sectionIndex);
        break;
      case TOGGLE_BULB_FLASHING:
        signalHead.toggleBulbFlashing(sectionIndex);
        break;
    }
  }
}

package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

public class LaneControlSignalConfigPacketHandler
        extends CsmBlockPacketHandler<LaneControlSignalConfigPacket, TileEntityLaneControlSignal> {

    public LaneControlSignalConfigPacketHandler() {
        super(TileEntityLaneControlSignal.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityLaneControlSignal lcsTe,
            LaneControlSignalConfigPacket packet) {
        LaneControlSignalConfigAction action =
                packet.getAction(LaneControlSignalConfigAction.values());
        if (action == null) {
            return;
        }
        switch (action) {
            case CYCLE_BODY_COLOR:
                lcsTe.getNextBodyPaintColor();
                break;
            case CYCLE_VISOR_COLOR:
                lcsTe.getNextVisorPaintColor();
                break;
            case CYCLE_VISOR_TYPE:
                lcsTe.getNextVisorType();
                break;
            case CYCLE_MOUNT_TYPE:
                lcsTe.getNextMountType();
                break;
            case CYCLE_BODY_TILT:
                lcsTe.getNextBodyTilt();
                break;
            case CYCLE_SIGNAL_TYPE:
                lcsTe.getNextSignalType();
                break;
        }
    }
}

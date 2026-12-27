package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for crosswalk signal config GUI packets. Applies the requested
 * action to the tile entity.
 */
public class CrosswalkConfigPacketHandler
        extends CsmBlockPacketHandler<CrosswalkConfigPacket, TileEntityCrosswalkSignalNew> {

    public CrosswalkConfigPacketHandler() {
        super(TileEntityCrosswalkSignalNew.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityCrosswalkSignalNew cwTe,
            CrosswalkConfigPacket packet) {
        CrosswalkConfigAction action = packet.getAction(CrosswalkConfigAction.values());
        if (action == null) {
            return;
        }
        switch (action) {
            case CYCLE_BODY_COLOR:
                cwTe.getNextBodyPaintColor();
                break;
            case CYCLE_VISOR_COLOR:
                cwTe.getNextVisorPaintColor();
                break;
            case CYCLE_VISOR_TYPE:
                cwTe.getNextVisorType();
                break;
            case CYCLE_MOUNT_TYPE:
                cwTe.getNextMountType();
                break;
            case CYCLE_BODY_TILT:
                cwTe.getNextBodyTilt();
                break;
            case CYCLE_BULB_TYPE:
                cwTe.getNextBulbType();
                break;
        }
    }
}

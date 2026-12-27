package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import net.minecraft.entity.player.EntityPlayerMP;

public class BlankoutBoxConfigPacketHandler
        extends CsmBlockPacketHandler<BlankoutBoxConfigPacket, TileEntityBlankoutBox> {

    public BlankoutBoxConfigPacketHandler() {
        super(TileEntityBlankoutBox.class);
    }

    @Override
    protected void apply(EntityPlayerMP player, TileEntityBlankoutBox boTe,
            BlankoutBoxConfigPacket packet) {
        BlankoutBoxConfigAction action = packet.getAction(BlankoutBoxConfigAction.values());
        if (action == null) {
            return;
        }
        switch (action) {
            case CYCLE_BODY_COLOR:
                boTe.getNextBodyPaintColor();
                break;
            case CYCLE_VISOR_COLOR:
                boTe.getNextVisorPaintColor();
                break;
            case CYCLE_VISOR_TYPE:
                boTe.getNextVisorType();
                break;
            case CYCLE_MOUNT_TYPE:
                boTe.getNextMountType();
                break;
            case CYCLE_BODY_TILT:
                boTe.getNextBodyTilt();
                break;
            case CYCLE_SIGN_TYPE:
                boTe.getNextBlankoutType();
                break;
            case CYCLE_SIGNAL_COLOR:
                player.world.setBlockState( packet.getPos(),
                        player.world.getBlockState( packet.getPos() )
                                .cycleProperty( AbstractBlockControllableSignal.COLOR ) );
                break;
        }
    }
}

package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Network packet for crosswalk signal config GUI actions. Sent from client to server
 * when a config button is clicked.
 */
public class CrosswalkConfigPacket extends CsmBlockActionPacket {

    /** For Forge. */
    public CrosswalkConfigPacket() {
    }

    public CrosswalkConfigPacket(BlockPos pos, int actionOrdinal) {
        super(pos, actionOrdinal);
    }
}

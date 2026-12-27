package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

public class LaneControlSignalConfigPacket extends CsmBlockActionPacket {

    /** For Forge. */
    public LaneControlSignalConfigPacket() {
    }

    public LaneControlSignalConfigPacket(BlockPos pos, int actionOrdinal) {
        super(pos, actionOrdinal);
    }
}

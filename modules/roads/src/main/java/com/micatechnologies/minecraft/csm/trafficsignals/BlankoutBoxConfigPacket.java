package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

public class BlankoutBoxConfigPacket extends CsmBlockActionPacket {

    /** For Forge. */
    public BlankoutBoxConfigPacket() {
    }

    public BlankoutBoxConfigPacket(BlockPos pos, int actionOrdinal) {
        super(pos, actionOrdinal);
    }
}

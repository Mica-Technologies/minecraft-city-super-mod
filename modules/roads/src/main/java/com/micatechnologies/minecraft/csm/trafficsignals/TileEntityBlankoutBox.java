package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractTileEntitySignalCabinet;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxType;
import net.minecraft.nbt.NBTTagCompound;

public class TileEntityBlankoutBox extends AbstractTileEntitySignalCabinet {

    private static final String NBT_BLANKOUT_TYPE = "boT";

    private BlankoutBoxType blankoutType = BlankoutBoxType.DONT_WALK;

    @Override
    public void readNBT( NBTTagCompound compound ) {
        super.readNBT( compound );
        blankoutType = BlankoutBoxType.fromNBT( compound.getInteger( NBT_BLANKOUT_TYPE ) );
    }

    @Override
    public NBTTagCompound writeNBT( NBTTagCompound compound ) {
        compound.setInteger( NBT_BLANKOUT_TYPE, blankoutType.toNBT() );
        return super.writeNBT( compound );
    }

    public BlankoutBoxType getBlankoutType() {
        return blankoutType;
    }

    public BlankoutBoxType getNextBlankoutType() {
        blankoutType = blankoutType.getNextType();
        syncToClients();
        return blankoutType;
    }
}

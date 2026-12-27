package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractTileEntitySignalCabinet;
import net.minecraft.nbt.NBTTagCompound;

public class TileEntityLaneControlSignal extends AbstractTileEntitySignalCabinet {

    private static final String NBT_SIGNAL_TYPE = "sT";

    private LaneControlSignalType signalType = LaneControlSignalType.OFF;

    @Override
    public void readNBT(NBTTagCompound compound) {
        super.readNBT(compound);
        signalType = LaneControlSignalType.fromNBT(compound.getInteger(NBT_SIGNAL_TYPE));
    }

    @Override
    public NBTTagCompound writeNBT(NBTTagCompound compound) {
        compound.setInteger(NBT_SIGNAL_TYPE, signalType.toNBT());
        return super.writeNBT(compound);
    }

    public LaneControlSignalType getSignalType() {
        return signalType;
    }

    /**
     * Sets the aspect shown, which is how a lane control controller drives this signal.
     *
     * <p>Writes nothing and syncs nothing when the aspect is already the one asked for: a
     * controller pushes to its whole group on a timer, so without that check every signal in a
     * city would send an update packet several times a second forever.</p>
     *
     * @param type the aspect to show
     */
    public void setSignalType(LaneControlSignalType type) {
        if (type == null || type == signalType) {
            return;
        }
        signalType = type;
        syncToClients();
    }

    public LaneControlSignalType getNextSignalType() {
        signalType = signalType.getNextType();
        syncToClients();
        return signalType;
    }
}

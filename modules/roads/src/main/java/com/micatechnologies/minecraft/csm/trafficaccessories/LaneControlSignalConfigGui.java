package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficsignals.AbstractDeviceConfigGui;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class LaneControlSignalConfigGui extends AbstractDeviceConfigGui {

    private static final String[] LABELS = {
            "Body Color",
            "Visor Color",
            "Visor Type",
            "Mount Type",
            "Body Tilt",
            "Signal Type"
    };

    private final TileEntityLaneControlSignal tileEntity;
    private final BlockPos blockPos;

    public LaneControlSignalConfigGui(TileEntityLaneControlSignal tileEntity) {
        super("Lane Control Signal Configuration", LABELS, 2, 160);
        this.tileEntity = tileEntity;
        this.blockPos = tileEntity.getPos();
    }

    @Override
    protected String getCurrentValue(int actionOrdinal) {
        if (actionOrdinal >= LaneControlSignalConfigAction.values().length) return "N/A";

        switch (LaneControlSignalConfigAction.values()[actionOrdinal]) {
            case CYCLE_BODY_COLOR:
                return tileEntity.getBodyColor().getFriendlyName();
            case CYCLE_VISOR_COLOR:
                return tileEntity.getVisorColor().getFriendlyName();
            case CYCLE_VISOR_TYPE:
                return tileEntity.getVisorType().getFriendlyName();
            case CYCLE_MOUNT_TYPE:
                return tileEntity.getMountType().getFriendlyName();
            case CYCLE_BODY_TILT:
                return tileEntity.getBodyTilt().getFriendlyName();
            case CYCLE_SIGNAL_TYPE:
                return tileEntity.getSignalType().getFriendlyName();
            default:
                return "N/A";
        }
    }

    @Override
    protected void sendAction(int setting) {
        CsmRoads.NETWORK.sendToServer(new LaneControlSignalConfigPacket(blockPos, setting));
    }
}

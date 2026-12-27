package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly( Side.CLIENT )
public class BlankoutBoxConfigGui extends AbstractDeviceConfigGui {

    private static final String[] LABELS = {
            "Body Color",
            "Visor Color",
            "Visor Type",
            "Mount Type",
            "Body Tilt",
            "Sign Type",
            "Signal State"
    };

    private static final String[] SIGNAL_COLOR_NAMES = { "Red", "Yellow", "Green", "Off" };

    private final TileEntityBlankoutBox tileEntity;
    private final BlockPos blockPos;

    public BlankoutBoxConfigGui(TileEntityBlankoutBox tileEntity) {
        super("Blankout Box Configuration", LABELS, 2, 160);
        this.tileEntity = tileEntity;
        this.blockPos = tileEntity.getPos();
    }

    @Override
    protected String getCurrentValue( int actionOrdinal ) {
        if ( actionOrdinal >= BlankoutBoxConfigAction.values().length ) return "N/A";

        switch ( BlankoutBoxConfigAction.values()[ actionOrdinal ] ) {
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
            case CYCLE_SIGN_TYPE:
                return tileEntity.getBlankoutType().getFriendlyName();
            case CYCLE_SIGNAL_COLOR: {
                IBlockState state = tileEntity.getWorld().getBlockState( blockPos );
                if ( !state.getPropertyKeys()
                        .contains( AbstractBlockControllableSignal.COLOR ) ) {
                    return "N/A";
                }
                return SIGNAL_COLOR_NAMES[ state.getValue(
                        AbstractBlockControllableSignal.COLOR ) ];
            }
            default:
                return "N/A";
        }
    }

    @Override
    protected void sendAction(int setting) {
        CsmRoads.NETWORK.sendToServer(new BlankoutBoxConfigPacket(blockPos, setting));
    }
}

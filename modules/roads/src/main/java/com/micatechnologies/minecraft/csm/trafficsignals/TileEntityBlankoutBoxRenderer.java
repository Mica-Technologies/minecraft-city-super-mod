package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxTextureMap;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.BlankoutBoxType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;

public class TileEntityBlankoutBoxRenderer
        extends AbstractSignalCabinetRenderer<TileEntityBlankoutBox> {

    /**
     * The display face's atlas UVs, {@code [blankout type ordinal][on ? 1 : 0]}, resolved once
     * rather than allocated by {@link BlankoutBoxTextureMap#getAtlasUV(int)} every frame. Read
     * only; never handed out.
     */
    private static final float[][][] FACE_UVS = new float[ BlankoutBoxType.values().length ][][];

    static {
        for ( BlankoutBoxType type : BlankoutBoxType.values() ) {
            FACE_UVS[ type.ordinal() ] = new float[][]{
                    BlankoutBoxTextureMap.getAtlasUV(
                            BlankoutBoxTextureMap.getAtlasIndex( type, false ) ),
                    BlankoutBoxTextureMap.getAtlasUV(
                            BlankoutBoxTextureMap.getAtlasIndex( type, true ) ) };
        }
    }

    public TileEntityBlankoutBoxRenderer() {
        super( BlankoutBoxTextureMap.ATLAS_TEXTURE );
    }

    @Override
    protected EnumFacing getFacing( IBlockState state ) {
        return state.getBlock() instanceof BlockBlankoutBox
                ? state.getValue( BlockBlankoutBox.FACING ) : null;
    }

    @Override
    protected float[] getFaceUv( TileEntityBlankoutBox te, IBlockState state,
            float partialTicks ) {
        BlankoutBoxType type = te.getBlankoutType();
        boolean flashOn = ( CsmRenderUtils.gameMillis( te.getWorld(), partialTicks )
                % 1000L ) < 500L;
        boolean on = isOn( type, state.getValue( AbstractBlockControllableSignal.COLOR ),
                flashOn );
        return FACE_UVS[ type.ordinal() ][ on ? 1 : 0 ];
    }

    /** Whether a legend is lit for the signal colour its box shows. */
    static boolean isOn( BlankoutBoxType type, int color, boolean flashOn ) {
        switch ( type ) {
            // No-turn blankouts: ON during ped/protected phases (GREEN), OFF otherwise
            case NO_LEFT_TURN:
            case NO_RIGHT_TURN:
                return color == AbstractBlockControllableSignal.SIGNAL_GREEN
                        || color == AbstractBlockControllableSignal.SIGNAL_YELLOW;
            // These legends have no controller logic of their own — the signal color, set by hand
            // with the config tool or the GUI, is what drives them: GREEN lit, YELLOW flashing
            // (the usual look for an active train warning), RED / OFF dark.
            case NO_U_TURN:
            case TRAIN:
                return color == AbstractBlockControllableSignal.SIGNAL_GREEN
                        || color == AbstractBlockControllableSignal.SIGNAL_YELLOW && flashOn;
            // Dont-walk / Do-not-enter: inverted pedestrian mapping
            default:
                return color == AbstractBlockControllableSignal.SIGNAL_RED
                        || color == AbstractBlockControllableSignal.SIGNAL_YELLOW && flashOn;
        }
    }
}

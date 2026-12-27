package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficsignals.AbstractSignalCabinetRenderer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;

public class TileEntityLaneControlSignalRenderer
        extends AbstractSignalCabinetRenderer<TileEntityLaneControlSignal> {

    /**
     * The aspect's atlas UVs by {@link LaneControlSignalType} ordinal, resolved once rather than
     * allocated by {@link LaneControlSignalTextureMap#getAtlasUV} every frame. Read only; never
     * handed out.
     */
    private static final float[][] FACE_UVS = new float[LaneControlSignalType.values().length][];

    static {
        for (LaneControlSignalType type : LaneControlSignalType.values()) {
            FACE_UVS[type.ordinal()] = LaneControlSignalTextureMap.getAtlasUV(type);
        }
    }

    public TileEntityLaneControlSignalRenderer() {
        super(LaneControlSignalTextureMap.ATLAS_TEXTURE);
    }

    @Override
    protected EnumFacing getFacing(IBlockState state) {
        return state.getBlock() instanceof BlockLaneControlSignal
                ? state.getValue(BlockHorizontal.FACING) : null;
    }

    @Override
    protected float[] getFaceUv(TileEntityLaneControlSignal te, IBlockState state,
            float partialTicks) {
        return FACE_UVS[te.getSignalType().ordinal()];
    }
}

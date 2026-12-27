package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPoleDiagonal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * How a crosswalk signal, blankout box or lane control signal is mounted when it is placed.
 *
 * @since 2026.12
 */
public final class SignalCabinetMounting {

    private SignalCabinetMounting() {
    }

    /**
     * Detects the appropriate mount type based on adjacent solid blocks. Checks behind, left,
     * and right relative to the signal's facing direction. Priority: REAR > LEFT > RIGHT > BASE.
     */
    public static CrosswalkMountType detectMountType( World worldIn, BlockPos pos,
            EnumFacing facing ) {
        // "Behind" = opposite of facing (the back of the signal housing)
        if ( isAttachableBlock( worldIn, pos.offset( facing.getOpposite() ) ) ) {
            return CrosswalkMountType.REAR;
        }
        // "Left" = CW rotation of facing (viewer's left when looking at the signal face)
        if ( isAttachableBlock( worldIn, pos.offset( facing.rotateY() ) ) ) {
            return CrosswalkMountType.LEFT;
        }
        // "Right" = CCW rotation of facing (viewer's right)
        if ( isAttachableBlock( worldIn, pos.offset( facing.rotateYCCW() ) ) ) {
            return CrosswalkMountType.RIGHT;
        }
        return CrosswalkMountType.BASE;
    }

    /**
     * Checks whether a block at the given position is suitable for mounting (solid, opaque,
     * or a traffic pole).
     */
    private static boolean isAttachableBlock( World worldIn, BlockPos pos ) {
        IBlockState adjState = worldIn.getBlockState( pos );
        return adjState.isFullCube() || adjState.isOpaqueCube()
                || adjState.getBlock() instanceof AbstractBlockTrafficPole
                || adjState.getBlock() instanceof AbstractBlockTrafficPoleDiagonal;
    }
}

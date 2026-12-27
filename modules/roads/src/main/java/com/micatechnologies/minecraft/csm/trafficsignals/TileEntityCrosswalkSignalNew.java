package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkBulbType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkCountdown;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.CrosswalkVisorType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.LegacyNbt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Tile entity for the new custom-rendered crosswalk signals. Combines customization fields (body
 * color, visor color/type, mount type, body tilt) with the {@link CrosswalkCountdown}.
 */
public class TileEntityCrosswalkSignalNew extends AbstractTickableTileEntity {

    // region Customization Fields

    private TrafficSignalBodyColor bodyColor = TrafficSignalBodyColor.FLAT_BLACK;
    private TrafficSignalBodyColor visorColor = TrafficSignalBodyColor.FLAT_BLACK;
    private CrosswalkVisorType visorType = CrosswalkVisorType.NONE;
    private CrosswalkMountType mountType = CrosswalkMountType.BASE;
    private TrafficSignalBodyTilt bodyTilt = TrafficSignalBodyTilt.NONE;
    private CrosswalkBulbType bulbType = CrosswalkBulbType.WORDED;
    private boolean powerLossOff = true;

    // endregion

    private final CrosswalkCountdown countdown = new CrosswalkCountdown();

    // region NBT Keys

    // Short-form NBT keys. LEGACY_* counterparts are retained solely for back-compat reads;
    // writeNBT emits only the short form.
    private static final String NBT_BODY_COLOR = "bC";
    private static final String LEGACY_NBT_BODY_COLOR = "bodyColor";
    private static final String NBT_VISOR_COLOR = "vC";
    private static final String LEGACY_NBT_VISOR_COLOR = "visorColor";
    private static final String NBT_VISOR_TYPE = "vT";
    private static final String LEGACY_NBT_VISOR_TYPE = "visorType";
    private static final String NBT_MOUNT_TYPE = "mT";
    private static final String LEGACY_NBT_MOUNT_TYPE = "mountType";
    private static final String NBT_BODY_TILT = "tlt";
    private static final String LEGACY_NBT_BODY_TILT = "bodyTilt";
    private static final String NBT_BULB_TYPE = "bT";
    private static final String LEGACY_NBT_BULB_TYPE = "bulbType";

    // endregion

    // region NBT Read/Write

    @Override
    public void readNBT( NBTTagCompound compound ) {
        bodyColor = TrafficSignalBodyColor.fromNBT(
            LegacyNbt.readInt( compound, NBT_BODY_COLOR, LEGACY_NBT_BODY_COLOR ) );
        visorColor = TrafficSignalBodyColor.fromNBT(
            LegacyNbt.readInt( compound, NBT_VISOR_COLOR, LEGACY_NBT_VISOR_COLOR ) );
        visorType = CrosswalkVisorType.fromNBT(
            LegacyNbt.readInt( compound, NBT_VISOR_TYPE, LEGACY_NBT_VISOR_TYPE ) );
        mountType = CrosswalkMountType.fromNBT(
            LegacyNbt.readInt( compound, NBT_MOUNT_TYPE, LEGACY_NBT_MOUNT_TYPE ) );
        bodyTilt = TrafficSignalBodyTilt.fromNBT(
            LegacyNbt.readInt( compound, NBT_BODY_TILT, LEGACY_NBT_BODY_TILT ) );
        bulbType = CrosswalkBulbType.fromNBT(
            LegacyNbt.readInt( compound, NBT_BULB_TYPE, LEGACY_NBT_BULB_TYPE ) );
        countdown.readNBT( compound );

        // Strip legacy long-form keys so the next save produces only short-form output
        compound.removeTag( LEGACY_NBT_BODY_COLOR );
        compound.removeTag( LEGACY_NBT_VISOR_COLOR );
        compound.removeTag( LEGACY_NBT_VISOR_TYPE );
        compound.removeTag( LEGACY_NBT_MOUNT_TYPE );
        compound.removeTag( LEGACY_NBT_BODY_TILT );
        compound.removeTag( LEGACY_NBT_BULB_TYPE );
    }

    @Override
    public NBTTagCompound writeNBT( NBTTagCompound compound ) {
        compound.setInteger( NBT_BODY_COLOR, bodyColor.toNBT() );
        compound.setInteger( NBT_VISOR_COLOR, visorColor.toNBT() );
        compound.setInteger( NBT_VISOR_TYPE, visorType.toNBT() );
        compound.setInteger( NBT_MOUNT_TYPE, mountType.toNBT() );
        compound.setInteger( NBT_BODY_TILT, bodyTilt.toNBT() );
        compound.setInteger( NBT_BULB_TYPE, bulbType.toNBT() );
        countdown.writeNBT( compound );
        return compound;
    }

    // endregion

    // region Render Distance

    @Override
    public double getMaxRenderDistanceSquared() {
        return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
    }

    /**
     * Returns a render bounding box covering the crosswalk body plus a 1-block margin on
     * every side (the signal geometry extends beyond the block cell for the visor and
     * body-tilt overhangs). This enables vanilla frustum culling — without it the TE falls
     * back to {@code INFINITE_EXTENT_AABB} and the TESR runs every frame regardless of
     * view direction.
     */
    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(
            pos.getX() - 1.0, pos.getY() - 1.0, pos.getZ() - 1.0,
            pos.getX() + 2.0, pos.getY() + 2.0, pos.getZ() + 2.0);
    }

    // endregion

    // region Customization Getters

    public TrafficSignalBodyColor getBodyColor() {
        return bodyColor;
    }

    public TrafficSignalBodyColor getVisorColor() {
        return visorColor;
    }

    public CrosswalkVisorType getVisorType() {
        return visorType;
    }

    public CrosswalkMountType getMountType() {
        return mountType;
    }

    public TrafficSignalBodyTilt getBodyTilt() {
        return bodyTilt;
    }

    public CrosswalkBulbType getBulbType() {
        return bulbType;
    }

    // endregion

    /** Saves a change made on the server and sends it to the clients. */
    private void syncToClients() {
        if ( world != null && !world.isRemote ) {
            markDirtySync( world, pos, true );
        }
    }

    // region Customization Setters (for migration)

    public void setBodyColor( TrafficSignalBodyColor color ) {
        this.bodyColor = color;
        syncToClients();
    }

    public void setVisorColor( TrafficSignalBodyColor color ) {
        this.visorColor = color;
        syncToClients();
    }

    public void setVisorType( CrosswalkVisorType type ) {
        this.visorType = type;
        syncToClients();
    }

    public void setMountType( CrosswalkMountType type ) {
        this.mountType = type;
        syncToClients();
    }

    public void setBodyTilt( TrafficSignalBodyTilt tilt ) {
        this.bodyTilt = tilt;
        syncToClients();
    }

    public void setBulbType( CrosswalkBulbType type ) {
        this.bulbType = type;
        syncToClients();
    }

    /**
     * Applies a bundle of appearance settings copied from another crosswalk signal, in one sync
     * rather than one per property. Carries the finish and the display format only: mount type
     * and body tilt describe where this particular signal sits rather than what it looks like,
     * so stamping them across an intersection would move every head, and they are deliberately
     * left alone (the vehicle head's clipboard omits its mount type and tilt for the same
     * reason).
     *
     * <p>The display format is ignored on a single (16-inch) signal, whose symbol display is
     * fixed — the same guard the config GUI applies by disabling that button.</p>
     *
     * @param bodyColor  the body paint color to apply
     * @param visorColor the visor paint color to apply
     * @param visorType  the visor type to apply
     * @param bulbType   the display format to apply, on a double (12-inch) signal only
     * @param isDouble   whether this signal is the double (12-inch) type
     */
    public void applyCopiedAppearance( TrafficSignalBodyColor bodyColor,
            TrafficSignalBodyColor visorColor, CrosswalkVisorType visorType,
            CrosswalkBulbType bulbType, boolean isDouble ) {
        this.bodyColor = bodyColor;
        this.visorColor = visorColor;
        this.visorType = visorType;
        if ( isDouble ) {
            this.bulbType = bulbType;
        }
        syncToClients();
    }

    public void setLearnedClearanceTicks( int ticks ) {
        countdown.setLearnedTicks( ticks );
        syncToClients();
    }

    // endregion

    // region Customization Cycling (for config tool)

    public TrafficSignalBodyColor getNextBodyPaintColor() {
        bodyColor = bodyColor.getNextColor();
        syncToClients();
        return bodyColor;
    }

    public TrafficSignalBodyColor getNextVisorPaintColor() {
        visorColor = visorColor.getNextColor();
        syncToClients();
        return visorColor;
    }

    public CrosswalkVisorType getNextVisorType() {
        visorType = visorType.getNextVisorType();
        syncToClients();
        return visorType;
    }

    public CrosswalkMountType getNextMountType() {
        mountType = mountType.getNextMountType();
        syncToClients();
        return mountType;
    }

    public TrafficSignalBodyTilt getNextBodyTilt() {
        bodyTilt = bodyTilt.getNextTilt();
        syncToClients();
        return bodyTilt;
    }

    public CrosswalkBulbType getNextBulbType() {
        bulbType = bulbType.getNextBulbType();
        syncToClients();
        return bulbType;
    }

    // endregion

    // region Power Loss

    public boolean isPowerLossOff() {
        return powerLossOff;
    }

    public void setPowerLossOff( boolean powerLossOff ) {
        this.powerLossOff = powerLossOff;
    }

    // endregion

    // region Countdown

    public int getCurrentCountdown() {
        return countdown.getSeconds();
    }

    public boolean hasLearnedTiming() {
        return countdown.hasLearnedTiming();
    }

    @Override
    public boolean doClientTick() {
        return false;
    }

    @Override
    public boolean pauseTicking() {
        return false;
    }

    @Override
    public long getTickRate() {
        return 1;
    }

    @Override
    public void onTick() {
        if ( world == null || world.isRemote ) {
            return;
        }

        IBlockState state = world.getBlockState( pos );
        if ( !( state.getBlock() instanceof AbstractBlockControllableSignal ) ) {
            return;
        }

        if ( countdown.tick( state.getValue( AbstractBlockControllableSignal.COLOR ),
                world.getTotalWorldTime() ) ) {
            markDirtySync( world, pos, true );
        }
    }

    // endregion


    /**
     * No baked model reads this tile entity -- only its special renderer, which reads it every
     * frame -- so a sync never needs the chunk section rebuilt.
     */
    @Override
    protected long getBakedModelKey() {
        return 0L;
    }
}

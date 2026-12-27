package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockTrafficLightMountKit;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;

/**
 * The big square sign cabinet that the blankout box and the lane control signal both are: its
 * housing, visor, mount and tilt. What its face shows is the subclass's own.
 *
 * @since 2026.12
 */
public abstract class AbstractTileEntitySignalCabinet extends AbstractTileEntity {

    private static final String NBT_BODY_COLOR = "bC";
    private static final String NBT_VISOR_COLOR = "vC";
    private static final String NBT_VISOR_TYPE = "vT";
    private static final String NBT_MOUNT_TYPE = "mT";
    private static final String NBT_BODY_TILT = "tlt";

    private TrafficSignalBodyColor bodyColor = TrafficSignalBodyColor.FLAT_BLACK;
    private TrafficSignalBodyColor visorColor = TrafficSignalBodyColor.FLAT_BLACK;
    private BlankoutBoxVisorType visorType = BlankoutBoxVisorType.NONE;
    private CrosswalkMountType mountType = CrosswalkMountType.BASE;
    private TrafficSignalBodyTilt bodyTilt = TrafficSignalBodyTilt.NONE;

    @Override
    public void readNBT(NBTTagCompound compound) {
        // A sync also arrives when the block behind changed (see the block's neighborChanged), so
        // the renderer's cached look behind is out of date.
        invalidateBehindCache();
        bodyColor = TrafficSignalBodyColor.fromNBT(compound.getInteger(NBT_BODY_COLOR));
        visorColor = TrafficSignalBodyColor.fromNBT(compound.getInteger(NBT_VISOR_COLOR));
        visorType = BlankoutBoxVisorType.fromNBT(compound.getInteger(NBT_VISOR_TYPE));
        mountType = CrosswalkMountType.fromNBT(compound.getInteger(NBT_MOUNT_TYPE));
        bodyTilt = TrafficSignalBodyTilt.fromNBT(compound.getInteger(NBT_BODY_TILT));
    }

    @Override
    public NBTTagCompound writeNBT(NBTTagCompound compound) {
        compound.setInteger(NBT_BODY_COLOR, bodyColor.toNBT());
        compound.setInteger(NBT_VISOR_COLOR, visorColor.toNBT());
        compound.setInteger(NBT_VISOR_TYPE, visorType.toNBT());
        compound.setInteger(NBT_MOUNT_TYPE, mountType.toNBT());
        compound.setInteger(NBT_BODY_TILT, bodyTilt.toNBT());
        return compound;
    }

    /** Saves a change made on the server and sends it to the clients. */
    protected final void syncToClients() {
        if (world != null && !world.isRemote) {
            markDirtySync(world, pos, true);
        }
    }

    @Override
    public double getMaxRenderDistanceSquared() {
        return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
    }

    /** {@link #getRenderBoundingBox()}'s box and the position it was made for. */
    private AxisAlignedBB renderBoundingBox;
    private BlockPos renderBoundingBoxPos;

    /**
     * The client asks for this every frame to cull the renderer, so the box is made once per
     * position rather than allocated on each call.
     */
    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        if (renderBoundingBox == null || renderBoundingBoxPos != pos) {
            renderBoundingBox = new AxisAlignedBB(
                pos.getX() - 1.0, pos.getY() - 1.0, pos.getZ() - 1.0,
                pos.getX() + 2.0, pos.getY() + 2.0, pos.getZ() + 2.0);
            renderBoundingBoxPos = pos;
        }
        return renderBoundingBox;
    }

    // region Getters

    public TrafficSignalBodyColor getBodyColor() {
        return bodyColor;
    }

    public TrafficSignalBodyColor getVisorColor() {
        return visorColor;
    }

    public BlankoutBoxVisorType getVisorType() {
        return visorType;
    }

    public CrosswalkMountType getMountType() {
        return mountType;
    }

    public TrafficSignalBodyTilt getBodyTilt() {
        return bodyTilt;
    }

    // endregion

    public void setMountType(CrosswalkMountType type) {
        this.mountType = type;
        syncToClients();
    }

    // region Cycling (for config tool / GUI)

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

    public BlankoutBoxVisorType getNextVisorType() {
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

    // endregion

    // region Mount Kit Behind

    /** How long {@link #isBehindMountKit} trusts its last look, in ticks. */
    private static final long BEHIND_RECHECK_TICKS = 20L;

    private long behindCheckedAt = Long.MIN_VALUE;

    /** The facing {@link #behindMountKit} was read for; the cell behind moves with it. */
    private EnumFacing behindCheckedFacing;

    private boolean behindMountKit;

    /**
     * Whether a traffic light mount kit is directly behind this cabinet, which the renderer asks
     * every frame for a {@code BASE} mount (the body is pushed back onto the kit).
     *
     * <p>Cached, because the render rules forbid reading the world per frame. The client never
     * hears {@code neighborChanged}, so the server's copy syncs this tile entity when the cell
     * behind changes and {@link #readNBT} drops the cache; the expiry after
     * {@link #BEHIND_RECHECK_TICKS} is the backstop for what no sync covers -- the cell behind
     * sitting in a chunk the client had not loaded yet when this one was first drawn, or the
     * sync overtaking the block change it announces.</p>
     *
     * @param facing the way the cabinet faces
     *
     * @return {@code true} if the cell behind holds a mount kit
     */
    public boolean isBehindMountKit(EnumFacing facing) {
        long now = world != null ? world.getTotalWorldTime() : 0L;
        if (behindCheckedAt == Long.MIN_VALUE || facing != behindCheckedFacing
                || now < behindCheckedAt || now - behindCheckedAt >= BEHIND_RECHECK_TICKS) {
            behindMountKit = world != null
                    && world.getBlockState(pos.offset(facing.getOpposite())).getBlock()
                    instanceof BlockTrafficLightMountKit;
            behindCheckedFacing = facing;
            behindCheckedAt = now;
        }
        return behindMountKit;
    }

    /** Makes the next {@link #isBehindMountKit} look at the world again. */
    public void invalidateBehindCache() {
        behindCheckedAt = Long.MIN_VALUE;
    }

    // endregion

    /**
     * No baked model reads this tile entity -- only its special renderer, which reads it every
     * frame -- so a sync never needs the chunk section rebuilt. That includes the sync the block
     * sends when the cell behind changes: the mount kit look it refreshes is the renderer's alone.
     */
    @Override
    protected long getBakedModelKey() {
        return 0L;
    }
}

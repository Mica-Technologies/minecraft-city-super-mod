package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;

/**
 * The body tilt of a device that is drawn as a baked block model rather than by a renderer: the
 * detection sensors and the preempt detectors, which have to point down the same approach as the
 * signal heads beside them on an angled arm.
 *
 * <p>The tilt is one of the heads' {@link TrafficSignalBodyTilt} values, kept in the device's tile
 * entity under the heads' own NBT key ({@code tlt}), because the metadata is full. The block hands
 * it to its baked model as {@link #PROPERTY}, and {@code DeviceTiltModels} turns the variant's
 * quads by the tilt's exact angle about the device's mount ({@link Tiltable#getTiltPivot}), so the
 * bracket stays on its pole or arm and only the device swings. Nothing runs per frame.</p>
 *
 * <p>The angle uses the heads' convention ({@link TrafficSignalBodyTilt#getDegrees()}, about +Y
 * as {@code glRotatef} turns): a head and a sensor with the same tilt and facing point the same
 * way.</p>
 *
 * @since 2026.12
 */
public final class DeviceTilt {

  /** The NBT key, the same as a signal head's. */
  public static final String NBT_KEY = "tlt";

  /** How far a newly placed device looks for a head to copy the tilt of, in blocks. */
  private static final int MATCH_RADIUS = 4;

  /** The tilt handed to the baked model; absent or {@code NONE} draws the variant as it is. */
  public static final IUnlistedProperty<TrafficSignalBodyTilt> PROPERTY =
      new IUnlistedProperty<TrafficSignalBodyTilt>() {
        @Override
        public String getName() {
          return "tilt";
        }

        @Override
        public boolean isValid(TrafficSignalBodyTilt value) {
          return value != null;
        }

        @Override
        public Class<TrafficSignalBodyTilt> getType() {
          return TrafficSignalBodyTilt.class;
        }

        @Override
        public String valueToString(TrafficSignalBodyTilt value) {
          return value.getName();
        }
      };

  private DeviceTilt() {
  }

  /** A block whose model turns by a {@link DeviceTilt}. */
  public interface Tiltable {

    /**
     * Where the model turns, in blocks, in the model's own frame (drawn facing north, before the
     * blockstate's turn): the {@code x} and {@code z} of the vertical axis through its mount, or
     * {@code null} for a block that does not tilt.
     *
     * @return {x, z}, or null
     */
    @Nullable
    float[] getTiltPivot();

    /**
     * The tilt of the device at a position, as its model draws it: the tile entity's, or what an
     * older blockstate showed when the tile entity has none.
     *
     * @param world the world
     * @param pos   the position
     *
     * @return the tilt, never null
     */
    default TrafficSignalBodyTilt getTilt(IBlockAccess world, BlockPos pos) {
      return stored(world, pos);
    }

    /**
     * Sets the tilt, clearing anything older that drew an angle. Server side.
     *
     * @param world the world
     * @param pos   the position
     * @param tilt  the tilt
     */
    default void setTilt(World world, BlockPos pos, TrafficSignalBodyTilt tilt) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof Holder) {
        ((Holder) te).setDeviceTilt(tilt);
      }
    }
  }

  /** A tile entity that keeps a {@link DeviceTilt}. */
  public interface Holder {

    /** @return the tilt, never null */
    TrafficSignalBodyTilt getDeviceTilt();

    /**
     * Sets the tilt, saves it, and has the client redraw the block.
     *
     * @param tilt the tilt
     */
    void setDeviceTilt(TrafficSignalBodyTilt tilt);
  }

  /**
   * The tilt the tile entity at a position keeps, read safely from a chunk builder thread.
   *
   * @param world the world
   * @param pos   the position
   *
   * @return the tilt, {@code NONE} when there is no holder
   */
  public static TrafficSignalBodyTilt stored(IBlockAccess world, BlockPos pos) {
    TileEntity te = BlockUtils.getTileEntitySafe(world, pos);
    return te instanceof Holder ? ((Holder) te).getDeviceTilt() : TrafficSignalBodyTilt.NONE;
  }

  /**
   * Adds the tilt to a block's extended state, for {@code getExtendedState}.
   *
   * @param state the state
   * @param world the world
   * @param pos   the position
   *
   * @return the state, with the tilt when it is extended
   */
  public static IBlockState extend(IBlockState state, IBlockAccess world, BlockPos pos) {
    if (!(state instanceof IExtendedBlockState)) {
      return state;
    }
    // The stored tilt only: an older blockstate angle is drawn by its own pre-swung model, and
    // turning that model again would double it.
    return ((IExtendedBlockState) state).withProperty(PROPERTY, stored(world, pos));
  }

  /**
   * The tilt of the nearest signal head within a few blocks that faces the same way, for a device
   * just placed beside it, or {@code null} when there is none.
   *
   * @param world  the world
   * @param pos    the device's position
   * @param facing the device's facing
   *
   * @return the head's tilt, or null
   */
  @Nullable
  public static TrafficSignalBodyTilt nearestHeadTilt(World world, BlockPos pos,
      EnumFacing facing) {
    TrafficSignalBodyTilt best = null;
    double bestDistance = Double.MAX_VALUE;
    for (BlockPos p : BlockPos.getAllInBoxMutable(pos.add(-MATCH_RADIUS, -MATCH_RADIUS,
        -MATCH_RADIUS), pos.add(MATCH_RADIUS, MATCH_RADIUS, MATCH_RADIUS))) {
      if (!world.isBlockLoaded(p)) {
        continue;
      }
      IBlockState state = world.getBlockState(p);
      if (!(state.getBlock() instanceof AbstractBlockControllableSignalHead)
          || !state.getPropertyKeys().contains(AbstractBlockControllableSignalHead.FACING)
          || state.getValue(AbstractBlockControllableSignalHead.FACING) != facing) {
        continue;
      }
      TileEntity te = world.getTileEntity(p);
      if (!(te instanceof TileEntityTrafficSignalHead)) {
        continue;
      }
      double distance = p.distanceSq(pos);
      if (distance < bestDistance) {
        bestDistance = distance;
        best = ((TileEntityTrafficSignalHead) te).getBodyTilt();
      }
    }
    return best;
  }

  /**
   * The direction a tilted device looks along, in world x and z: its facing turned by the tilt,
   * as its model is.
   *
   * @param facing the device's horizontal facing
   * @param tilt   its tilt
   *
   * @return {x, z}, a unit vector
   */
  public static double[] aim(EnumFacing facing, TrafficSignalBodyTilt tilt) {
    double fx = facing.getXOffset();
    double fz = facing.getZOffset();
    if (tilt == null || tilt == TrafficSignalBodyTilt.NONE) {
      return new double[]{fx, fz};
    }
    double a = Math.toRadians(tilt.getDegrees());
    double c = Math.cos(a);
    double s = Math.sin(a);
    return new double[]{fx * c + fz * s, -fx * s + fz * c};
  }
}

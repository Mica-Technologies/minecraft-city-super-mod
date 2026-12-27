package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * A line status panel: once a second, on the server, it samples the belt cell it is mounted by
 * (below it, else beside it) and its line ({@link ConveyorLineStatus}), and sends what it shows
 * to the client only when that changed, so at most once a second. Its line tells it of an
 * emergency stop and the start-up warning when the line is evaluated
 * ({@link ConveyorLines}).
 *
 * @since 2026.12
 */
public class TileEntityConveyorStatusPanel extends AbstractTickableTileEntity {

  private static final EnumFacing[] LOOK = {EnumFacing.DOWN, EnumFacing.NORTH, EnumFacing.EAST,
      EnumFacing.SOUTH, EnumFacing.WEST};

  private final ConveyorLineStatus status = new ConveyorLineStatus();
  private transient boolean estop;
  private transient boolean starting;

  public ConveyorLineStatus getStatus() {
    return status;
  }

  /** Its line was evaluated ({@code cells} long). */
  void lineEvaluated(boolean estop, boolean starting, int cells) {
    this.estop = estop;
    this.starting = starting;
  }

  /** The belt cell it watches, or null. */
  @Nullable
  BlockPos watched() {
    for (EnumFacing f : LOOK) {
      BlockPos p = pos.offset(f);
      if (world.isBlockLoaded(p)
          && world.getBlockState(p).getBlock() instanceof IConveyorBlock) {
        return p;
      }
    }
    return null;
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
    return ConveyorLineStatus.SAMPLE_TICKS;
  }

  @Override
  public void onTick() {
    BlockPos w = watched();
    ConveyorStartSequence.Motion motion = ConveyorStartSequence.Motion.STOPPED;
    boolean occupied = false;
    int entered = 0;
    if (w != null) {
      IBlockState state = world.getBlockState(w);
      motion = ((IConveyorBlock) state.getBlock()).motionOf(state);
      long cell = BeltItem.pack(w.getX(), w.getY(), w.getZ());
      occupied = ConveyorSensors.occupied(world, cell);
      entered = ConveyorSensors.enteredCount(world, cell);
    }
    if (status.sample(motion, estop, starting, occupied, entered)) {
      markDirtySync(world, pos, true);
    }
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (world != null && !world.isRemote) {
      CsmServerThread.runOnLoad(this, () -> {
        ConveyorLines.addDevice(world, pos);
        ConveyorLines.requestNearOnLoad(world, pos);
      });
    }
  }

  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && !world.isRemote) {
      BlockPos at = pos;
      CsmServerThread.runOnUnloadByPos(this, () -> ConveyorLines.removeDevice(world, at, this));
    }
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && !world.isRemote) {
      BlockPos at = pos;
      CsmServerThread.runOnUnloadByPos(this, () -> ConveyorLines.removeDevice(world, at, this));
    }
  }

  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    status.show(ConveyorLineStatus.State.of(compound.getByte("ss")), compound.getInteger("sm"),
        compound.getLong("st"));
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setByte("ss", (byte) status.getState().ordinal());
    compound.setInteger("sm", status.getPerMinute());
    compound.setLong("st", status.getTotal());
    return compound;
  }
}

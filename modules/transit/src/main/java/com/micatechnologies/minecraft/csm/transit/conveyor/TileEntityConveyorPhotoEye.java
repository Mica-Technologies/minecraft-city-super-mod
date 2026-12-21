package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * A photo-eye's settings and output. Every {@link PhotoEyeLogic#CHECK_EVERY} ticks, on the
 * server, it reads the occupancy index for the belt cell in front of it (two map reads; no
 * entity search) and, when its output changes, tells its neighbours. Its output is a redstone
 * signal on every side, so it drives a belt, a beacon or a lamp beside it, or a wire.
 *
 * @since 2026.12
 */
public class TileEntityConveyorPhotoEye extends AbstractTickableTileEntity {

  private final PhotoEyeLogic logic = new PhotoEyeLogic();
  private boolean output;

  public PhotoEyeLogic getLogic() {
    return logic;
  }

  public boolean isOutput() {
    return output;
  }

  /** The belt cell it watches: the one in front of it. */
  public BlockPos watched() {
    IBlockState state = world.getBlockState(pos);
    EnumFacing facing = state.getPropertyKeys().contains(BlockConveyorPhotoEye.FACING)
        ? state.getValue(BlockConveyorPhotoEye.FACING) : EnumFacing.NORTH;
    return pos.offset(facing);
  }

  public void settingsChanged() {
    markDirty();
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
    return PhotoEyeLogic.CHECK_EVERY;
  }

  @Override
  public void onTick() {
    BlockPos w = watched();
    long cell = BeltItem.pack(w.getX(), w.getY(), w.getZ());
    boolean on = logic.update(world.getTotalWorldTime(), ConveyorSensors.occupied(world, cell),
        ConveyorSensors.enteredCount(world, cell));
    if (on != output) {
      output = on;
      world.notifyNeighborsOfStateChange(pos, getBlockType(), false);
    }
  }

  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    logic.read(compound);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    logic.write(compound);
    return compound;
  }
}

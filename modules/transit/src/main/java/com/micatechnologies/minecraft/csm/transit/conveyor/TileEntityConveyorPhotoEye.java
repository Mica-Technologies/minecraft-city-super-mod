package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import net.minecraft.block.Block;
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

  private static final String KEY_OUTPUT = "eo";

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
      markDirtySync(world, pos, drivesZone(w));
      world.notifyNeighborsOfStateChange(pos, getBlockType(), false);
    }
  }

  /**
   * Whether an accumulation zone stands beside it, other than the cell it watches. Clients ask
   * for a zone's power as they move the items on it, so only then do they need the output.
   */
  private boolean drivesZone(BlockPos watched) {
    for (EnumFacing side : EnumFacing.values()) {
      BlockPos at = pos.offset(side);
      if (at.equals(watched) || !world.isBlockLoaded(at)) {
        continue;
      }
      Block block = world.getBlockState(at).getBlock();
      if (block instanceof BlockConveyor
          && ((BlockConveyor) block).getType() == ConveyorType.ACCUMULATION) {
        return true;
      }
    }
    return false;
  }

  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    logic.read(compound);
    // what its neighbours were last told: if the beam is clear on loading, they are told again
    output = compound.getBoolean(KEY_OUTPUT);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    logic.write(compound);
    compound.setBoolean(KEY_OUTPUT, output);
    return compound;
  }
}

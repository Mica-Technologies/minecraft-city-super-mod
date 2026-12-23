package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

/**
 * An emergency stop's latch. Pressed, it latches and every line with a cell within a block of it
 * stops at once, and its beacons and buzzers warn, until it is pressed again (reset). The latch
 * is saved, so a stopped line stays stopped over a restart. Not ticking: it registers with
 * {@link ConveyorLines} on load and asks its lines to look again when it changes.
 *
 * @since 2026.12
 */
public class TileEntityConveyorEStop extends AbstractTileEntity {

  private boolean latched;

  public boolean isLatched() {
    return latched;
  }

  /** Presses it: latches, or resets a latched stop. */
  public boolean toggle() {
    latched = !latched;
    markDirtySync(world, pos, true);
    // whatever became of its place in the list, a press must stop the line
    ConveyorLines.addEStop(world, pos);
    ConveyorLines.requestNear(world, pos);
    return latched;
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (world != null && !world.isRemote) {
      CsmServerThread.runOnLoad(this, () -> {
        ConveyorLines.addEStop(world, pos);
        if (latched) {
          ConveyorLines.requestNear(world, pos);
        }
      });
    }
  }

  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && !world.isRemote) {
      BlockPos at = pos;
      CsmServerThread.runOnUnloadByPos(this, () -> {
        ConveyorLines.removeEStop(world, at, this);
        ConveyorLines.requestNear(world, at);
      });
    }
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && !world.isRemote) {
      BlockPos at = pos;
      CsmServerThread.runOnUnloadByPos(this, () -> ConveyorLines.removeEStop(world, at, this));
    }
  }

  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    latched = compound.getBoolean("lt");
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setBoolean("lt", latched);
    return compound;
  }
}

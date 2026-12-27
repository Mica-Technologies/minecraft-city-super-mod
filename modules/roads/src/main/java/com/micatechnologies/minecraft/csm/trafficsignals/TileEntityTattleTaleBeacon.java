package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.TextComponentString;

/**
 * Tile entity for the tattle-tale beacon block. Stores the configurable signal side (left, ahead,
 * right, protected/adjacent, or hybrid left) that determines which traffic signal phase the
 * beacon mirrors.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class TileEntityTattleTaleBeacon extends AbstractTileEntity {

  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(
        pos.getX() - 1.0, pos.getY() - 1.0, pos.getZ() - 1.0,
        pos.getX() + 2.0, pos.getY() + 2.0, pos.getZ() + 2.0);
  }

  /** Mirrors a signal head's state, so it stays in view as long as the head it mirrors. */
  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }

  private static final int LEFT_VAL = 0;
  private static final int AHEAD_VAL = 1;
  private static final int RIGHT_VAL = 2;
  private static final int PA_VAL = 3;
  private static final int HYBRID_LEFT_VAL = 4;
  private static final String VAL_KEY = "modeval";

  private int currVal;

  @Override
  public void readNBT(NBTTagCompound compound) {
    currVal = compound.getInteger(VAL_KEY);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(VAL_KEY, currVal);
    return compound;
  }

  /** No baked model reads the mode, so a sync never needs the chunk section rebuilt. */
  @Override
  protected long getBakedModelKey() {
    return 0;
  }

  public AbstractBlockControllableSignal.SIGNAL_SIDE getSignalSide() {
    AbstractBlockControllableSignal.SIGNAL_SIDE side = null;
    if (currVal == LEFT_VAL) {
      side = AbstractBlockControllableSignal.SIGNAL_SIDE.LEFT;
    } else if (currVal == AHEAD_VAL) {
      side = AbstractBlockControllableSignal.SIGNAL_SIDE.THROUGH;
    } else if (currVal == RIGHT_VAL) {
      side = AbstractBlockControllableSignal.SIGNAL_SIDE.RIGHT;
    } else if (currVal == PA_VAL) {
      side = AbstractBlockControllableSignal.SIGNAL_SIDE.PROTECTED;
    } else if (currVal == HYBRID_LEFT_VAL) {
      side = AbstractBlockControllableSignal.SIGNAL_SIDE.FLASHING_LEFT;
    }
    return side;
  }

  public void cycleMode(EntityPlayer player) {
    if (currVal == LEFT_VAL) {
      currVal = HYBRID_LEFT_VAL;
      if (player != null && !world.isRemote) {
        player.sendStatusMessage(
            new TextComponentString("Linked to HYBRID_LEFT (Flashing Yellow Left Arrow) signals"),
            (true));
      }
    } else if (currVal == HYBRID_LEFT_VAL) {
      currVal = AHEAD_VAL;
      if (player != null && !world.isRemote) {
        player.sendStatusMessage(new TextComponentString("Linked to AHEAD signals"), (true));
      }
    } else if (currVal == AHEAD_VAL) {
      currVal = RIGHT_VAL;
      if (player != null && !world.isRemote) {
        player.sendStatusMessage(new TextComponentString("Linked to RIGHT signals"), (true));
      }
    } else if (currVal == RIGHT_VAL) {
      currVal = PA_VAL;
      if (player != null && !world.isRemote) {
        player.sendStatusMessage(new TextComponentString("Linked to PROTECTED_AHEAD signals"),
            (true));
      }
    } else if (currVal == PA_VAL) {
      currVal = LEFT_VAL;
      if (player != null && !world.isRemote) {
        player.sendStatusMessage(new TextComponentString("Linked to LEFT signals"), (true));
      }
    }
    // Only the server reads the mode (the controller asks which phase this beacon mirrors), but
    // without this the chunk is not marked for saving and the new mode can be lost on reload.
    markDirty();
  }
}

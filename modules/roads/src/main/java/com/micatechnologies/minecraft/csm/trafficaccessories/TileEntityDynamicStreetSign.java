package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignData;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignMount;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Holds one street blade's configuration, and tells the poles beside it when its mount changes.
 */
public class TileEntityDynamicStreetSign extends AbstractDynamicSignTileEntity<StreetSignData> {

  public TileEntityDynamicStreetSign() {
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    StreetSignMount previousMount =
        getSignDataJson().isEmpty() ? null : getSignData().getMountType();
    super.readNBT(compound);
    // This is also the client's receive path for a sync, so it is where a mount change made on
    // the server has to reach the neighbouring poles.
    if (previousMount != null) {
      refreshNeighborsOnMountChange(previousMount);
    }
  }

  /**
   * Whether the editor may change this sign's mount. A blade that stands on a sign post
   * takes its mount from the block it is, so the editor shows it and does not offer to
   * cycle it.
   *
   * @return {@code true} unless the block fixes the mount
   *
   * @since 2026.9.20
   */
  public boolean isMountFixed() {
    return false;
  }

  @Override
  protected StreetSignData parse(String json) {
    return StreetSignData.fromJson(json);
  }

  public void setSignData(StreetSignData data) {
    setSignDataJson(data == null ? new StreetSignData().toJson() : data.toJson());
  }

  @Override
  public void setSignDataJson(String json) {
    StreetSignMount previousMount = getSignData().getMountType();
    super.setSignDataJson(json);
    if (getWorld() != null) {
      refreshNeighborsOnMountChange(previousMount);
    }
  }

  /**
   * Tells the neighbours when the mount changes, because a traffic pole decides whether to
   * sprout a mount stub toward this block from the mount type -- a hanging blade already has
   * its own hangers and is ignored, a flat one is bolted to something and is not.
   *
   * <p>Neither half of that is covered by the ordinary sync. {@code markDirtySync} explicitly
   * does not re-render, and would only cover this block if it did; the pole's decision is
   * evaluated in ITS {@code getActualState} during a chunk rebuild. Without this an adjacent
   * pole keeps the stub it had until something else happens to update it.
   *
   * <p>It fires only on an actual mount change: nothing else on this sign is any of a
   * neighbour's business, and a re-render per keystroke in the editing GUI would be waste.
   */
  private void refreshNeighborsOnMountChange(StreetSignMount previousMount) {
    if (getWorld() == null || getSignData().getMountType() == previousMount) {
      return;
    }
    if (getWorld().isRemote) {
      getWorld().markBlockRangeForRenderUpdate(getPos().add(-1, -1, -1), getPos().add(1, 1, 1));
    } else {
      getWorld().notifyNeighborsOfStateChange(getPos(), getBlockType(), false);
    }
  }

  /**
   * Reads the redstone power at this sign and records it. Every block carrying this tile entity
   * calls it when it is placed and when a neighbour changes. Does nothing on the client.
   */
  public void refreshPowered() {
    if (getWorld() != null && !getWorld().isRemote) {
      setPowered(CsmChunks.isBlockPoweredIfLoaded(getWorld(), getPos(), isPowered()));
    }
  }

  @Override
  protected void releaseDisplayLists() {
    TileEntityDynamicStreetSignRenderer.cleanupDisplayList(getPos());
  }

  @Override
  @SideOnly(Side.CLIENT)
  public AxisAlignedBB getRenderBoundingBox() {
    // A blade may be forced out to 20 blocks wide and 4 tall (StreetSignData's min-size
    // ceilings), centered on the block, and a hanging one carries its hangers half a block
    // above. The box must cover that or a wide blade culls the moment its own block leaves
    // the frustum. A second blade doubles how far a hanging assembly can reach below its block:
    // two 4-block blades under a hanging mount end about 8.6 blocks down.
    int below = getSignData().hasLowerBlade() ? 9 : 3;
    return new AxisAlignedBB(
        pos.getX() - 10, pos.getY() - below, pos.getZ() - 10,
        pos.getX() + 11, pos.getY() + 4, pos.getZ() + 11);
  }
}

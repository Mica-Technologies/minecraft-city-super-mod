package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Holds a dynamic sign's configuration as a JSON string in NBT, plus the synced redstone power
 * its lighting can follow. The JSON is read when it is first asked for and kept, because the
 * renderer asks for the data every frame.
 *
 * @param <D> what the JSON describes
 */
public abstract class AbstractDynamicSignTileEntity<D> extends AbstractTileEntity {

  private static final String NBT_KEY = "signData";
  private static final String NBT_KEY_POWERED = "lightPowered";

  private String signDataJson = "";
  // Redstone power at this block, kept server-authoritative and synced so the client-side
  // renderer can light the sign in SignLightMode.REDSTONE without polling neighbors every
  // frame. Only meaningful for lighting; the sign has no other redstone behavior.
  private boolean powered = false;
  private transient D cachedData = null;
  // Set whenever anything the renderer bakes into a display list changes, and cleared by the
  // renderer once it has recompiled. Light is NOT covered by this -- it changes without the tile
  // entity being touched, so the renderer keys its caches on the block light separately.
  private transient boolean stateDirty = true;
  // What the renderer worked out from cachedData -- the sign's layout and its legend's texture
  // runs -- so none of it is redone per frame. Cleared everywhere cachedData is; typed Object so
  // this common class never names a client-only renderer type.
  private transient Object renderCache = null;

  /** Reads the sign's JSON; an empty one is a new sign. */
  protected abstract D parse(String json);

  /** Hands the sign's compiled geometry back. Called on the client only. */
  protected abstract void releaseDisplayLists();

  @Override
  public void readNBT(NBTTagCompound compound) {
    replaceJson(compound.getString(NBT_KEY));
    powered = compound.getBoolean(NBT_KEY_POWERED);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setString(NBT_KEY, signDataJson);
    compound.setBoolean(NBT_KEY_POWERED, powered);
    return compound;
  }

  public D getSignData() {
    if (cachedData == null) {
      cachedData = parse(signDataJson);
    }
    return cachedData;
  }

  public String getSignDataJson() {
    return signDataJson;
  }

  public void setSignDataJson(String json) {
    replaceJson(json != null ? json : "");
    if (getWorld() != null) {
      markDirtySync(getWorld(), getPos(), true);
    }
  }

  /** Replaces the JSON, and drops all that was worked out from it, without syncing. */
  protected final void replaceJson(String json) {
    signDataJson = json;
    cachedData = null;
    renderCache = null;
    stateDirty = true;
  }

  public boolean isPowered() {
    return powered;
  }

  /**
   * Records the redstone power state and, when it actually changed, pushes it to clients
   * so redstone-controlled sign lighting updates without a block update.
   */
  public void setPowered(boolean powered) {
    if (this.powered == powered) {
      return;
    }
    this.powered = powered;
    this.stateDirty = true;
    if (getWorld() != null) {
      markDirtySync(getWorld(), getPos(), true);
    }
  }

  /**
   * Whether anything the renderer caches has changed since it last rebuilt.
   *
   * @return true if the renderer must discard what it compiled for this sign
   */
  public boolean isStateDirty() {
    return stateDirty;
  }

  /** Clears the dirty flag once the renderer has rebuilt from current data. */
  public void clearStateDirty() {
    stateDirty = false;
  }

  /** The renderer's per-sign cache, or null after any change to the sign's data. */
  public Object getRenderCache() {
    return renderCache;
  }

  public void setRenderCache(Object renderCache) {
    this.renderCache = renderCache;
  }

  @Override
  public void invalidate() {
    super.invalidate();
    releaseRenderCache();
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    releaseRenderCache();
  }

  /**
   * Without this the display lists of a removed or unloaded sign stay allocated until the cache
   * evicts them.
   */
  private void releaseRenderCache() {
    if (getWorld() != null && getWorld().isRemote) {
      releaseDisplayLists();
    }
  }

  @Override
  @SideOnly(Side.CLIENT)
  public double getMaxRenderDistanceSquared() {
    // Matches the traffic signal heads' 128 blocks. The renderers draw full detail (text,
    // shields, arrows) only inside 64 blocks; between 64 and 128 they draw a cheap LOD of just
    // the sign's body and what carries it.
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }
}

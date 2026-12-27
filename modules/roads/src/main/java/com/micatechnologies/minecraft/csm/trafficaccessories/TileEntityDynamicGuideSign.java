package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import com.micatechnologies.minecraft.csm.trafficaccessories.truss.ISignTruss;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class TileEntityDynamicGuideSign extends AbstractDynamicSignTileEntity<GuideSignData> {

  /**
   * The tilt as a top-level tag, the signal heads' key: read, never written. {@code /blockdata
   * x y z {tlt:4}} (or MCMCP's set_block_nbt) turns a post-mounted sign without rewriting its
   * JSON; the value moves into the JSON's {@code tilt} (GuideSignData), which is where it is kept.
   * Since it is never written back, setting the same value again still applies.
   */
  static final String NBT_KEY_TILT = "tlt";

  /** Furthest the sign looks above and below itself for the truss it hangs from, blocks. */
  static final int TRUSS_LOOK_UP = 8;
  static final int TRUSS_LOOK_DOWN = 4;
  /** How long {@link #getTrussTop} trusts its last look, in ticks. */
  static final long TRUSS_RECHECK_TICKS = 20L;

  // The truss behind a TRUSS sign, looked up at most once a second rather than every frame
  // (up to 13 block reads); dropped by a sync, which the server sends when the cell behind
  // changes (BlockDynamicGuideSign#neighborChanged).
  private final transient NeighbourLookExpiry trussLook =
      new NeighbourLookExpiry(TRUSS_RECHECK_TICKS);
  private transient float trussTop = Float.NaN;
  private transient float trussInset = 0.5f;

  public TileEntityDynamicGuideSign() {
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    // A sync also arrives when the cell behind changed (see the block's neighborChanged), so
    // the cached truss behind is out of date.
    trussLook.invalidate();
    super.readNBT(compound);
    if (compound.hasKey(NBT_KEY_TILT, Constants.NBT.TAG_ANY_NUMERIC)) {
      replaceJson(withTilt(getSignDataJson(), compound.getInteger(NBT_KEY_TILT)));
    }
  }

  /** The sign JSON with its tilt set to a TrafficSignalBodyTilt ordinal (out of range: square). */
  static String withTilt(String json, int ordinal) {
    GuideSignData data = GuideSignData.fromJson(json);
    data.setTilt(ordinal >= 0 && ordinal < TrafficSignalBodyTilt.values().length
        ? TrafficSignalBodyTilt.fromNBT(ordinal) : TrafficSignalBodyTilt.NONE);
    return data.toJson();
  }

  @Override
  protected GuideSignData parse(String json) {
    return GuideSignData.fromJson(json);
  }

  public void setSignData(GuideSignData data) {
    setSignDataJson((data == null ? new GuideSignData() : data).toJson());
  }

  /**
   * The top of the overhead sign truss behind this sign, in the sign's pixel space (16 a block, 0
   * the bottom of its own block), or {@code NaN} with none within reach. The panel sits on the
   * side opposite the way the sign faces, so the truss is in the column behind it that way.
   *
   * <p>Cached for {@link #TRUSS_RECHECK_TICKS}: the renderer asks every frame, and the look is up
   * to 13 block reads. The client never hears {@code neighborChanged}, so the server syncs a truss
   * sign when the cell behind it changes and {@link #readNBT} drops the cache; the expiry covers
   * the rest of the column and a truss whose chunk loads after the sign was first drawn.</p>
   *
   * @param facing the way the sign faces
   *
   * @return the truss's top, or {@code NaN}
   */
  public float getTrussTop(EnumFacing facing) {
    long now = world != null ? world.getTotalWorldTime() : 0L;
    if (trussLook.isStale(now, facing)) {
      lookForTruss(facing);
      trussLook.looked(now, facing);
    }
    return trussTop;
  }

  /**
   * How far behind the sign's block face the front chords of the truss {@link #getTrussTop} found
   * are; 0.5 with none.
   */
  public float getTrussInset() {
    return trussInset;
  }

  private void lookForTruss(EnumFacing facing) {
    trussTop = Float.NaN;
    trussInset = 0.5f;
    if (world == null) {
      return;
    }
    BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    BlockPos behind = pos.offset(facing.getOpposite());
    for (int dy = TRUSS_LOOK_UP; dy >= -TRUSS_LOOK_DOWN; dy--) {
      at.setPos(behind.getX(), behind.getY() + dy, behind.getZ());
      IBlockState s = world.getBlockState(at);
      if (s.getBlock() instanceof ISignTruss) {
        ISignTruss truss = (ISignTruss) s.getBlock();
        float top = truss.getSignTrussTop(s);
        if (top >= 0) {
          trussInset = truss.getSignTrussFrontInset(s);
          trussTop = dy * 16.0f + top;
          return;
        }
      }
    }
  }

  @Override
  protected void releaseDisplayLists() {
    TileEntityDynamicGuideSignRenderer.cleanupDisplayList(pos);
  }

  @Override
  @SideOnly(Side.CLIENT)
  public AxisAlignedBB getRenderBoundingBox() {
    // Signs may reach 30 blocks wide and 15 tall (centered on the block), plus posts
    // running 3 blocks below; the box must cover that or big signs cull when the
    // block itself leaves the frustum.
    return new AxisAlignedBB(
        pos.getX() - 15, pos.getY() - 11, pos.getZ() - 15,
        pos.getX() + 16, pos.getY() + 9, pos.getZ() + 16);
  }
}

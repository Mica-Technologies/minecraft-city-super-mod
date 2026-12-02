package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.ISpanWireHangable;
import com.micatechnologies.minecraft.csm.trafficsignals.TileEntityTrafficSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A signal cluster pedestal mount: the bracketing that holds a cluster of heads round the top of a
 * pole, as a pedestal-mounted cluster at a city corner is built. The pole rises through this block
 * to a level top bar; an arm runs out from it to each head and a drop comes down onto the head's
 * top, and a lower arm from the pole clamps each head's underside, at that head's own height.
 *
 * <p>As with the span cluster hanger ({@code TileEntitySignalClusterHanger}), the heads stay
 * ordinary blocks where they were placed and nothing slides: this draws only the hardware. It
 * claims the heads in the eight columns round it at its own level or up to {@link #MAX_RISE}
 * blocks higher (the post then carries the cluster up), each with whatever is stacked
 * on or under that head ({@link TileEntityTrafficSignalHead#columnBottom} /
 * {@link TileEntityTrafficSignalHead#columnTop}: a 4-section stack, an add-on, a double-arrow
 * add-on across its gap). Each head reports its own top and underside, so heads of different sizes
 * each get a drop and a lower arm that meet them; the top bar stands over the tallest.</p>
 *
 * <p>Everything here is read from the world, never stored, apart from the colour; it is read again
 * when {@link SignalMountEpoch} advances and at once after a neighbour changes.</p>
 *
 * @since 2026.12
 */
public class TileEntitySignalClusterPedestal extends AbstractTileEntity {

  /** The colour key, shared with the span cluster hanger's. */
  private static final String COLOR_KEY = "scC";

  /**
   * How many blocks above the mount's own level a head may stand and still be held: the mount
   * looks level with itself first, then this many blocks up.
   */
  public static final int MAX_RISE = 1;

  /** The pole's radius when nothing below says otherwise, in 1/16 block (the large pole's). */
  private static final double DEFAULT_POLE_RADIUS = 6.0;

  private TrafficSignalBodyColor color = TrafficSignalBodyColor.FLAT_BLACK;

  private transient List<Payload> payloads = Collections.emptyList();
  private transient double poleRadius = DEFAULT_POLE_RADIUS;
  private transient long readTick = Long.MIN_VALUE;

  /** {@link SignalMountEpoch#current()} as it was when the heads were last read. */
  private transient int readStamp;
  private transient AxisAlignedBB renderBounds;

  /** One head column the mount holds. All heights in world coordinates. */
  public static final class Payload {

    /** The head at the mount's level. */
    public final BlockPos head;

    /** Where the drop and the lower arm meet the head, horizontally; y is zero. */
    public final Vec3d point;

    /** The top of the highest head in the column. */
    public final double topY;

    /** The underside of the lowest head in the column. */
    public final double tieY;

    Payload(BlockPos head, Vec3d point, double topY, double tieY) {
      this.head = head;
      this.point = point;
      this.topY = topY;
      this.tieY = tieY;
    }
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    if (compound.hasKey(COLOR_KEY)) {
      color = TrafficSignalBodyColor.fromNBT(compound.getInteger(COLOR_KEY));
    }
    readTick = Long.MIN_VALUE;
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setInteger(COLOR_KEY, color.toNBT());
    return compound;
  }

  /**
   * The heads this mount holds. Read again when {@link SignalMountEpoch} has advanced, which a
   * head appearing, going or changing shape does. Never null.
   */
  public List<Payload> getPayloads() {
    refreshIfDue();
    return payloads;
  }

  /** The radius of the pole below, in 1/16 block; the pole drawn up through this block matches. */
  public double getPoleRadius() {
    refreshIfDue();
    return poleRadius;
  }

  /** Reads the heads and the pole again on the next request. Called on a neighbour change. */
  public void refresh() {
    readTick = Long.MIN_VALUE;
  }

  private void refreshIfDue() {
    if (world == null) {
      return;
    }
    long now = world.getTotalWorldTime();
    if (SignalMountEpoch.isFresh(readStamp, readTick, now, pos)) {
      return;
    }
    readStamp = SignalMountEpoch.beginReading();
    readTick = now;
    payloads = readPayloads(world, pos);
    Block below = world.getBlockState(pos.down()).getBlock();
    poleRadius = below instanceof AbstractBlockTrafficPole
        ? ((AbstractBlockTrafficPole) below).getPoleRadius()
        : DEFAULT_POLE_RADIUS;
  }

  private static List<Payload> readPayloads(World world, BlockPos pos) {
    List<Payload> out = new ArrayList<>(4);
    for (int dx = -1; dx <= 1; dx++) {
      for (int dz = -1; dz <= 1; dz++) {
        if (dx == 0 && dz == 0) {
          continue;
        }
        // Level with the mount, or one block up: a cluster carried higher on its post.
        BlockPos at = null;
        IBlockState state = null;
        for (int dy = 0; dy <= MAX_RISE && at == null; dy++) {
          BlockPos candidate = pos.add(dx, dy, dz);
          if (!world.isBlockLoaded(candidate)) {
            break;
          }
          IBlockState candidateState = world.getBlockState(candidate);
          if (candidateState.getBlock() instanceof AbstractBlockControllableSignalHead) {
            at = candidate;
            state = candidateState;
          }
        }
        if (at == null) {
          continue;
        }
        ISpanWireHangable head = (ISpanWireHangable) state.getBlock();
        Vec3d offset = head.getSpanHardwareOffset(world, at, state)
            .add(head.getSpanHandOffset(world, at, state));
        BlockPos top = TileEntityTrafficSignalHead.columnTop(world, at);
        BlockPos bottom = TileEntityTrafficSignalHead.columnBottom(world, at);
        IBlockState topState = world.getBlockState(top);
        IBlockState bottomState = world.getBlockState(bottom);
        double topY = ((ISpanWireHangable) topState.getBlock())
            .getSpanHangerTopY(world, top, topState);
        double tieY = ((ISpanWireHangable) bottomState.getBlock())
            .getSpanTetherTieY(world, bottom, bottomState);
        out.add(new Payload(at,
            new Vec3d(at.getX() + 0.5 + offset.x, 0.0, at.getZ() + 0.5 + offset.z), topY, tieY));
      }
    }
    return out;
  }

  /**
   * Everything the drawing depends on, folded into one number for the display list cache: the
   * colour, the pole and each head's point, top and underside. Any change is a new list.
   */
  public long getHardwareStateKey() {
    long key = color.ordinal();
    key = key * 31L + Math.round(getPoleRadius() * 64.0);
    for (Payload payload : getPayloads()) {
      key = key * 31L + payload.head.hashCode();
      key = key * 31L + Math.round(payload.point.x * 64.0);
      key = key * 31L + Math.round(payload.point.z * 64.0);
      key = key * 31L + Math.round(payload.topY * 64.0);
      key = key * 31L + Math.round(payload.tieY * 64.0);
    }
    return key;
  }

  public TrafficSignalBodyColor getColor() {
    return color;
  }

  /**
   * Advances the hardware colour and pushes the change to clients.
   *
   * @return the new colour
   */
  public TrafficSignalBodyColor cycleColor() {
    setColor(color.getNextColor());
    return color;
  }

  /**
   * Sets the hardware colour and pushes the change to clients.
   *
   * @param newColor the colour; not null
   */
  public void setColor(TrafficSignalBodyColor newColor) {
    color = newColor;
    if (world != null) {
      if (world.isRemote) {
        TileEntitySignalClusterPedestalRenderer.cleanup(pos);
      }
      markDirtySync(world, pos, true);
    }
  }

  /** Round the heads and up to the top bar over the tallest, so nothing is culled on screen. */
  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    if (renderBounds == null) {
      renderBounds = new AxisAlignedBB(pos.getX() - 1, pos.getY() - 3, pos.getZ() - 1,
          pos.getX() + 2, pos.getY() + 4, pos.getZ() + 2);
    }
    return renderBounds;
  }

  /** The heads round it draw their own brackets until this mount exists, and again once it goes. */
  @Override
  public void onLoad() {
    super.onLoad();
    SignalMountEpoch.advance();
  }

  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && world.isRemote) {
      TileEntitySignalClusterPedestalRenderer.cleanup(pos);
    }
    SignalMountEpoch.advance();
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && world.isRemote) {
      TileEntitySignalClusterPedestalRenderer.cleanup(pos);
    }
    SignalMountEpoch.advance();
  }
}

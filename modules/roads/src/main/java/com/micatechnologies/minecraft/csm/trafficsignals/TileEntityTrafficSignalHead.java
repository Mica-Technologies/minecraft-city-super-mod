package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils;
import com.micatechnologies.minecraft.csm.trafficaccessories.BlockSignalClusterPedestal;
import com.micatechnologies.minecraft.csm.trafficaccessories.ICsmSignalPoleTopMount;
import com.micatechnologies.minecraft.csm.trafficaccessories.SignalHeadArmTube;
import com.micatechnologies.minecraft.csm.trafficaccessories.SignalMountEpoch;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntitySignalClusterPedestal;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficLightCover;
import com.micatechnologies.minecraft.csm.trafficaccessories.TileEntityTrafficLightMountKit;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.SpanWireHangOffset;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.SpanWireManager;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.IncandescentFade;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.SignalHeadMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.SignalVisibilityArea;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyStyle;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyPitch;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbColor;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbStyle;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBulbType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalFlashPattern;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalSectionInfo;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBoundingBoxHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalVertexData;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalVisorType;
import java.util.Arrays;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tile entity utility class for traffic signal heads. This class assists in tracking and managing
 * the paint colors of the traffic signal head and visor configuration(s).
 *
 * @author Mica Technologies
 * @version 1.0
 * @since 2024.8.19
 */
public class TileEntityTrafficSignalHead extends AbstractTileEntity {

  private static final Logger LOGGER = LogManager.getLogger(TileEntityTrafficSignalHead.class);

  /** {@link #getMountSuppression} bit meaning the low (or left) bracket end is suppressed. */
  public static final int MOUNT_SUPPRESS_LOW = 1;

  /** {@link #getMountSuppression} bit meaning the high (or right) bracket end is suppressed. */
  public static final int MOUNT_SUPPRESS_HIGH = 2;

  /**
   * Cached mount-edge suppression mask, or -1 when it needs recomputing.
   *
   * <p>The renderer leaves a bracket end off where two heads share a bar, which means asking
   * whether a signal head adjoins this one along the mount axis. That costs up to four
   * {@code getTileEntity} lookups and four {@link BlockPos} allocations, and it used to run inside
   * the per-frame mount pass -- so with a hundred intersections in view it happened on the order
   * of a quarter of a million times a second, purely to decide whether to draw a bracket end.</p>
   *
   * <p>The answer changes only when a neighbouring block does, which is what
   * {@link #invalidateMountSuppression()} handles. Not persisted: it is derived from the world.</p>
   */
  private transient int cachedMountSuppression = -1;

  /**
   * World time at which {@link #cachedMountSuppression} was last derived.
   *
   * <p>Neighbour invalidation alone is not quite enough. A head can render, and cache its answer,
   * before the chunk holding the head beside it has loaded -- and a chunk loading fires no
   * neighbour change here. That head advances {@link SignalMountEpoch} when it loads, which is
   * what ends this answer; see {@link #cachedMountSuppressionStamp}.</p>
   */
  private transient long cachedMountSuppressionTick = Long.MIN_VALUE;

  /** {@link SignalMountEpoch#current()} as it was when {@link #cachedMountSuppression} was read. */
  private transient int cachedMountSuppressionStamp;

  /**
   * How far this signal is shifted by hanging from a span wire, and whether a cluster hanger
   * carries it, with the stamp that says how long the reading is good for.
   *
   * <p>Cached for the same reason as the mount suppression above, and more urgently: the renderer
   * asks for this signal's total Y offset every frame, and so does the bounding box helper.
   * Deriving it walks up to three block positions looking for the mount this signal hangs from,
   * and an intersection can easily have a dozen hanging heads in view at once.
   *
   * <p>Good until {@link SignalMountEpoch} advances, which every span wire attachment does when
   * its span, its style or its reading of what it carries changes, and when it loads or goes. A
   * span re-strung from an anchor thirty blocks away reaches here that way: re-solving it sets
   * the span on every hanger along it.
   *
   * <p>One immutable object, because a head's bounding box is also asked for on chunk build
   * threads: the value and its stamp are replaced together, so a reading derived on another
   * thread against an older world cannot end up under a newer stamp.
   */
  private static final class SpanReading {

    final Vec3d offset;
    final boolean onClusterHanger;
    final int stamp;
    final long tick;

    SpanReading(Vec3d offset, boolean onClusterHanger, int stamp, long tick) {
      this.offset = offset;
      this.onClusterHanger = onClusterHanger;
      this.stamp = stamp;
      this.tick = tick;
    }
  }

  /** The current span reading, or null before the first. */
  private transient volatile SpanReading spanReading;

  /**
   * How far a head may be nudged off its block by hand, in model units either way.
   *
   * <p>Four is a quarter of a block. Far enough to close the gaps a span leaves and to shuffle a
   * head clear of something it is touching, and near enough that the head is still plainly on the
   * block a player has to click to break it.
   */
  public static final int MAX_NUDGE = 4;

  /**
   * A hand-placed nudge along the way this head faces, in model units, positive forward.
   *
   * <p>Separate from anything a span works out for itself. The derived offset closes the gap the
   * geometry knows about; this is for the part it cannot -- a head that would simply look better
   * half a pixel further out, which is a judgement no rule is going to make correctly.
   *
   * <p>Held in the facing's own terms rather than world axes so it survives the head being turned:
   * "forward" stays forward.
   */
  private byte nudgeForward = 0;

  /** A hand-placed nudge across the way this head faces, in model units, positive to its right. */
  private byte nudgeSide = 0;

  /**
   * How far this signal is shifted by hanging from a span wire, in model units, on all three axes.
   * Zero when it does not hang from one, which is every signal on a pole or a mast arm.
   *
   * <p>The horizontal terms matter as much as the height: a housing does not sit on its block's
   * centre line, so a head that only rises still hangs beside the wire rather than under it.
   *
   * @return the offset in model units, never null.
   */
  public Vec3d getSpanWireOffset() {
    return readSpan().offset;
  }

  private SpanReading readSpan() {
    final World world = getWorld();
    final long now = world == null ? 0L : world.getTotalWorldTime();
    final SpanReading held = spanReading;
    if (held != null && SignalMountEpoch.isFresh(held.stamp, held.tick, now, pos)) {
      return held;
    }
    // Taken before the world is read: an advance that lands while this derives leaves the
    // reading already out of date, and the next ask derives it again.
    final int stamp = SignalMountEpoch.beginReading();
    Vec3d offset = Vec3d.ZERO;
    boolean onClusterHanger = false;
    if (world != null) {
      final SpanWireHangOffset.Reading reading = SpanWireHangOffset.read(world, getPos());
      offset = reading.offset;
      onClusterHanger = reading.onClusterHanger;
    }
    if (held != null && held.stamp == stamp
        && (!held.offset.equals(offset) || held.onClusterHanger != onClusterHanger)) {
      SignalMountEpoch.noteFallbackCorrection("span offset", pos);
    }
    final SpanReading fresh = new SpanReading(offset, onClusterHanger, stamp, now);
    spanReading = fresh;
    return fresh;
  }

  /**
   * Whether a signal cluster hanger's frame drops onto this head, in which case the head draws no
   * overhead post of its own. Read with the span wire offset.
   *
   * @return true when this head hangs from a cluster hanger's frame.
   */
  public boolean isOnClusterHanger() {
    return readSpan().onClusterHanger;
  }

  /**
   * How far this head has been nudged by hand along the way it faces, in model units.
   *
   * @return the forward nudge, within plus or minus {@link #MAX_NUDGE}.
   */
  public int getNudgeForward() {
    return nudgeForward;
  }

  /**
   * How far this head has been nudged by hand across the way it faces, in model units.
   *
   * @return the sideways nudge, positive to the head's right, within plus or minus
   *     {@link #MAX_NUDGE}.
   */
  public int getNudgeSide() {
    return nudgeSide;
  }

  /**
   * Advances the forward nudge by one model unit, wrapping back to the far end at the limit.
   *
   * @return the new forward nudge.
   */
  public int getNextNudgeForward() {
    nudgeForward = (byte) (nudgeForward >= MAX_NUDGE ? -MAX_NUDGE : nudgeForward + 1);
    SignalMountEpoch.advance();
    markDirtySync(world, pos, true);
    return nudgeForward;
  }

  /**
   * Advances the sideways nudge by one model unit, wrapping back to the far end at the limit.
   *
   * @return the new sideways nudge.
   */
  public int getNextNudgeSide() {
    nudgeSide = (byte) (nudgeSide >= MAX_NUDGE ? -MAX_NUDGE : nudgeSide + 1);
    SignalMountEpoch.advance();
    markDirtySync(world, pos, true);
    return nudgeSide;
  }

  private static byte clampNudge(int value) {
    return (byte) Math.max(-MAX_NUDGE, Math.min(MAX_NUDGE, value));
  }

  /**
   * Just the height from {@link #getSpanWireOffset()}, for the callers that only shift vertically.
   *
   * @return the vertical part of the span offset, in model units.
   */
  public float getSpanWireYOffset() {
    return (float) getSpanWireOffset().y;
  }

  /**
   * Drops the cached mount-edge suppression so the next render recomputes it. Called from the
   * block's {@code neighborChanged} -- exactly when a head appearing or disappearing beside this
   * one can change the answer.
   */
  public void invalidateMountSuppression() {
    cachedMountSuppression = -1;
    cachedMountSuppressionTick = Long.MIN_VALUE;
  }

  /**
   * Returns which mount bracket ends to suppress because another head adjoins this one along the
   * mount axis, as a mask of {@link #MOUNT_SUPPRESS_LOW} and {@link #MOUNT_SUPPRESS_HIGH}.
   *
   * @param horizontal whether this head uses horizontal body orientation, which changes the axis
   *                   neighbours are looked for along
   * @param state      this block's state; passed in because the caller already holds it
   *
   * @return the suppression mask
   */
  public int getMountSuppression(boolean horizontal, IBlockState state) {
    World world = getWorld();
    long now = world == null ? 0L : world.getTotalWorldTime();
    if (cachedMountSuppression >= 0 && SignalMountEpoch.isFresh(cachedMountSuppressionStamp,
        cachedMountSuppressionTick, now, pos)) {
      return cachedMountSuppression;
    }
    int stamp = SignalMountEpoch.beginReading();
    int mask = computeMountSuppression(world, horizontal, state);
    if (cachedMountSuppression >= 0 && cachedMountSuppressionStamp == stamp
        && cachedMountSuppressionTick != Long.MIN_VALUE && cachedMountSuppression != mask) {
      SignalMountEpoch.noteFallbackCorrection("mount bracket ends", pos);
    }
    cachedMountSuppression = mask;
    cachedMountSuppressionStamp = stamp;
    cachedMountSuppressionTick = now;
    return mask;
  }

  /**
   * Derives the mount-edge suppression mask from the world, uncached. See
   * {@link #getMountSuppression}.
   */
  private int computeMountSuppression(World world, boolean horizontal, IBlockState state) {
    int mask = 0;
    if (world != null) {
      BlockPos pos = getPos();
      if (horizontal) {
        if (state.getPropertyKeys().contains(AbstractBlockControllableSignalHead.FACING)) {
          EnumFacing facing = state.getValue(AbstractBlockControllableSignalHead.FACING);
          if (hasPairedSignalAlong(world, pos, facing.rotateYCCW())) {
            mask |= MOUNT_SUPPRESS_LOW;
          }
          if (hasPairedSignalAlong(world, pos, facing.rotateY())) {
            mask |= MOUNT_SUPPRESS_HIGH;
          }
        }
      } else {
        if (hasPairedSignalAlong(world, pos, EnumFacing.DOWN)) {
          mask |= MOUNT_SUPPRESS_LOW;
        }
        if (hasPairedSignalAlong(world, pos, EnumFacing.UP)) {
          mask |= MOUNT_SUPPRESS_HIGH;
        }
      }
    }
    return mask;
  }

  /**
   * Whether a signal head sits one block along {@code dir}, or two through air -- doghouse add-ons
   * leave a gap.
   *
   * @param world the world
   * @param pos   this block's position
   * @param dir   the direction to look along
   *
   * @return true if a paired signal head was found
   */
  private static boolean hasPairedSignalAlong(World world, BlockPos pos, EnumFacing dir) {
    BlockPos adjacent = pos.offset(dir);
    if (world.getTileEntity(adjacent) instanceof TileEntityTrafficSignalHead) {
      return true;
    }
    if (world.isAirBlock(adjacent)) {
      return world.getTileEntity(pos.offset(dir, 2)) instanceof TileEntityTrafficSignalHead;
    }
    return false;
  }

  /**
   * How far from a head the block's layout detection looks for another head, in blocks along any
   * one axis: an add-on scans three up and down and three to either side for its main signal, and
   * the mount suppression looks two along its axis. A head appearing, going, or flipping inside
   * this reach can change another head's layout; outside it, nothing can.
   */
  private static final int LAYOUT_SCAN_REACH = 3;

  /**
   * Everything the renderer works out about this head's layout from its block and the heads
   * around it, derived once and kept until one of its inputs changes.
   *
   * <p>The renderer used to ask the block for all of it every frame: whether the head is
   * horizontal, its section positions (each of which asks again), its resting offset (which asks
   * again) and its tilt pivot. For an add-on every one of those asks scans up to fourteen
   * neighbouring block states for its main signal, so an add-on head paid for about five scans a
   * frame; a plain head paid a tile entity lookup for each. None of the answers change unless one
   * of these does:</p>
   * <ul>
   *   <li>this head's block or facing, or its section count -- checked on every read, since a
   *       block change reaches the client without any tile entity event;</li>
   *   <li>this head's own horizontal flip -- a sync, so {@link #readNBT} drops the layout;</li>
   *   <li>a head appearing, going, or flipping within {@link #LAYOUT_SCAN_REACH} -- that head's
   *       own {@link #onLoad}, {@link #invalidate}, {@link #onChunkUnload} or flip sync drops
   *       the layout of every head around it ({@link #dropNearbyLayouts});</li>
   *   <li>any other block beside it (the mount suppression looks through air) -- the client never
   *       hears {@code neighborChanged}, so the server's copy syncs this head when such a change
   *       moved its layout ({@link #onNeighbourChanged}), and the sync drops it here.</li>
   * </ul>
   *
   * <p>The span wire offset and the hand nudge are not in it: they have their own cadence and
   * are cheap reads of this tile entity, so the renderer still takes them live.</p>
   */
  public static final class RenderLayout {

    /** The block this was derived for. */
    final Block block;

    /** The facing this was derived for. */
    final EnumFacing facing;

    /** The section count this was derived for. */
    final int sectionCount;

    /** Whether the head draws in horizontal orientation. */
    public final boolean horizontal;

    /** Per-section Y positions, padded to the section count. Read only. */
    public final float[] sectionYPositions;

    /** Per-section X positions, padded to the section count. Read only. */
    public final float[] sectionXPositions;

    /** Per-section sizes, padded to the section count. Read only. */
    public final int[] sectionSizes;

    /** The head's own vertical offset before any span or nudge, in model units. */
    public final float restingSignalYOffset;

    /** Block offset to the main signal an add-on tilts about. Read only. */
    public final int[] tiltPivotOffset;

    /** The mount-edge suppression mask, for {@link #horizontal}. */
    public final int mountSuppression;

    RenderLayout(Block block, EnumFacing facing, int sectionCount, boolean horizontal,
        float[] sectionYPositions, float[] sectionXPositions, int[] sectionSizes,
        float restingSignalYOffset, int[] tiltPivotOffset, int mountSuppression) {
      this.block = block;
      this.facing = facing;
      this.sectionCount = sectionCount;
      this.horizontal = horizontal;
      this.sectionYPositions = sectionYPositions;
      this.sectionXPositions = sectionXPositions;
      this.sectionSizes = sectionSizes;
      this.restingSignalYOffset = restingSignalYOffset;
      this.tiltPivotOffset = tiltPivotOffset;
      this.mountSuppression = mountSuppression;
    }
  }

  /** The cached render layout, or null when it must be derived again. Client only in practice. */
  private transient RenderLayout renderLayout;

  /**
   * How far each incandescent lamp has heated or cooled, as the renderer last drew it. Client only,
   * made on the first frame that draws an incandescent section and never saved.
   */
  private transient IncandescentFade.Tracker incandescentFade;

  /** This head's incandescent fade tracker, made on first use. Called from the renderer only. */
  public IncandescentFade.Tracker getIncandescentFade() {
    IncandescentFade.Tracker tracker = incandescentFade;
    if (tracker == null) {
      tracker = new IncandescentFade.Tracker();
      incandescentFade = tracker;
    }
    return tracker;
  }

  /**
   * The last layout signature this head's server copy sent its clients, or
   * {@link #NO_LAYOUT_SIGNATURE} when none has been sent this session.
   */
  private transient long syncedLayoutSignature = NO_LAYOUT_SIGNATURE;

  /** {@link #syncedLayoutSignature} value meaning unknown; never a real signature. */
  private static final long NO_LAYOUT_SIGNATURE = Long.MIN_VALUE;

  /**
   * Returns this head's render layout, deriving it if it was dropped or its block, facing or
   * section count moved since. See {@link RenderLayout}.
   *
   * @param state        this block's current state; its block must be a signal head
   * @param facing       the state's facing, which the caller already holds
   * @param sectionCount how many sections are being drawn
   *
   * @return the layout, never null
   */
  public RenderLayout getRenderLayout(IBlockState state, EnumFacing facing, int sectionCount) {
    RenderLayout layout = renderLayout;
    Block block = state.getBlock();
    if (layout != null && layout.block == block && layout.facing == facing
        && layout.sectionCount == sectionCount) {
      return layout;
    }
    AbstractBlockControllableSignalHead signalBlock = (AbstractBlockControllableSignalHead) block;
    World world = getWorld();
    BlockPos pos = getPos();
    boolean horizontal = signalBlock.isHorizontal(world, pos);
    layout = new RenderLayout(block, facing, sectionCount, horizontal,
        padSectionYPositions(signalBlock.getSectionYPositions(sectionCount, world, pos),
            sectionCount),
        padSectionXPositions(signalBlock.getSectionXPositions(sectionCount, world, pos),
            sectionCount),
        padSectionSizes(signalBlock.getSectionSizes(sectionCount), sectionCount),
        signalBlock.getRestingSignalYOffset(world, pos),
        signalBlock.getTiltPivotOffset(world, pos),
        computeMountSuppression(world, horizontal, state));
    renderLayout = layout;
    return layout;
  }

  /**
   * Pads section Y positions to the section count, if the tile entity has more sections than the
   * block expects (a world migrated from the old three-section defaults), with the standard
   * stack spacing. Returns the array itself when no padding is needed.
   */
  static float[] padSectionYPositions(float[] positions, int sectionCount) {
    if (positions.length >= sectionCount) {
      return positions;
    }
    float[] padded = new float[sectionCount];
    System.arraycopy(positions, 0, padded, 0, positions.length);
    for (int i = positions.length; i < sectionCount; i++) {
      padded[i] = ((sectionCount - 1 - i) - (sectionCount - 1) / 2.0f) * 12.0f;
    }
    return padded;
  }

  /** As {@link #padSectionYPositions}, for X positions, which pad with zero. */
  static float[] padSectionXPositions(float[] positions, int sectionCount) {
    if (positions.length >= sectionCount) {
      return positions;
    }
    float[] padded = new float[sectionCount];
    System.arraycopy(positions, 0, padded, 0, positions.length);
    return padded;
  }

  /** As {@link #padSectionYPositions}, for section sizes, which pad with twelve inches. */
  static int[] padSectionSizes(int[] sizes, int sectionCount) {
    if (sizes.length >= sectionCount) {
      return sizes;
    }
    int[] padded = new int[sectionCount];
    System.arraycopy(sizes, 0, padded, 0, sizes.length);
    for (int i = sizes.length; i < sectionCount; i++) padded[i] = 12;
    return padded;
  }

  /** Drops the cached render layout and mount-edge suppression; the next frame re-derives them. */
  public void invalidateRenderLayout() {
    renderLayout = null;
    pitchPivot = null;
    invalidateMountSuppression();
    poleTop = null;
    clusterPedestalTick = Long.MIN_VALUE;
    armTubeTick = Long.MIN_VALUE;
  }

  /** No tube found; see {@link #getArmTube}. */
  private static final float[] NO_ARM_TUBE = new float[0];

  /** How often, in ticks, the tube a mount reaches for is looked up again. */
  private static final int ARM_TUBE_REFRESH_TICKS = 20;

  private transient float[] armTube;
  private transient long armTubeTick = Long.MIN_VALUE;
  private transient int armTubeKey;

  /**
   * The tube this head's built-in mount reaches for, from {@link SignalHeadArmTube}: the arm
   * behind it for a {@link SignalHeadMountType#PLUMBIZER} mount, the one over it for an
   * {@link SignalHeadMountType#OVERHEAD} one. Kept for a second and dropped with the render
   * layout, since an arm can be extended or broken a few blocks away without a neighbour change
   * reaching this head.
   *
   * @param overhead whether to look above rather than behind
   * @param firstDy  for {@code overhead}, the first block up the head's body does not reach into
   * @param facing   the head's facing
   *
   * @return {@code {x, y, z, radius}} relative to this block's corner, in sixteenths and world
   *     axes, or {@code null} if there is nothing to reach
   */
  @Nullable
  public float[] getArmTube(boolean overhead, int firstDy, EnumFacing facing) {
    World world = getWorld();
    if (world == null) {
      return null;
    }
    long now = world.getTotalWorldTime();
    int key = (overhead ? 1 : 0) | (firstDy << 1) | (facing.getHorizontalIndex() << 8);
    if (armTube == null || key != armTubeKey || now - armTubeTick >= ARM_TUBE_REFRESH_TICKS
        || now < armTubeTick) {
      float[] found = overhead ? SignalHeadArmTube.above(world, pos, firstDy)
          : SignalHeadArmTube.behind(world, pos, facing);
      armTube = found == null ? NO_ARM_TUBE : found;
      armTubeKey = key;
      armTubeTick = now;
    }
    return armTube.length == 0 ? null : armTube;
  }

  /** How many heads a column may hold above or below a head, for {@link #columnTop}. */
  private static final int COLUMN_MAX_STEPS = 3;

  /**
   * The highest head of the column a head is in: heads stacked straight up from it, looking
   * through one air block between two heads (a double-arrow add-on's gap).
   *
   * @param world the world
   * @param from  a head's position
   *
   * @return the top head's position; {@code from} when nothing is stacked on it
   */
  public static BlockPos columnTop(World world, BlockPos from) {
    return columnEnd(world, from, EnumFacing.UP);
  }

  /** As {@link #columnTop}, downward: the lowest head of the column. */
  public static BlockPos columnBottom(World world, BlockPos from) {
    return columnEnd(world, from, EnumFacing.DOWN);
  }

  private static BlockPos columnEnd(World world, BlockPos from, EnumFacing dir) {
    BlockPos end = from;
    for (int i = 0; i < COLUMN_MAX_STEPS; i++) {
      BlockPos next = end.offset(dir);
      if (isHead(world, next)) {
        end = next;
      } else if (world.isAirBlock(next) && isHead(world, next.offset(dir))) {
        end = next.offset(dir);
      } else {
        break;
      }
    }
    return end;
  }

  private static boolean isHead(World world, BlockPos pos) {
    return world.isBlockLoaded(pos)
        && world.getBlockState(pos).getBlock() instanceof AbstractBlockControllableSignalHead;
  }

  /** Whether a signal cluster pedestal holds this head; see {@link #isOnClusterPedestal}. */
  private transient boolean clusterPedestal;

  /** The tick {@link #clusterPedestal} was read at. */
  private transient long clusterPedestalTick = Long.MIN_VALUE;

  /** {@link SignalMountEpoch#current()} as it was when {@link #clusterPedestal} was read. */
  private transient int clusterPedestalStamp;

  /**
   * Whether a signal cluster pedestal mount ({@link BlockSignalClusterPedestal}) holds this head:
   * one stands beside some head of this head's column, level with it or up to
   * {@link TileEntitySignalClusterPedestal#MAX_RISE} blocks below it. The mount then draws the
   * bracketing, so the head draws none of its own. Good until {@link SignalMountEpoch} advances,
   * which a pedestal does when it appears or goes, and a head of the column when it does.
   *
   * @return true when a cluster pedestal holds this head
   */
  public boolean isOnClusterPedestal() {
    World world = getWorld();
    if (world == null) {
      return false;
    }
    long now = world.getTotalWorldTime();
    if (SignalMountEpoch.isFresh(clusterPedestalStamp, clusterPedestalTick, now, pos)) {
      return clusterPedestal;
    }
    int stamp = SignalMountEpoch.beginReading();
    boolean heldValid = clusterPedestalTick != Long.MIN_VALUE && clusterPedestalStamp == stamp;
    boolean held = clusterPedestal;
    clusterPedestal = readClusterPedestal(world);
    if (heldValid && held != clusterPedestal) {
      SignalMountEpoch.noteFallbackCorrection("cluster pedestal", pos);
    }
    clusterPedestalStamp = stamp;
    clusterPedestalTick = now;
    return clusterPedestal;
  }

  /** Derives {@link #isOnClusterPedestal} from the world, uncached. */
  private boolean readClusterPedestal(World world) {
    boolean clusterPedestal = false;
    BlockPos bottom = columnBottom(world, pos);
    BlockPos top = columnTop(world, pos);
    for (int y = bottom.getY(); y <= top.getY() && !clusterPedestal; y++) {
      BlockPos member = new BlockPos(pos.getX(), y, pos.getZ());
      if (!isHead(world, member)) {
        continue;
      }
      // Beside it, level with it or up to MAX_RISE blocks below (a cluster carried up its post).
      for (int dy = 0; dy >= -TileEntitySignalClusterPedestal.MAX_RISE && !clusterPedestal;
          dy--) {
        for (int dx = -1; dx <= 1 && !clusterPedestal; dx++) {
          for (int dz = -1; dz <= 1; dz++) {
            BlockPos beside = member.add(dx, dy, dz);
            if ((dx != 0 || dz != 0) && world.isBlockLoaded(beside)
                && world.getBlockState(beside).getBlock() instanceof BlockSignalClusterPedestal) {
              clusterPedestal = true;
              break;
            }
          }
        }
      }
    }
    return clusterPedestal;
  }

  /** How many heads a column standing on a pole-top mount may hold, counting the bottom one. */
  private static final int POLE_TOP_MAX_STACK = 6;

  /**
   * How far this head moves forward onto a pole-top mount, and whether it is the head standing
   * on the mount, with the stamp that says how long the reading is good for. One immutable
   * object, for the reason {@link SpanReading} is.
   *
   * <p>Dropped on a neighbour change, and good until {@link SignalMountEpoch} advances. A mount
   * placed under the bottom of a stack reaches the heads higher up that way: the bottom head is
   * the mount's neighbour, its server copy sees its own step change ({@link #flushLayoutSync})
   * and advances, and the sync it sends makes the client advance too.
   */
  private static final class PoleTopReading {

    final float forward;
    final boolean base;
    final int stamp;
    final long tick;

    PoleTopReading(float forward, boolean base, int stamp, long tick) {
      this.forward = forward;
      this.base = base;
      this.stamp = stamp;
      this.tick = tick;
    }
  }

  /** The current pole-top reading, or null when it must be derived. */
  private transient volatile PoleTopReading poleTop;

  /**
   * How far this head moves forward, toward its face, so a pole-top mount's pole stands under the
   * middle of its housing, in model units; zero when it is not on one.
   *
   * <p>A head stands on a mount when the block under it is an {@link ICsmSignalPoleTopMount}; a
   * head stacked on such a head, through a column of heads, moves with it, and so does an add-on
   * whose main signal does ({@code getTiltPivotOffset}). They all move by the bottom head's
   * amount, so a stack stays aligned: the distance from its housing's mount point (where a rear
   * bracket would bolt on, after the small-head push-back) to the block's centre.</p>
   *
   * @return the forward shift, in model units, never negative
   */
  public float getPoleTopForward() {
    return readPoleTop().forward;
  }

  private PoleTopReading readPoleTop() {
    World world = getWorld();
    long now = world == null ? 0L : world.getTotalWorldTime();
    PoleTopReading held = poleTop;
    if (held != null && SignalMountEpoch.isFresh(held.stamp, held.tick, now, pos)) {
      return held;
    }
    int stamp = SignalMountEpoch.beginReading();
    boolean poleTopBase = false;
    // Answer zero to anything the walk below asks back (an add-on's pivot reads the heads around
    // it, which may ask this head where it is), so it cannot recurse.
    poleTop = new PoleTopReading(0.0f, false, stamp, now);
    float forward = 0.0f;
    if (world != null) {
      BlockPos base = poleTopBaseBelow(world, pos);
      if (base == null) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() instanceof AbstractBlockControllableSignalHead) {
          int[] pivot = ((AbstractBlockControllableSignalHead) state.getBlock())
              .getTiltPivotOffset(world, pos);
          if (pivot[0] != 0 || pivot[1] != 0 || pivot[2] != 0) {
            base = poleTopBaseBelow(world, pos.add(pivot[0], pivot[1], pivot[2]));
          }
        }
      } else {
        poleTopBase = base.equals(pos);
      }
      if (base != null) {
        forward = poleTopForwardOf(world, base);
      }
    }
    if (held != null && held.stamp == stamp
        && (held.forward != forward || held.base != poleTopBase)) {
      SignalMountEpoch.noteFallbackCorrection("pole-top step", pos);
    }
    PoleTopReading fresh = new PoleTopReading(forward, poleTopBase, stamp, now);
    poleTop = fresh;
    return fresh;
  }

  /** Whether this head itself stands on a pole-top mount. */
  public boolean standsOnPoleTopMount() {
    return readPoleTop().base;
  }

  /**
   * The bottom head of the column of heads {@code from} is in, if that column stands on a
   * pole-top mount; otherwise null. Looks through one air block between two heads, as the mount
   * suppression does ({@link #hasPairedSignalAlong}): a double-arrow add-on's main signal stands
   * a block clear of it.
   */
  private static BlockPos poleTopBaseBelow(World world, BlockPos from) {
    BlockPos head = from;
    for (int i = 0; i < POLE_TOP_MAX_STACK; i++) {
      if (!(world.getBlockState(head).getBlock() instanceof AbstractBlockControllableSignalHead)) {
        return null;
      }
      BlockPos below = head.down();
      if (world.getBlockState(below).getBlock() instanceof ICsmSignalPoleTopMount) {
        return head;
      }
      if (world.isAirBlock(below) && world.getBlockState(below.down()).getBlock()
          instanceof AbstractBlockControllableSignalHead) {
        below = below.down();
      }
      head = below;
    }
    return null;
  }

  /** The forward shift the head at {@code base}, standing on a pole-top mount, takes. */
  private static float poleTopForwardOf(World world, BlockPos base) {
    TileEntity tileEntity = world.getTileEntity(base);
    IBlockState state = world.getBlockState(base);
    if (!(tileEntity instanceof TileEntityTrafficSignalHead)
        || !(state.getBlock() instanceof AbstractBlockControllableSignalHead)) {
      return 0.0f;
    }
    AbstractBlockControllableSignalHead block =
        (AbstractBlockControllableSignalHead) state.getBlock();
    TrafficSignalSectionInfo[] infos = ((TileEntityTrafficSignalHead) tileEntity).getSectionInfos();
    int count = infos.length;
    if (count == 0) {
      return 0.0f;
    }
    int[] sizes = padSectionSizes(block.getSectionSizes(count), count);
    float[] ys = padSectionYPositions(block.getSectionYPositions(count, world, base), count);
    int bottom = 0;
    float bottomY = Float.MAX_VALUE;
    for (int i = 0; i < count; i++) {
      float y = ys[i] - sizes[i] / 2.0f;
      if (y < bottomY) {
        bottomY = y;
        bottom = i;
      }
    }
    float anchor = TrafficSignalVertexData.mountAnchorZ(infos, sizes, bottom)
        + TrafficSignalBoundingBoxHelper.computeZPushBack(sizes);
    return Math.max(0.0f, anchor - 8.0f);
  }

  /**
   * Called from the block's {@code neighborChanged}. Drops the cached answers, and on the server
   * arranges for {@link #flushLayoutSync} to sync this head if the change moved anything its
   * layout depends on: the client never hears {@code neighborChanged}, and its {@link #readNBT}
   * drops the layout when the sync lands.
   *
   * <p>Deferred by {@link #LAYOUT_SYNC_DELAY_TICKS}, because a tile entity sync goes out at once
   * while the block change that caused it goes out with the chunk's batched changes at the next
   * world tick. Sent straight away, the sync would reach the client first, the client would
   * re-derive the layout against the world as it was, and nothing would correct it.</p>
   *
   * @param world the world
   * @param state this block's current state
   */
  public void onNeighbourChanged(World world, IBlockState state) {
    invalidateRenderLayout();
    if (world.isRemote || layoutSyncPending) {
      return;
    }
    layoutSyncPending = true;
    world.scheduleUpdate(pos, state.getBlock(), LAYOUT_SYNC_DELAY_TICKS);
  }

  /**
   * Syncs this head to its clients if a neighbour change noted by {@link #onNeighbourChanged}
   * moved its layout. Called from the block's scheduled {@code updateTick}; a no-op otherwise.
   *
   * <p>Only on a change. A signal controller setting a head's colour notifies that head's
   * neighbours, and a stacked or add-on head is a neighbour, so an unconditional sync would send a
   * packet -- and force a display list recompile -- for every such head on every phase change.</p>
   *
   * @param world the world
   * @param state this block's current state
   */
  public void flushLayoutSync(World world, IBlockState state) {
    if (world.isRemote || !layoutSyncPending) {
      return;
    }
    layoutSyncPending = false;
    if (!(state.getBlock() instanceof AbstractBlockControllableSignalHead)) {
      return;
    }
    // Do not load a neighbouring chunk to answer this; send the sync instead.
    long signature = world.isAreaLoaded(pos, LAYOUT_SCAN_REACH)
        ? computeLayoutSignature(world, state)
        : NO_LAYOUT_SIGNATURE;
    if (signature == NO_LAYOUT_SIGNATURE || signature != syncedLayoutSignature) {
      syncedLayoutSignature = signature;
      // The heads stacked on this one take its pole-top step and are not neighbours of whatever
      // changed, so nothing else tells them. The sync carries the signature, and a client that
      // sees it change advances its own side (readNBT).
      SignalMountEpoch.advance();
      syncServerToClient(world);
    }
  }

  /**
   * Ticks from a neighbour change to the layout sync it may cause. Two, so the sync is sent after
   * the world tick that sends the block change, wherever in a tick the change happened (the
   * network phase runs after the world tick; a scheduled update runs before it).
   */
  private static final int LAYOUT_SYNC_DELAY_TICKS = 2;

  /** Whether a layout sync is scheduled on the server; see {@link #onNeighbourChanged}. */
  private transient boolean layoutSyncPending = false;

  /**
   * Packs what the neighbours decide about this head's layout into one number: whether it is
   * horizontal, its mount-edge suppression and its tilt pivot. The rest of the layout follows from
   * these and the head's own block and data. Bit 0 horizontal, bits 1-2 suppression, then the
   * pivot's x, y and z, each offset by eight, in four bits apiece (the pivot is at most
   * {@link #LAYOUT_SCAN_REACH} from the head).
   */
  private long computeLayoutSignature(World world, IBlockState state) {
    AbstractBlockControllableSignalHead signalBlock =
        (AbstractBlockControllableSignalHead) state.getBlock();
    boolean horizontal = signalBlock.isHorizontal(world, pos);
    int[] pivot = signalBlock.getTiltPivotOffset(world, pos);
    // Read afresh: the neighbour change that led here dropped them (onNeighbourChanged), but
    // something may have asked since.
    poleTop = null;
    clusterPedestalTick = Long.MIN_VALUE;
    PoleTopReading step = readPoleTop();
    return (horizontal ? 1L : 0L)
        | ((long) computeMountSuppression(world, horizontal, state) << 1)
        | ((long) ((pivot[0] + 8) & 0xF) << 3)
        | ((long) ((pivot[1] + 8) & 0xF) << 7)
        | ((long) ((pivot[2] + 8) & 0xF) << 11)
        | ((long) (Math.round(step.forward * 4.0f) & 0xFF) << 15)
        | (step.base ? 1L << 23 : 0L)
        | (isOnClusterPedestal() ? 1L << 24 : 0L);
  }

  /**
   * Drops the render layout of every head within {@link #LAYOUT_SCAN_REACH} of this one along
   * each axis, on the client. Called when this head appears, goes, or changes its horizontal
   * flip -- the only things about it that another head's layout reads. Looks only at tile
   * entities that already exist, so it never creates one or loads a chunk.
   */
  private void dropNearbyLayouts() {
    World world = getWorld();
    if (world == null || !world.isRemote) {
      return;
    }
    for (EnumFacing dir : EnumFacing.VALUES) {
      for (int distance = 1; distance <= LAYOUT_SCAN_REACH; distance++) {
        BlockPos other = pos.offset(dir, distance);
        if (world.isOutsideBuildHeight(other) || !world.isBlockLoaded(other)) {
          break;
        }
        TileEntity tileEntity = world.getChunk(other)
            .getTileEntity(other, Chunk.EnumCreateEntityType.CHECK);
        if (tileEntity instanceof TileEntityTrafficSignalHead) {
          ((TileEntityTrafficSignalHead) tileEntity).invalidateRenderLayout();
        }
      }
    }
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (world != null && !world.isRemote) {
      fillMissingSections();
      advanceAging();
    }
    // A head appearing can make an add-on near it horizontal, or pair a mount bracket end.
    dropNearbyLayouts();
    // And it is what a hanger over it, a pedestal beside it and the heads of its column read.
    SignalMountEpoch.advance();
  }

  /**
   * Gives a head saved with no sections the ones its block is placed with, so it draws and every
   * tool can edit it. Done on load rather than on read, because the block is needed for it.
   */
  private void fillMissingSections() {
    if (sectionInfos != null && sectionInfos.length > 0) {
      return;
    }
    Block block = getBlockType();
    if (block instanceof AbstractBlockControllableSignalHead) {
      sectionInfos = ((AbstractBlockControllableSignalHead) block)
          .getDefaultTrafficSignalSectionInfo();
      markDirty();
    }
  }

  /**
   * What the hardware round this head, and the heads stacked on it, read from its tile entity:
   * how many sections it has and each one's body style (a pole-top step is measured from the
   * housing's rear, {@code TrafficSignalVertexData.mountAnchorZ}), its nudge, its flip and its
   * tilt. A sync that changes none of these (a flashing arrow's state, a bulb ageing) moves
   * nothing, and must not make every head in the world derive its mounting again.
   */
  private long mountSignature() {
    int styles = 0;
    if (sectionInfos != null) {
      for (TrafficSignalSectionInfo info : sectionInfos) {
        styles = styles * 31
            + (info == null || info.getBodyStyle() == null ? 0 : info.getBodyStyle().ordinal() + 1);
      }
    }
    return (sectionInfos == null ? 0 : sectionInfos.length)
        | ((long) (nudgeForward & 0xFF) << 8)
        | ((long) (nudgeSide & 0xFF) << 16)
        | (horizontalFlip ? 1L << 24 : 0L)
        | ((long) (bodyTilt == null ? 0 : bodyTilt.ordinal() + 1) << 25)
        | ((long) (bodyPitch == null ? 0 : bodyPitch.ordinal() & 0x3) << 29)
        | ((long) styles << 32);
  }

  /** {@link #mountSignature} as it was when this head was last sent to its clients. */
  private transient long sentMountSignature = NO_LAYOUT_SIGNATURE;

  /** Whether this head has read its data at least once; see {@link #readNBT}. */
  private transient boolean mountDataRead;

  /** Update-tag key for {@link #syncedLayoutSignature}. Sent to clients, never saved. */
  private static final String LAYOUT_SIGNATURE_SYNC_KEY = "lSg";

  /** The last {@link #LAYOUT_SIGNATURE_SYNC_KEY} value this client received. */
  private transient long receivedLayoutSignature = NO_LAYOUT_SIGNATURE;

  /**
   * Adds the server's layout signature to what a client is sent, so the client can tell a sync
   * that followed a neighbour change moving this head's mounting from one that changed a lamp.
   */
  @Override
  public NBTTagCompound getUpdateTag() {
    NBTTagCompound tag = super.getUpdateTag();
    tag.setLong(LAYOUT_SIGNATURE_SYNC_KEY, syncedLayoutSignature);
    // Every setter that changes this head's shape syncs it, so this is the one place the server
    // side learns of all of them. The client learns from the sync itself (readNBT).
    long signature = mountSignature();
    if (signature != sentMountSignature) {
      sentMountSignature = signature;
      SignalMountEpoch.advance();
    }
    return tag;
  }

  /**
   * How far, in blocks, a head can be drawn from its own block along any axis: the most a span
   * hanger may lower it plus the most a builder may nudge it.
   *
   * <p>One number, derived from the two limits rather than guessed, because it pads two frustum
   * boxes that have to agree -- this one and the backplate's. A box that ignored the displacement
   * culled a hung head the moment its <em>block</em> left the screen, while its housing was still
   * plainly in view a block and a half lower.
   */
  public static final double MAX_DISPLACEMENT_BLOCKS =
      SpanWireManager.MAX_HANGER_DROP + MAX_NUDGE / 16.0;

  /**
   * Returns an expanded render bounding box so Minecraft's frustum culling doesn't hide
   * the signal TESR when sections extend beyond the block position (e.g., 3-section
   * vertical signals extend ~1.5 blocks above and below center, plus visors), padded further
   * by {@link #MAX_DISPLACEMENT_BLOCKS} so a head hung from a span or nudged by hand is still
   * inside the box wherever it has been drawn.
   */
  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    if (CsmRenderToggles.signalLayoutPerFrame) {
      return computeRenderBoundingBox();
    }
    // Asked for every frame by the frustum check, and it depends on nothing but the position: keep
    // the one box (it is immutable) rather than allocating two per head per frame.
    AxisAlignedBB box = cachedRenderBoundingBox;
    if (box == null || cachedRenderBoundingBoxPos != pos) {
      box = computeRenderBoundingBox();
      cachedRenderBoundingBox = box;
      cachedRenderBoundingBoxPos = pos;
    }
    return box;
  }

  private AxisAlignedBB computeRenderBoundingBox() {
    return new AxisAlignedBB(
        pos.getX() - 1.0, pos.getY() - 1.0, pos.getZ() - 1.0,
        pos.getX() + 2.0, pos.getY() + 2.0, pos.getZ() + 2.0)
        .grow(MAX_DISPLACEMENT_BLOCKS);
  }

  /** {@link #getRenderBoundingBox()}'s cached box, and the position it was built for. */
  private transient AxisAlignedBB cachedRenderBoundingBox;
  private transient BlockPos cachedRenderBoundingBoxPos;

  /**
   * The key used to store the section info compound in NBT data. Shortened from the historical
   * {@code sectionInfos} literal; reads fall back to {@link #LEGACY_SECTION_INFOS_KEY} for
   * worlds saved before this optimization.
   *
   * @since 1.0
   */
  private static final String SECTION_INFOS_KEY = "sInfs";

  /** Legacy long-form counterpart of {@link #SECTION_INFOS_KEY}. Read-only. */
  private static final String LEGACY_SECTION_INFOS_KEY = "sectionInfos";

  /**
   * The key used to store the body tilt in NBT data.
   *
   * @since 1.0
   */
  private static final String BODY_TILT_KEY = "tlt";

  /** How far this head is nudged along the way it faces, in model units. */
  private static final String NUDGE_FORWARD_KEY = "ndF";

  /** How far this head is nudged across the way it faces, in model units. */
  private static final String NUDGE_SIDE_KEY = "ndS";

  /** Legacy long-form counterpart of {@link #BODY_TILT_KEY}. Read-only. */
  private static final String LEGACY_BODY_TILT_KEY = "bodyTilt";

  /**
   * How far this head is tipped forward to look down at the road, as a
   * {@link TrafficSignalBodyPitch} ordinal. Written only when set.
   */
  private static final String BODY_PITCH_KEY = "ptc";

  /** Whether this head's plain visors sit level rather than tipped down. Written only when set. */
  private static final String VISOR_LEVEL_KEY = "vLv";

  /**
   * The key used to store the section count inside the section info NBT data. Nested key — kept
   * short; not migrated because it only appears as a child of {@link #SECTION_INFOS_KEY}.
   *
   * @since 1.0
   */
  private static final String SECTION_INFO_COMPOUND_COUNT_KEY = "count";

  /**
   * The key prefix used to store each section info in the section info NBT data. Nested — kept.
   *
   * @since 1.0
   */
  private static final String SECTION_INFO_COMPOUND_KEY_PREFIX = "s_";

  /**
   * The current visor type.
   *
   * @since 1.0
   */
  private TrafficSignalSectionInfo[] sectionInfos = {};


  /**
   * The current body tilt.
   *
   * @since 1.0
   */
  private TrafficSignalBodyTilt bodyTilt = TrafficSignalBodyTilt.NONE;

  /** How far the whole head is tipped forward; see {@link TrafficSignalBodyPitch}. */
  private TrafficSignalBodyPitch bodyPitch = TrafficSignalBodyPitch.NONE;

  /**
   * Whether the visors that can sit level do: see
   * {@link TrafficSignalVisorType#keepsDownwardTilt()} for the ones that cannot.
   */
  private boolean visorsLevel = false;

  /**
   * Flash pattern for this head's flashing bulbs. Stored as the pattern's ordinal.
   */
  private static final String FLASH_PATTERN_KEY = "flsP";
  /**
   * Legacy boolean counterpart of {@link #FLASH_PATTERN_KEY}, from before the setting grew a
   * third pattern. Read-only: {@code true} migrates to {@link TrafficSignalFlashPattern#B}.
   */
  private static final String LEGACY_ALTERNATE_FLASH_KEY = "altF";
  /** Legacy long-form counterpart of {@link #LEGACY_ALTERNATE_FLASH_KEY}. Read-only. */
  private static final String LEGACY_ALTERNATE_FLASH_LONG_KEY = "alternateFlash";
  private TrafficSignalFlashPattern flashPattern = TrafficSignalFlashPattern.OFF;

  /**
   * Player-set horizontal-orientation override. When {@code true}, the signal renders in
   * horizontal mode even if its block class isn't statically horizontal. The block's
   * {@code isHorizontal(world, pos)} reads this flag (gated on the block's
   * {@code allowsHorizontalFlip()}) so the TESR, add-on detection, and mount kit layout
   * all pick up the change without needing a separate horizontal block variant.
   */
  private static final String HORIZONTAL_FLIP_KEY = "hF";
  /** Legacy long-form counterpart of {@link #HORIZONTAL_FLIP_KEY}. Read-only. */
  private static final String LEGACY_HORIZONTAL_FLIP_KEY = "horizontalFlip";
  private boolean horizontalFlip = false;

  /**
   * Player-selected bracket hardware style. The TESR renders matching geometry around the
   * signal body at render time; add-on-aware suppression logic hides the bracket on the
   * edge touching an adjacent stacked signal so the hardware doesn't double up.
   */
  private static final String MOUNT_TYPE_KEY = "mT";
  /** Legacy long-form counterpart of {@link #MOUNT_TYPE_KEY}. Read-only. */
  private static final String LEGACY_MOUNT_TYPE_KEY = "mountType";
  private SignalHeadMountType mountType = SignalHeadMountType.NONE;

  /**
   * Paint color for the bracket hardware. Shares the {@link TrafficSignalBodyColor} palette
   * with the body/door/visor for a consistent finish without introducing a new enum.
   */
  private static final String MOUNT_COLOR_KEY = "mC";
  /** Legacy long-form counterpart of {@link #MOUNT_COLOR_KEY}. Read-only. */
  private static final String LEGACY_MOUNT_COLOR_KEY = "mountColor";
  private TrafficSignalBodyColor mountColor = TrafficSignalBodyColor.FLAT_BLACK;

  /**
   * The ground area this head has been programmed to be seen from, as one int array of block
   * triples. Written only when set, so a head nobody has programmed keeps the tags it always had.
   */
  private static final String VISIBILITY_AREA_KEY = "vA";

  /**
   * Where a programmable visibility visor lights, and where a horizontal louver aims. One per head
   * rather than per section because that is what a real install has: the technician masks every
   * section of a head for the same lane. {@code null} until programmed with the visibility
   * programmer tool. Not part of the copy/paste appearance clipboard, since an area is a place
   * and not a look.
   */
  @javax.annotation.Nullable
  private SignalVisibilityArea visibilityArea;

  private boolean dirty = true;
  private boolean powerLossOff = true;

  /**
   * Whether the controller is currently commanding this head to display the permissive
   * flashing yellow arrow (FYA). The block's {@code COLOR} property stays at green (2) while
   * this is set; heads with a bimodal section use the flag to choose between the solid green
   * arrow and the flashing yellow arrow. Persisted and synced to the client.
   */
  private static final String FYA_ACTIVE_KEY = "fya";
  private boolean fyaActive = false;

  /**
   * Whether the controller is commanding red+amber, the European indication shown for a moment
   * before green. The block's {@code COLOR} property stays at red (0) while this is set, so
   * everything that reads the colour (the conflict monitor among it) sees red; the head lights
   * its amber sections beside its red ones. Persisted and synced to the client; absent means
   * not active, so a head that never had it keeps the tag it always had.
   */
  private static final String RED_AMBER_ACTIVE_KEY = "rAm";
  private boolean redAmberActive = false;

  /**
   * Whether the controller is commanding the green flash, the last moments of a green flashing
   * before its yellow. The block's {@code COLOR} property stays at green (2) while this is set;
   * the head flashes the sections it lights for green. Persisted and synced to the client; absent
   * means not active, so a head that never had it keeps the tag it always had.
   */
  private static final String GREEN_FLASH_ACTIVE_KEY = "gFl";
  private boolean greenFlashActive = false;

  // Bulb aging fields (short-form keys; LEGACY_* variants retained for back-compat reads)
  private static final String AGING_ENABLED_KEY = "agE";
  private static final String LEGACY_AGING_ENABLED_KEY = "agingEnabled";
  private static final String AGING_LAST_DAY_KEY = "agD";
  private static final String LEGACY_AGING_LAST_DAY_KEY = "lastAgingDay";
  private static final String AGING_STATES_KEY = "agS";
  private static final String LEGACY_AGING_STATES_KEY = "bulbAgingStates";
  private static final String AGING_SEED_KEY = "agSd";
  private static final String LEGACY_AGING_SEED_KEY = "agingSeed";
  public static final int AGING_HEALTHY = 0;
  public static final int AGING_FAILING = 1;
  public static final int AGING_DEAD = 2;
  public static final int AGING_STATE_COUNT = 3;
  private static final double CHANCE_HEALTHY_TO_FAILING = 0.00025; // 0.025% per day
  private static final double CHANCE_FAILING_TO_DEAD = 0.005;     // 0.5% per day
  private static final int MAX_CATCHUP_DAYS = 365;

  /**
   * The most sections a head is read with. The longest real head has five; the count comes from
   * saved data, which a placed item can carry, so it is capped before anything is allocated.
   */
  static final int MAX_SECTIONS = 16;

  private boolean agingEnabled = false;
  private long lastAgingDay = -1L;
  private int[] bulbAgingStates = new int[0];
  private long agingSeed = 0L;

  /**
   * Constructs a new TileEntityTrafficSignalHead instance.
   *
   * @since 1.0
   */
  public TileEntityTrafficSignalHead() {
    super();

    // Initialize the section infos with default values
    sectionInfos= new TrafficSignalSectionInfo[]{};
  }

  public TileEntityTrafficSignalHead(TrafficSignalSectionInfo[] sectionInfos) {
    super();

    // Initialize the section infos with the provided values
    this.sectionInfos = sectionInfos;
  }

  /**
   * Processes the reading of the tile entity's NBT data from the supplied NBT tag compound.
   *
   * @param compound the NBT tag compound to read the tile entity's NBT data from
   *
   * @since 2.0
   */
  @Override
  public void readNBT(NBTTagCompound compound) {
    boolean horizontalFlipBefore = horizontalFlip;
    long mountSignatureBefore = mountSignature();

    // Get the traffic signal section infos
    readSectionInfo(compound);

    // Get the body tilt
    if (compound.hasKey(BODY_TILT_KEY)) {
      bodyTilt = TrafficSignalBodyTilt.fromNBT(compound.getInteger(BODY_TILT_KEY));
    } else if (compound.hasKey(LEGACY_BODY_TILT_KEY)) {
      bodyTilt = TrafficSignalBodyTilt.fromNBT(compound.getInteger(LEGACY_BODY_TILT_KEY));
    }
    // All four are written only when set, so a missing tag is the default, not "keep what was
    // there": a head nudged back to the middle syncs with no nudge tag at all.
    bodyPitch = TrafficSignalBodyPitch.fromNBT(compound.getInteger(BODY_PITCH_KEY));
    visorsLevel = compound.getBoolean(VISOR_LEVEL_KEY);
    nudgeForward = clampNudge(compound.getInteger(NUDGE_FORWARD_KEY));
    nudgeSide = clampNudge(compound.getInteger(NUDGE_SIDE_KEY));

    // Get the flash pattern. Signals saved before the pattern existed carry a boolean that
    // only distinguished the normal flash from its wig-wag counterpart, under either the short
    // or the long-form key; both migrate to the equivalent pattern.
    if (compound.hasKey(FLASH_PATTERN_KEY)) {
      flashPattern = TrafficSignalFlashPattern.fromNBT(compound.getInteger(FLASH_PATTERN_KEY));
    } else if (compound.hasKey(LEGACY_ALTERNATE_FLASH_KEY)) {
      flashPattern = TrafficSignalFlashPattern.fromLegacyAlternateFlash(
          compound.getBoolean(LEGACY_ALTERNATE_FLASH_KEY));
    } else if (compound.hasKey(LEGACY_ALTERNATE_FLASH_LONG_KEY)) {
      flashPattern = TrafficSignalFlashPattern.fromLegacyAlternateFlash(
          compound.getBoolean(LEGACY_ALTERNATE_FLASH_LONG_KEY));
    }

    // Get the FYA (permissive flashing yellow arrow) state; absent means not active
    fyaActive = compound.hasKey(FYA_ACTIVE_KEY) && compound.getBoolean(FYA_ACTIVE_KEY);

    // Get the red+amber state; absent means not active
    redAmberActive = compound.hasKey(RED_AMBER_ACTIVE_KEY)
        && compound.getBoolean(RED_AMBER_ACTIVE_KEY);

    // Get the green flash state; absent means not active
    greenFlashActive = compound.hasKey(GREEN_FLASH_ACTIVE_KEY)
        && compound.getBoolean(GREEN_FLASH_ACTIVE_KEY);

    // Get the horizontal-flip setting
    if (compound.hasKey(HORIZONTAL_FLIP_KEY)) {
      horizontalFlip = compound.getBoolean(HORIZONTAL_FLIP_KEY);
    } else if (compound.hasKey(LEGACY_HORIZONTAL_FLIP_KEY)) {
      horizontalFlip = compound.getBoolean(LEGACY_HORIZONTAL_FLIP_KEY);
    }

    // Get the mount type + color
    if (compound.hasKey(MOUNT_TYPE_KEY)) {
      mountType = SignalHeadMountType.fromNBT(compound.getInteger(MOUNT_TYPE_KEY));
    } else if (compound.hasKey(LEGACY_MOUNT_TYPE_KEY)) {
      mountType = SignalHeadMountType.fromNBT(compound.getInteger(LEGACY_MOUNT_TYPE_KEY));
    }
    if (compound.hasKey(MOUNT_COLOR_KEY)) {
      mountColor = TrafficSignalBodyColor.fromNBT(compound.getInteger(MOUNT_COLOR_KEY));
    } else if (compound.hasKey(LEGACY_MOUNT_COLOR_KEY)) {
      mountColor = TrafficSignalBodyColor.fromNBT(compound.getInteger(LEGACY_MOUNT_COLOR_KEY));
    }

    // Get the programmed visibility area; absent or malformed means none
    visibilityArea = compound.hasKey(VISIBILITY_AREA_KEY)
        ? SignalVisibilityArea.fromIntArray(compound.getIntArray(VISIBILITY_AREA_KEY))
        : null;

    // Get aging settings
    if (compound.hasKey(AGING_ENABLED_KEY)) {
      agingEnabled = compound.getBoolean(AGING_ENABLED_KEY);
    } else if (compound.hasKey(LEGACY_AGING_ENABLED_KEY)) {
      agingEnabled = compound.getBoolean(LEGACY_AGING_ENABLED_KEY);
    }
    if (compound.hasKey(AGING_LAST_DAY_KEY)) {
      lastAgingDay = compound.getLong(AGING_LAST_DAY_KEY);
    } else if (compound.hasKey(LEGACY_AGING_LAST_DAY_KEY)) {
      lastAgingDay = compound.getLong(LEGACY_AGING_LAST_DAY_KEY);
    }
    if (compound.hasKey(AGING_STATES_KEY)) {
      bulbAgingStates = compound.getIntArray(AGING_STATES_KEY);
    } else if (compound.hasKey(LEGACY_AGING_STATES_KEY)) {
      bulbAgingStates = compound.getIntArray(LEGACY_AGING_STATES_KEY);
    }
    if (bulbAgingStates.length > MAX_SECTIONS) {
      bulbAgingStates = Arrays.copyOf(bulbAgingStates, MAX_SECTIONS);
    }
    if (compound.hasKey(AGING_SEED_KEY)) {
      agingSeed = compound.getLong(AGING_SEED_KEY);
    } else if (compound.hasKey(LEGACY_AGING_SEED_KEY)) {
      agingSeed = compound.getLong(LEGACY_AGING_SEED_KEY);
    }

    // Strip legacy long-form keys after successful migration so the next save is short-only
    compound.removeTag(LEGACY_SECTION_INFOS_KEY);
    compound.removeTag(LEGACY_BODY_TILT_KEY);
    compound.removeTag(LEGACY_ALTERNATE_FLASH_KEY);
    compound.removeTag(LEGACY_ALTERNATE_FLASH_LONG_KEY);
    compound.removeTag(LEGACY_HORIZONTAL_FLIP_KEY);
    compound.removeTag(LEGACY_MOUNT_TYPE_KEY);
    compound.removeTag(LEGACY_MOUNT_COLOR_KEY);
    compound.removeTag(LEGACY_AGING_ENABLED_KEY);
    compound.removeTag(LEGACY_AGING_LAST_DAY_KEY);
    compound.removeTag(LEGACY_AGING_STATES_KEY);
    compound.removeTag(LEGACY_AGING_SEED_KEY);

    // Mark as dirty so the renderer recompiles the display list with updated state
    dirty = true;

    // The render layout reads this head's sections and flip, and a sync also arrives when the
    // server saw a neighbour change that moved it (see onNeighbourChanged). The flip is also the
    // one thing about this head that the heads around it read.
    invalidateRenderLayout();
    if (horizontalFlip != horizontalFlipBefore) {
      dropNearbyLayouts();
    }
    boolean mountingMoved = mountSignature() != mountSignatureBefore;
    if (!mountDataRead) {
      // A client's tile entity exists, and has been read by the heads round it, before its data
      // arrives. Whatever they read then was this head's defaults.
      mountDataRead = true;
      mountingMoved = true;
    }
    if (compound.hasKey(LAYOUT_SIGNATURE_SYNC_KEY)) {
      long received = compound.getLong(LAYOUT_SIGNATURE_SYNC_KEY);
      mountingMoved |= received != receivedLayoutSignature;
      receivedLayoutSignature = received;
    }
    if (mountingMoved) {
      SignalMountEpoch.advance();
    }
  }


  private void readSectionInfo(NBTTagCompound compound) {
    String keyToUse = null;
    if (compound.hasKey(SECTION_INFOS_KEY)) {
      keyToUse = SECTION_INFOS_KEY;
    } else if (compound.hasKey(LEGACY_SECTION_INFOS_KEY)) {
      keyToUse = LEGACY_SECTION_INFOS_KEY;
    }
    if (keyToUse != null) {
      NBTTagCompound sectionInfoCompound = compound.getCompoundTag(keyToUse);
      int count = Math.min(sectionInfoCompound.getInteger(SECTION_INFO_COMPOUND_COUNT_KEY),
          MAX_SECTIONS);
      if (count <= 0) {
        // No head has no sections: keep the ones it was placed with (onLoad fills an empty one).
        return;
      }
      sectionInfos = new TrafficSignalSectionInfo[count];
      for (int i = 0; i < sectionInfos.length; i++) {
        int[] sectionData = sectionInfoCompound.getIntArray(SECTION_INFO_COMPOUND_KEY_PREFIX + i);
        sectionInfos[i] = TrafficSignalSectionInfo.fromNBTArray(sectionData);
      }
    }
  }

  private void writeSectionInfo(NBTTagCompound compound) {
    NBTTagCompound sectionInfoCompound = new NBTTagCompound();
    sectionInfoCompound.setInteger(SECTION_INFO_COMPOUND_COUNT_KEY, sectionInfos.length);
    for (int i = 0; i < sectionInfos.length; i++) {
      sectionInfoCompound.setIntArray(SECTION_INFO_COMPOUND_KEY_PREFIX + i, sectionInfos[i].toNBTArray());
    }
    compound.setTag(SECTION_INFOS_KEY, sectionInfoCompound);
  }

  /**
   * Returns the NBT tag compound with the tile entity's NBT data.
   *
   * @param compound the NBT tag compound to write the tile entity's NBT data to
   *
   * @return the NBT tag compound with the tile entity's NBT data
   *
   * @since 2.0
   */
  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    // Write the section infos to the compound
    writeSectionInfo(compound);

    // Set the body tilt
    compound.setInteger(BODY_TILT_KEY, bodyTilt.toNBT());
    // Written only when set, so a head nobody has nudged keeps the tag it always had.
    if (nudgeForward != 0) {
      compound.setInteger(NUDGE_FORWARD_KEY, nudgeForward);
    }
    if (nudgeSide != 0) {
      compound.setInteger(NUDGE_SIDE_KEY, nudgeSide);
    }
    if (bodyPitch != TrafficSignalBodyPitch.NONE) {
      compound.setInteger(BODY_PITCH_KEY, bodyPitch.toNBT());
    }
    if (visorsLevel) {
      compound.setBoolean(VISOR_LEVEL_KEY, true);
    }

    // Set the flash pattern
    compound.setInteger(FLASH_PATTERN_KEY, flashPattern.toNBT());
    if (fyaActive) {
      compound.setBoolean(FYA_ACTIVE_KEY, true);
    }
    if (redAmberActive) {
      compound.setBoolean(RED_AMBER_ACTIVE_KEY, true);
    }
    if (greenFlashActive) {
      compound.setBoolean(GREEN_FLASH_ACTIVE_KEY, true);
    }
    compound.setBoolean(HORIZONTAL_FLIP_KEY, horizontalFlip);
    compound.setInteger(MOUNT_TYPE_KEY, mountType.toNBT());
    compound.setInteger(MOUNT_COLOR_KEY, mountColor.toNBT());
    if (visibilityArea != null) {
      compound.setIntArray(VISIBILITY_AREA_KEY, visibilityArea.toIntArray());
    }

    // Set aging settings
    compound.setBoolean(AGING_ENABLED_KEY, agingEnabled);
    compound.setLong(AGING_LAST_DAY_KEY, lastAgingDay);
    compound.setIntArray(AGING_STATES_KEY, bulbAgingStates);
    compound.setLong(AGING_SEED_KEY, agingSeed);

    // Return the compound
    return compound;
  }

  /**
   * Gets the current section infos (non-live, meaning the bulb colors are not
   * updated based on the current bulb color).
   *
   * @return the current section infos (non-live).
   *
   * @since 1.0
   */
  public TrafficSignalSectionInfo[] getSectionInfos() {
    return sectionInfos;
  }

  /**
   * Gets the current section infos.
   *
   * @return the current section infos.
   *
   * @since 1.0
   */
  public TrafficSignalSectionInfo[] getSectionInfos(int currentBulbColor) {

    // Hoist every per-frame decision that doesn't vary per-section to local constants so
    // the section loop below can stay a single pass. Before this consolidation the method
    // made four to five linear passes over sectionInfos (initial lighting -> HAWK wigwag
    // override -> bulb-style enforcement -> flash-flip -> aging) which added up quickly
    // on the client side of a signal-dense city.
    Block block = world != null ? world.getBlockState(pos).getBlock() : null;
    boolean useBlockMapping = block instanceof AbstractBlockControllableSignalHead;
    AbstractBlockControllableSignalHead signalBlock =
        useBlockMapping ? (AbstractBlockControllableSignalHead) block : null;
    boolean lightAllSections = useBlockMapping && signalBlock.shouldLightAllSections(currentBulbColor);
    TrafficSignalBulbStyle enforcedStyle = useBlockMapping ? signalBlock.getEnforcedBulbStyle() : null;

    boolean hawkWigwag = currentBulbColor == 2 && block instanceof BlockControllableHawkSignal;
    BlockControllableHawkSignal hawkBlock = hawkWigwag ? (BlockControllableHawkSignal) block : null;

    // Bimodal FYA override — when the controller commands the permissive flashing yellow
    // arrow (green color state + fyaActive) on a head that has a bimodal section, only the
    // bimodal sections light, as flashing yellow. Heads without a bimodal section (including
    // the legacy 3-section hybrid, whose FYA section is a plain "green drawn as yellow"
    // section) ignore the flag entirely, so their behaviour is unchanged.
    boolean bimodalFya = false;
    if (fyaActive && currentBulbColor == 2) {
      for (TrafficSignalSectionInfo info : sectionInfos) {
        if (info.isBimodal()) {
          bimodalFya = true;
          break;
        }
      }
    }

    // Red+amber — the controller holds the colour at red and sets the flag for the moment before
    // green. Every section the block would light for red or for amber lights, so a head's own
    // colour mapping is respected rather than assumed.
    boolean redAmber = redAmberActive && currentBulbColor == 0;

    // Green flash — the controller holds the colour at green and sets the flag for the last
    // moments of the green; every section lit for green flashes on the head's flash pattern.
    boolean greenFlash = greenFlashActive && currentBulbColor == 2 && !bimodalFya;

    // Flash phase — the head's flash pattern decides when a flashing bulb is lit: OFF and B are
    // the two halves of a wig-wag pair, C is the rapid Barlo-style strobe. Uses the wall-clock
    // flash timer so the flash rate stays visually constant through tick lag spikes (decoupled
    // from world tick progression). With no world there is no clock, so flashing bulbs stay lit.
    long gameMillis = world != null ? CsmRenderUtils.gameMillis(world) : 0L;
    boolean flashLit = world == null || flashPattern.isFlashLit(gameMillis);

    // Aging-effect pre-checks — skipping these per-section entirely when no bulb has an
    // aging state keeps the happy path branch-free.
    boolean anyAging = bulbAgingStates.length > 0;

    for (int i = 0; i < sectionInfos.length; i++) {
      TrafficSignalSectionInfo sectionInfo = sectionInfos[i];

      // Pass 1/2 fused: determine initial lit state. HAWK wigwag (color=2 on HAWK signals)
      // overrides the normal mapping with a per-section alternating pattern; otherwise
      // fall through to the block's color mapping or the default mapping.
      boolean lit;
      boolean flashing = sectionInfo.isBulbFlashing()
          || (useBlockMapping
              && signalBlock.shouldFlashBulb(currentBulbColor, sectionInfo.getBulbColor()));
      if (sectionInfo.isBimodal()) {
        // Bimodal sections switch appearance with the FYA flag: flashing yellow while the
        // permissive arrow is commanded, otherwise their base color, solid.
        if (bimodalFya) {
          sectionInfo.setBulbCustomColor(TrafficSignalBulbColor.YELLOW);
          flashing = true;
        } else {
          sectionInfo.setBulbCustomColor(sectionInfo.getBulbColor());
          flashing = false;
        }
      }
      if (bimodalFya) {
        lit = sectionInfo.isBimodal();
      } else if (hawkWigwag) {
        lit = hawkBlock.shouldLightWigwagSection(i, gameMillis);
      } else if (currentBulbColor == 3) {
        lit = false;
      } else if (redAmber) {
        TrafficSignalBulbColor bulbColor = sectionInfo.getBulbColor();
        lit = useBlockMapping
            ? lightAllSections || signalBlock.shouldLightBulb(0, bulbColor)
                || signalBlock.shouldLightBulb(1, bulbColor)
            : bulbColor == TrafficSignalBulbColor.RED || bulbColor == TrafficSignalBulbColor.YELLOW;
      } else if (useBlockMapping) {
        lit = lightAllSections
            || signalBlock.shouldLightBulb(currentBulbColor, sectionInfo.getBulbColor());
      } else {
        // Fallback: default color mapping
        TrafficSignalBulbColor bulbColor = sectionInfo.getBulbColor();
        lit = (currentBulbColor == 0 && bulbColor == TrafficSignalBulbColor.RED)
            || (currentBulbColor == 1 && bulbColor == TrafficSignalBulbColor.YELLOW)
            || (currentBulbColor == 2 && bulbColor == TrafficSignalBulbColor.GREEN);
      }

      // Pass 3 fused: bulb style enforcement (e.g., bi-modal arrows).
      if (enforcedStyle != null) {
        sectionInfo.setBulbStyle(enforcedStyle);
      }

      if (greenFlash) {
        flashing = true;
      }

      // Pass 4 fused: flash phase — if the bulb is lit and set to flashing, blink it off
      // during the dark part of the pattern's cycle.
      if (lit && !flashLit && flashing) {
        lit = false;
      }

      // Snapshot the controller-commanded lit state before aging dims/blanks it. The
      // bulb itself may be failing or burned out, but accessories on the same section
      // (e.g. the Barlo strobe) are physically separate and should keep working as
      // long as the controller is energizing this section.
      sectionInfo.setBulbCommandedLit(lit);

      // Pass 5 fused: aging effects. Dead bulbs always render dark; failing bulbs get a
      // sin-wave flicker / strobe-burst modulation that can drop them dark this frame.
      if (anyAging && i < bulbAgingStates.length) {
        int agingState = bulbAgingStates[i];
        if (agingState == AGING_DEAD) {
          lit = false;
        } else if (agingState == AGING_FAILING && lit) {
          lit = applyFailingBulbModulation(i, gameMillis);
        }
      }

      sectionInfo.setBulbLit(lit);
    }

    return sectionInfos;
  }

  /**
   * Returns whether a failing bulb should be lit this frame. Extracted from the former
   * {@code applyAgingEffects} loop so the per-section branch in the fused
   * {@link #getSectionInfos(int)} pass can short-circuit to {@code lit=false} without an
   * extra method call when aging isn't in play.
   *
   * <p>Uses a slow-cycling sine wave to switch between two failure modes: rapid strobe
   * bursts (~30% of the time) vs. organic flicker from overlapping sine waves (majority).
   *
   * @param sectionIndex the section that's in AGING_FAILING state
   * @param now          the wall-clock flash timer (ms), used as the phase input to the
   *                     flicker waves
   * @return {@code true} if the bulb should be lit this frame, {@code false} if the
   *     failure mode blanks it
   */
  private boolean applyFailingBulbModulation(int sectionIndex, long now) {
    long seed = pos.toLong() + sectionIndex;

    // Determine which failure mode is active using a slow-cycling wave seeded per bulb.
    //   mode < 0.3  → rapid strobe burst
    //   mode >= 0.3 → organic sine-wave flicker (majority of the time)
    double mode = (Math.sin((now + seed * 79) * 0.0004) + 1.0) / 2.0; // 0..1

    if (mode < 0.3) {
      // Rapid strobe with varying speed — a secondary wave picks the frequency so the
      // strobe accelerates and decelerates organically.
      double speedWave = (Math.sin((now + seed * 173) * 0.0011) + 1.0) / 2.0; // 0..1
      long period = 16L + (long) (speedWave * 34L); // 16-50 ms → 60-20 Hz
      boolean strobeOff = ((now / period) + seed) % 3L != 0L;
      return !strobeOff;
    }

    // Organic flicker using overlapping sine waves
    double phase1 = Math.sin((now + seed * 137) * 0.013);
    double phase2 = Math.sin((now + seed * 251) * 0.007);
    double phase3 = Math.sin((now + seed * 397) * 0.031);
    double combined = phase1 + phase2 * 0.5 + phase3 * 0.3;
    return combined >= -0.2;
  }

  /**
   * Sets the section infos.
   *
   * @param sectionInfos the new section infos
   *
   * @since 1.0
   */
  public void setSectionInfos(TrafficSignalSectionInfo[] sectionInfos) {
    this.sectionInfos = sectionInfos;
    markDirtySync(world, pos, true);
  }

  public int getSectionCount() {
    return sectionInfos.length;
  }

  /**
   * Gets the current body tilt.
   *
   * @return the current body tilt.
   *
   * @since 1.0
   */
  public TrafficSignalBodyTilt getBodyTilt() {
    return bodyTilt;
  }

  /**
   * Sets the body tilt.
   *
   * @param bodyTilt the new body tilt
   *
   * @since 1.0
   */
  public void setBodyTilt(TrafficSignalBodyTilt bodyTilt) {
    this.bodyTilt = bodyTilt;
    markDirtySync(world, pos, true);
  }

  /**
   * Gets the next body paint color in the sequence.
   *
   * @return the next body paint color in the sequence
   *
   * @since 1.0
   */
  public TrafficSignalBodyColor getNextBodyPaintColor() {
    if (sectionInfos.length == 0) {
      LOGGER.error("No section infos available to get the next body paint color.");
      return TrafficSignalBodyColor.FLAT_BLACK; // Default fallback color
    }
    TrafficSignalBodyColor nextPaintColor = sectionInfos[0].getBodyColor().getNextColor();
    // Update the body color for all sections
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setBodyColor(nextPaintColor);
    }
    markDirtySync(world, pos, true);
    return nextPaintColor;
  }

  /**
   * Gets the next door paint color in the sequence.
   *
   * @return the next door paint color in the sequence
   *
   * @since 1.0
   */
  public TrafficSignalBodyColor getNextDoorPaintColor() {
    if (sectionInfos.length == 0) {
      LOGGER.error("No section infos available to get the next door paint color.");
      return TrafficSignalBodyColor.FLAT_BLACK; // Default fallback color
    }
    TrafficSignalBodyColor nextPaintColor = sectionInfos[0].getDoorColor().getNextColor();
    // Update the door color for all sections
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setDoorColor(nextPaintColor);
    }
    markDirtySync(world, pos, true);
    return nextPaintColor;
  }

  /**
   * Gets the next visor paint color in the sequence.
   *
   * @return the next visor paint color in the sequence
   *
   * @since 1.0
   */
  public TrafficSignalBodyColor getNextVisorPaintColor() {
    if (sectionInfos.length == 0) {
      LOGGER.error("No section infos available to get the next visor paint color.");
      return TrafficSignalBodyColor.FLAT_BLACK; // Default fallback color
    }
    TrafficSignalBodyColor nextPaintColor = sectionInfos[0].getVisorColor().getNextColor();
    // Update the visor color for all sections
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setVisorColor(nextPaintColor);
    }
    markDirtySync(world, pos, true);
    return nextPaintColor;
  }

  /**
   * Gets the next body tilt in the sequence.
   *
   * @return the next body tilt in the sequence
   *
   * @since 1.0
   */
  public TrafficSignalBodyTilt getNextBodyTilt() {
    TrafficSignalBodyTilt nextBodyTilt = bodyTilt.getNextTilt();
    setBodyTilt(nextBodyTilt);
    return getBodyTilt();
  }

  /** @return how far this head is tipped forward to look down at the road; never null */
  public TrafficSignalBodyPitch getBodyPitch() {
    return bodyPitch;
  }

  /** Steps the forward pitch to its next value and returns it. */
  public TrafficSignalBodyPitch getNextBodyPitch() {
    bodyPitch = bodyPitch.getNext();
    pitchPivot = null;
    markDirtySync(world, pos, true);
    return bodyPitch;
  }

  /**
   * Whether this head's visors sit level. Only the plain shells follow it: a louver's slats and a
   * programmable head's optics are built round the tip, so those keep theirs
   * ({@link TrafficSignalVisorType#keepsDownwardTilt()}).
   *
   * @return true when the visors that can sit level do
   */
  public boolean areVisorsLevel() {
    return visorsLevel;
  }

  /** Switches the visors between tipped down and level, and returns the new setting. */
  public boolean toggleVisorsLevel() {
    visorsLevel = !visorsLevel;
    markDirtySync(world, pos, true);
    return visorsLevel;
  }

  /** How often, in ticks, a pitched head works out again what it pivots about. */
  private static final int PITCH_PIVOT_REFRESH_TICKS = 20;

  private transient float[] pitchPivot;
  private transient long pitchPivotTick = Long.MIN_VALUE;
  private transient int pitchPivotStamp;

  /**
   * The point a pitched head tips about, as {@code {y, z}} in the frame its sections are drawn in
   * (model units, inside the head's own height offset), or {@code null} for a head that is not
   * pitched.
   *
   * <p>A head tips about where it is held, so that what holds it stays put. One that hangs (an
   * overhead mount, a span wire, a cluster hanger) pivots at the top of its housing, under the
   * hanger, and swings its bottom back. Any other pivots at the bottom rear, so nothing swings into
   * the pole or arm behind it and the top leans out over the road; on a pole-top mount that is the
   * post it stands on.</p>
   *
   * <p>The point belongs to the whole column of stacked heads, top or bottom head's housing, so a
   * stack tips as one piece however its heads divide it. It is read from those heads, which a
   * neighbour change here does not cover, so it is kept for a second and dropped when any head's
   * mounting moves ({@link SignalMountEpoch}).</p>
   *
   * @return the pivot, or {@code null} when {@link #getBodyPitch()} is none
   */
  @Nullable
  public float[] getPitchPivot() {
    if (bodyPitch == TrafficSignalBodyPitch.NONE) {
      return null;
    }
    World world = getWorld();
    if (world == null) {
      return null;
    }
    long now = world.getTotalWorldTime();
    int stamp = SignalMountEpoch.current();
    float[] held = pitchPivot;
    if (held != null && stamp == pitchPivotStamp
        && now - pitchPivotTick < PITCH_PIVOT_REFRESH_TICKS && now >= pitchPivotTick) {
      return held;
    }
    float[] fresh = SignalHeadPitch.derivePivot(world, pos, this);
    pitchPivot = fresh;
    pitchPivotTick = now;
    pitchPivotStamp = stamp;
    return fresh;
  }

  /**
   * Returns the flash pattern this signal head's flashing bulbs follow.
   */
  public TrafficSignalFlashPattern getFlashPattern() {
    return flashPattern;
  }

  /**
   * Sets the flash pattern this signal head's flashing bulbs follow.
   */
  public void setFlashPattern(TrafficSignalFlashPattern flashPattern) {
    this.flashPattern = flashPattern;
    markDirtySync(world, pos, true);
  }

  /**
   * Advances to the next flash pattern in the sequence and returns the new value.
   */
  public TrafficSignalFlashPattern getNextFlashPattern() {
    setFlashPattern(flashPattern.getNextPattern());
    return getFlashPattern();
  }

  /**
   * Returns the player-set horizontal-orientation override. Only meaningful when the block
   * claims {@code allowsHorizontalFlip()} — blocks that don't allow it should ignore this value.
   */
  public boolean isHorizontalFlip() {
    return horizontalFlip;
  }

  /**
   * Toggles the horizontal-orientation override and returns the new value. Notifies
   * neighbors so adjacent blocks (e.g. the dynamic mount kit) can invalidate any cached
   * bounding box that depends on this signal's orientation.
   */
  public boolean toggleHorizontalFlip() {
    horizontalFlip = !horizontalFlip;
    markDirtySync(world, pos, true);
    if (world != null && !world.isRemote) {
      world.notifyNeighborsOfStateChange(pos, getBlockType(), false);
    }
    return horizontalFlip;
  }

  /** Returns the currently-selected bracket mount style. Never null. */
  public SignalHeadMountType getMountType() {
    return mountType;
  }

  /** Cycles to the next mount style ({@link SignalHeadMountType#getNext}) and returns it. */
  public SignalHeadMountType getNextMountType() {
    mountType = mountType.getNext();
    markDirtySync(world, pos, true);
    return mountType;
  }

  /** Returns the currently-selected mount paint color. Never null. */
  public TrafficSignalBodyColor getMountColor() {
    return mountColor;
  }

  /** Cycles to the next mount paint color and returns it. */
  public TrafficSignalBodyColor getNextMountColor() {
    mountColor = mountColor.getNextColor();
    markDirtySync(world, pos, true);
    return mountColor;
  }

  /**
   * Sets the mount paint colour, as a signal cluster hanger's copied colour is pasted onto it.
   *
   * @param color the colour; not null
   */
  public void setMountColor(TrafficSignalBodyColor color) {
    mountColor = color;
    markDirtySync(world, pos, true);
  }

  /**
   * The ground area this head is programmed to be seen from, or {@code null} if it has not been
   * programmed. Read by the renderer for the programmable visibility visor and the horizontal
   * louvers; see {@link SignalVisibilityArea}.
   *
   * @return the area, or null
   */
  @javax.annotation.Nullable
  public SignalVisibilityArea getVisibilityArea() {
    return visibilityArea;
  }

  /**
   * Programs (or, with {@code null}, clears) the area this head is seen from. Syncs to clients and
   * flags the renderer, because the horizontal louver slats are aimed at the area and live in the
   * compiled geometry.
   *
   * @param area the new area, or null to clear
   */
  public void setVisibilityArea(@javax.annotation.Nullable SignalVisibilityArea area) {
    this.visibilityArea = area;
    dirty = true;
    markDirtySync(world, pos, true);
  }

  /** @return whether a visibility area has been programmed. */
  public boolean hasVisibilityArea() {
    return visibilityArea != null;
  }

  /**
   * Gets the next visor type in the sequence.
   *
   * @return the next visor type in the sequence
   *
   * @since 1.0
   */
  public TrafficSignalVisorType getNextVisorType() {
    if (sectionInfos.length == 0) {
      LOGGER.error("No section infos available to get the next visor type.");
      return TrafficSignalVisorType.TUNNEL; // Default fallback visor
    }
    TrafficSignalVisorType nextVisorType = sectionInfos[0].getVisorType().getNextVisorType();
    // Update the visor type for all sections
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setVisorType(nextVisorType);
    }
    markDirtySync(world, pos, true);
    return nextVisorType;
  }

  /**
   * Cycles the housing (body) style for every section — standard flat-back vs. bubbled Eagle —
   * and returns the new style.
   *
   * @return the next body style in the sequence
   */
  public TrafficSignalBodyStyle getNextBodyStyle() {
    if (sectionInfos.length == 0) {
      return TrafficSignalBodyStyle.STANDARD;
    }
    TrafficSignalBodyStyle next = sectionInfos[0].getBodyStyle().getNextBodyStyle();
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setBodyStyle(next);
    }
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBulbStyle getNextBulbStyle() {
    if (sectionInfos.length == 0) {
      return TrafficSignalBulbStyle.INCANDESCENT;
    }
    // If the block enforces a specific style, don't cycle — return the enforced style
    if (world != null) {
      Block block = world.getBlockState(pos).getBlock();
      if (block instanceof AbstractBlockControllableSignalHead) {
        TrafficSignalBulbStyle enforced =
            ((AbstractBlockControllableSignalHead) block).getEnforcedBulbStyle();
        if (enforced != null) {
          return enforced;
        }
      }
    }
    TrafficSignalBulbStyle next = sectionInfos[0].getBulbStyle().getNextBulbStyle();
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setBulbStyle(next);
    }
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBulbType getNextBulbType() {
    if (sectionInfos.length == 0) {
      return TrafficSignalBulbType.BALL;
    }
    TrafficSignalBulbType next = sectionInfos[0].getBulbType().getNextBulbType();
    for (TrafficSignalSectionInfo sectionInfo : sectionInfos) {
      sectionInfo.setBulbType(next);
    }
    markDirtySync(world, pos, true);
    return next;
  }

  // --- Per-section property cyclers ---
  //
  // These mirror the whole-head getNext* methods above, but advance only the section at the
  // given index. The per-section config GUI dispatches through these so individual sections can
  // be customized ("frankenstein" signal heads). The whole-head variants remain the source of
  // truth for the simple config GUI and for the item tool's sneak-click cycle shortcuts.

  private boolean isValidSectionIndex(int idx) {
    return idx >= 0 && idx < sectionInfos.length;
  }

  public TrafficSignalBodyColor getNextBodyPaintColor(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalBodyColor.FLAT_BLACK;
    }
    TrafficSignalBodyColor next = sectionInfos[sectionIndex].getBodyColor().getNextColor();
    sectionInfos[sectionIndex].setBodyColor(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBodyColor getNextDoorPaintColor(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalBodyColor.FLAT_BLACK;
    }
    TrafficSignalBodyColor next = sectionInfos[sectionIndex].getDoorColor().getNextColor();
    sectionInfos[sectionIndex].setDoorColor(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBodyColor getNextVisorPaintColor(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalBodyColor.FLAT_BLACK;
    }
    TrafficSignalBodyColor next = sectionInfos[sectionIndex].getVisorColor().getNextColor();
    sectionInfos[sectionIndex].setVisorColor(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalVisorType getNextVisorType(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalVisorType.TUNNEL;
    }
    TrafficSignalVisorType next = sectionInfos[sectionIndex].getVisorType().getNextVisorType();
    sectionInfos[sectionIndex].setVisorType(next);
    markDirtySync(world, pos, true);
    return next;
  }

  /**
   * Flips a section's bulb-flashing flag and returns the new value. This is the same flag the
   * hard-coded flashing heads (the flashing red/yellow/green beacons) set in their block
   * definitions, so turning it on makes any section blink on the head's
   * {@link TrafficSignalFlashPattern}. Invoked by the per-section config GUI.
   *
   * <p>A bimodal section is the one exception: its flashing is driven by the FYA flag every
   * frame, so the stored flag is kept (and shown) but has no effect while the section stays
   * bimodal.</p>
   *
   * @param sectionIndex the section to toggle
   *
   * @return the new flashing state, or {@code false} for an out-of-range section
   */
  public boolean toggleBulbFlashing(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return false;
    }
    boolean next = !sectionInfos[sectionIndex].isBulbFlashing();
    sectionInfos[sectionIndex].setBulbFlashing(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBodyStyle getNextBodyStyle(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalBodyStyle.STANDARD;
    }
    TrafficSignalBodyStyle next = sectionInfos[sectionIndex].getBodyStyle().getNextBodyStyle();
    sectionInfos[sectionIndex].setBodyStyle(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBulbStyle getNextBulbStyle(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalBulbStyle.INCANDESCENT;
    }
    // Block-level enforcement wins over per-section customization: a head that hard-locks its
    // bulb style (e.g. modern LED-only housings) must remain consistent across all sections.
    if (world != null) {
      Block block = world.getBlockState(pos).getBlock();
      if (block instanceof AbstractBlockControllableSignalHead) {
        TrafficSignalBulbStyle enforced =
            ((AbstractBlockControllableSignalHead) block).getEnforcedBulbStyle();
        if (enforced != null) {
          return enforced;
        }
      }
    }
    TrafficSignalBulbStyle next = sectionInfos[sectionIndex].getBulbStyle().getNextBulbStyle();
    sectionInfos[sectionIndex].setBulbStyle(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public TrafficSignalBulbType getNextBulbType(int sectionIndex) {
    if (!isValidSectionIndex(sectionIndex)) {
      return TrafficSignalBulbType.BALL;
    }
    TrafficSignalBulbType next = sectionInfos[sectionIndex].getBulbType().getNextBulbType();
    sectionInfos[sectionIndex].setBulbType(next);
    markDirtySync(world, pos, true);
    return next;
  }

  public boolean isStateDirty() {
    return dirty;
  }

  public void clearDirtyFlag() {
    dirty = false;
  }

  public boolean isPowerLossOff() {
    return powerLossOff;
  }

  public void setPowerLossOff( boolean powerLossOff ) {
    this.powerLossOff = powerLossOff;
  }

  /**
   * Returns whether the controller is currently commanding the permissive flashing yellow
   * arrow (FYA) on this head. Only meaningful while the block's color state is green (2).
   */
  public boolean isFyaActive() {
    return fyaActive;
  }

  /**
   * Sets the FYA (permissive flashing yellow arrow) state. Persists and syncs to the client
   * only when the value actually changes, so the per-tick controller apply stays cheap.
   *
   * @return true if the value changed
   */
  public boolean setFyaActive(boolean fyaActive) {
    if (this.fyaActive == fyaActive) {
      return false;
    }
    this.fyaActive = fyaActive;
    dirty = true;
    if (world != null) {
      markDirtySync(world, pos, true);
    }
    return true;
  }

  /**
   * Returns whether the controller is currently commanding red+amber on this head. Only
   * meaningful while the block's color state is red (0).
   */
  public boolean isRedAmberActive() {
    return redAmberActive;
  }

  /**
   * Sets the red+amber state. Persists and syncs to the client only when the value actually
   * changes, so the per-tick controller apply stays cheap.
   *
   * @return true if the value changed
   */
  public boolean setRedAmberActive(boolean redAmberActive) {
    if (this.redAmberActive == redAmberActive) {
      return false;
    }
    this.redAmberActive = redAmberActive;
    dirty = true;
    if (world != null) {
      markDirtySync(world, pos, true);
    }
    return true;
  }

  /**
   * Returns whether the controller is currently commanding the green flash on this head. Only
   * meaningful while the block's color state is green (2).
   */
  public boolean isGreenFlashActive() {
    return greenFlashActive;
  }

  /**
   * Sets the green flash state. Persists and syncs to the client only when the value actually
   * changes, so the per-tick controller apply stays cheap.
   *
   * @return true if the value changed
   */
  public boolean setGreenFlashActive(boolean greenFlashActive) {
    if (this.greenFlashActive == greenFlashActive) {
      return false;
    }
    this.greenFlashActive = greenFlashActive;
    dirty = true;
    if (world != null) {
      markDirtySync(world, pos, true);
    }
    return true;
  }

  // --- Bulb Aging ---

  public boolean isAgingEnabled() {
    return agingEnabled;
  }

  public boolean toggleAging() {
    return setAgingEnabled(!agingEnabled);
  }

  /**
   * Sets the bulb-aging simulation on or off, performing the same bookkeeping as
   * {@link #toggleAging()}. Enabling sizes/seeds the aging state; disabling resets all bulbs to
   * healthy ("replacing" broken bulbs), which also wipes any manual per-section overrides by
   * design — treat it as a maintenance crew that has visited every head. Returns the new value.
   */
  public boolean setAgingEnabled(boolean enabled) {
    agingEnabled = enabled;
    if (agingEnabled) {
      if (bulbAgingStates.length != sectionInfos.length) {
        bulbAgingStates = new int[sectionInfos.length];
      }
      if (agingSeed == 0L && world != null) {
        agingSeed = pos.toLong() ^ world.getSeed();
      }
      if (lastAgingDay < 0 && world != null) {
        lastAgingDay = world.getTotalWorldTime() / 24000L;
      }
    } else {
      bulbAgingStates = new int[sectionInfos.length];
      lastAgingDay = -1L;
      agingSeed = 0L;
    }
    markDirtySync(world, pos, true);
    return agingEnabled;
  }

  /**
   * Applies a bundle of appearance settings copied from another signal head via the config tool's
   * copy/paste feature: body, door and visor colors, visor type, body style and bulb style
   * (applied uniformly to every section, matching the All Sections page) plus the head-level
   * bulb-aging flag, mount color, horizontal-flip flag and whether the visors sit level. Block-enforced constraints are
   * respected — a head that enforces a bulb style keeps it, and the horizontal flip is only
   * applied to heads that allow it.
   */
  public void applyCopiedAppearance(TrafficSignalBodyColor bodyColor,
      TrafficSignalBodyColor doorColor, TrafficSignalBodyColor visorColor,
      TrafficSignalVisorType visorType, TrafficSignalBodyStyle bodyStyle,
      TrafficSignalBulbStyle bulbStyle, boolean agingEnabled,
      TrafficSignalBodyColor mountColor, boolean horizontalFlip, boolean visorsLevel) {
    TrafficSignalBulbStyle styleToApply = bulbStyle;
    boolean applyFlip = true;
    if (world != null) {
      Block block = world.getBlockState(pos).getBlock();
      if (block instanceof AbstractBlockControllableSignalHead) {
        AbstractBlockControllableSignalHead head = (AbstractBlockControllableSignalHead) block;
        TrafficSignalBulbStyle enforced = head.getEnforcedBulbStyle();
        if (enforced != null) {
          styleToApply = enforced;
        }
        applyFlip = head.allowsHorizontalFlip();
      }
    }
    for (TrafficSignalSectionInfo info : sectionInfos) {
      info.setBodyColor(bodyColor);
      info.setDoorColor(doorColor);
      info.setVisorColor(visorColor);
      info.setVisorType(visorType);
      info.setBodyStyle(bodyStyle);
      info.setBulbStyle(styleToApply);
    }
    this.mountColor = mountColor;
    this.visorsLevel = visorsLevel;
    if (applyFlip) {
      this.horizontalFlip = horizontalFlip;
    }
    // Handles bulb-aging state bookkeeping and syncs the TE.
    setAgingEnabled(agingEnabled);
    // A flip change affects neighbor-dependent bounding boxes (e.g. the dynamic mount kit).
    if (applyFlip && world != null && !world.isRemote) {
      world.notifyNeighborsOfStateChange(pos, getBlockType(), false);
    }
  }

  /**
   * Ensures {@link #bulbAgingStates} is sized to the current section count so callers can index
   * into it directly. Used by manual-override setters, which need a valid slot even when aging
   * has never been toggled on. Existing values are preserved on resize.
   */
  private void ensureBulbAgingStatesSize() {
    if (bulbAgingStates.length == sectionInfos.length) {
      return;
    }
    int[] resized = new int[sectionInfos.length];
    System.arraycopy(bulbAgingStates, 0, resized, 0,
        Math.min(bulbAgingStates.length, sectionInfos.length));
    bulbAgingStates = resized;
  }

  /**
   * Returns the current aging state for the given section ({@link #AGING_HEALTHY},
   * {@link #AGING_FAILING}, or {@link #AGING_DEAD}). Returns {@code AGING_HEALTHY} for
   * out-of-range indices so callers never have to null-check.
   */
  public int getBulbAgingState(int sectionIndex) {
    if (sectionIndex < 0 || sectionIndex >= bulbAgingStates.length) {
      return AGING_HEALTHY;
    }
    return bulbAgingStates[sectionIndex];
  }

  /**
   * Directly sets a section's aging state. Works regardless of whether the global aging
   * simulation is enabled — this is how the per-section config GUI lets players force a bulb
   * to fail or die for aesthetic purposes. Out-of-range states are clamped to healthy.
   */
  public void setBulbAgingState(int sectionIndex, int state) {
    if (sectionIndex < 0 || sectionIndex >= sectionInfos.length) {
      return;
    }
    int clamped = (state < AGING_HEALTHY || state > AGING_DEAD) ? AGING_HEALTHY : state;
    // Catch up first, or the days still owed would be rolled over the player's choice.
    advanceAging();
    ensureBulbAgingStatesSize();
    if (bulbAgingStates[sectionIndex] == clamped) {
      return;
    }
    bulbAgingStates[sectionIndex] = clamped;
    markDirtySync(world, pos, true);
  }

  /**
   * Cycles a section's aging state forward (healthy → failing → dead → healthy) and returns
   * the new value. Invoked by the per-section config GUI's bulb-state button.
   */
  public int getNextBulbAgingState(int sectionIndex) {
    if (sectionIndex < 0 || sectionIndex >= sectionInfos.length) {
      return AGING_HEALTHY;
    }
    advanceAging();
    ensureBulbAgingStatesSize();
    int next = (bulbAgingStates[sectionIndex] + 1) % AGING_STATE_COUNT;
    setBulbAgingState(sectionIndex, next);
    return next;
  }

  /**
   * Rolls the bulb aging forward to today. Server only: the server saves the result and syncs it,
   * so a bulb that died stays dead after a restart. Called when the head loads and whenever a
   * controller sets it, and does nothing until a new day has passed.
   */
  public void advanceAging() {
    if (world == null || world.isRemote || !agingEnabled) {
      return;
    }
    long currentDay = world.getTotalWorldTime() / 24000L;
    if (currentDay <= lastAgingDay) {
      return;
    }
    ensureBulbAgingStatesSize();
    boolean stateChanged = rollAging(bulbAgingStates, agingSeed, lastAgingDay, currentDay);
    lastAgingDay = currentDay;
    markDirty();
    if (stateChanged) {
      markDirtySync(world, pos, true);
    }
  }

  /**
   * Rolls each bulb once for every day after {@code lastDay} up to {@code currentDay}, at most the
   * last {@link #MAX_CATCHUP_DAYS} of them. The same seed and days always give the same result.
   *
   * @param states     the bulbs' states, changed in place
   * @param seed       the head's aging seed
   * @param lastDay    the last day already rolled
   * @param currentDay today
   *
   * @return {@code true} if any bulb changed state
   */
  static boolean rollAging(int[] states, long seed, long lastDay, long currentDay) {
    long startDay = Math.max(lastDay + 1, currentDay - MAX_CATCHUP_DAYS);
    Random rng = new Random();
    boolean stateChanged = false;
    for (long day = startDay; day <= currentDay; day++) {
      rng.setSeed(seed ^ day);
      for (int i = 0; i < states.length; i++) {
        if (states[i] == AGING_HEALTHY) {
          if (rng.nextDouble() < CHANCE_HEALTHY_TO_FAILING) {
            states[i] = AGING_FAILING;
            stateChanged = true;
          }
        } else if (states[i] == AGING_FAILING) {
          if (rng.nextDouble() < CHANCE_FAILING_TO_DEAD) {
            states[i] = AGING_DEAD;
            stateChanged = true;
          }
        }
      }
    }
    return stateChanged;
  }

  // Call dirty = true; in methods that change state (e.g., set color, lit)
  @Override
  public void onDataPacket(net.minecraft.network.NetworkManager net, net.minecraft.network.play.server.SPacketUpdateTileEntity pkt) {
    super.onDataPacket(net, pkt);
    dirty = true;
    // A mount kit or cover beside this head caches what it read from the head (tilt, sections,
    // layout) for its renderer; a head edit changes no block, so no neighbour hears of it.
    if (world != null) {
      for (EnumFacing side : EnumFacing.VALUES) {
        TileEntity neighbour = world.getTileEntity(pos.offset(side));
        if (neighbour instanceof TileEntityTrafficLightMountKit) {
          ((TileEntityTrafficLightMountKit) neighbour).invalidateCachedBB();
        } else if (neighbour instanceof TileEntityTrafficLightCover) {
          ((TileEntityTrafficLightCover) neighbour).invalidateCachedBB();
        }
      }
    }
  }

  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(LONG_RANGE_RENDER_DISTANCE_SQUARED);
  }


  /**
   * Releases this position's cached display list when the tile entity goes away -- block broken,
   * block replaced, or the tile entity otherwise invalidated.
   *
   * <p>Without this (and {@link #onChunkUnload()}), the renderer's cache kept the entry and its
   * OpenGL list handle for the rest of the session: the handle holds driver and GPU memory, not
   * just heap, so touring a large city accumulated one per block ever rendered.</p>
   */
  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && world.isRemote) {
      TileEntityTrafficSignalHeadRenderer.cleanupDisplayList(pos);
    }
    // A head going can change the layout of an add-on or bracket near it.
    dropNearbyLayouts();
    SignalMountEpoch.advance();
  }

  /**
   * Releases this position's cached display list when the chunk unloads. This is the common case
   * -- a player walking away from a block, rather than breaking it.
   */
  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && world.isRemote) {
      TileEntityTrafficSignalHeadRenderer.cleanupDisplayList(pos);
    }
    SignalMountEpoch.advance();
    // A head across a chunk border stops being seen by the ones still loaded.
    dropNearbyLayouts();
  }

  /**
   * The signal backplate beside this head reads its tilt into its baked model
   * ({@code AbstractBlockSignalBackplate.getActualState}); nothing else baked reads this tile
   * entity. An aspect change syncs this tile entity many times a cycle, and none of those
   * needs the chunk section rebuilt unless the tilt moved.
   */
  @Override
  protected long getBakedModelKey() {
    return getBodyTilt().ordinal();
  }
}

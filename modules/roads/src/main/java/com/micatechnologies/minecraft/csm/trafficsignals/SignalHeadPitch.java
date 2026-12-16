package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficaccessories.BlockTrafficLightMountKit;
import com.micatechnologies.minecraft.csm.trafficaccessories.SignalHeadArmTube;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignalHead;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.SignalHeadMountType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyPitch;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBoundingBoxHelper;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalSectionInfo;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalVertexData;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The forward pitch of a signal head ({@link TrafficSignalBodyPitch}) as geometry: how far it is
 * tipped and the line it tips about.
 *
 * <p>Everything that has to stay on a pitched head asks here: the head's own renderer, its
 * brackets, the dynamic cover, the backplate, the mount kit, the hit box and the louver maths. One
 * source, because a copy that disagrees by a unit shows as a gap between a head and its plate.</p>
 *
 * <p>The pitch is a turn about the head's own left-right axis, innermost in the head's transform:
 * it is applied to the model before the body tilt and the facing turn it, so a head that is both
 * turned and tipped tips toward wherever it now faces. In the head's model the lenses look along
 * -Z, so tipping them down is a <em>negative</em> turn about +X.</p>
 */
public final class SignalHeadPitch {

  /** The depth of a block's rear face in model units: where a bracketed head is held. */
  private static final float REAR_FACE_Z = 16.0f;

  /** The block's centre line in model units: where an overhead post comes down. */
  private static final float BLOCK_CENTRE = 8.0f;

  private SignalHeadPitch() {
  }

  /**
   * One head's pitch: the angle and the pivot line, the latter in the frame the head's sections
   * are drawn in (model units, north-facing, inside the head's own height offset).
   */
  public static final class Pose {

    /** Degrees the lenses look below the horizontal; always positive. */
    public final float degrees;

    /** The pivot line's height. */
    public final float pivotY;

    /** The pivot line's depth. */
    public final float pivotZ;

    private final float sin;
    private final float cos;

    Pose(float degrees, float pivotY, float pivotZ) {
      this.degrees = degrees;
      this.pivotY = pivotY;
      this.pivotZ = pivotZ;
      double rad = Math.toRadians(degrees);
      this.sin = (float) Math.sin(rad);
      this.cos = (float) Math.cos(rad);
    }

    /** Where a model point's height ends up once the head is pitched. */
    public float pitchedY(float y, float z) {
      return pivotY + (y - pivotY) * cos + (z - pivotZ) * sin;
    }

    /** Where a model point's depth ends up once the head is pitched. */
    public float pitchedZ(float y, float z) {
      return pivotZ - (y - pivotY) * sin + (z - pivotZ) * cos;
    }

    /** The model height that the pitch carries to the given point: the inverse of the pitch. */
    public float unpitchedY(float y, float z) {
      return pivotY + (y - pivotY) * cos - (z - pivotZ) * sin;
    }

    /** The model depth that the pitch carries to the given point: the inverse of the pitch. */
    public float unpitchedZ(float y, float z) {
      return pivotZ + (y - pivotY) * sin + (z - pivotZ) * cos;
    }
  }

  /**
   * The pitch of the head at a position.
   *
   * @return its pose, or {@code null} when there is no head there or it is not pitched
   */
  @Nullable
  public static Pose at(IBlockAccess world, BlockPos pos) {
    TileEntity tileEntity = world.getTileEntity(pos);
    return tileEntity instanceof TileEntityTrafficSignalHead
        ? of((TileEntityTrafficSignalHead) tileEntity) : null;
  }

  /**
   * The pitch of a head.
   *
   * @return its pose, or {@code null} when it is not pitched
   */
  @Nullable
  public static Pose of(TileEntityTrafficSignalHead head) {
    TrafficSignalBodyPitch pitch = head.getBodyPitch();
    if (pitch == TrafficSignalBodyPitch.NONE) {
      return null;
    }
    float[] pivot = head.getPitchPivot();
    if (pivot == null) {
      return null;
    }
    return new Pose(pitch.getDegrees(), pivot[0], pivot[1]);
  }

  /**
   * A head's north-facing box once the head is pitched: the box that holds the tipped one.
   *
   * @param box           the plumb head's box, in blocks, north-facing
   * @param pose          the head's pitch
   * @param signalYOffset the head's whole height offset, in model units, which the box includes
   *                      and the pose's pivot is measured inside
   *
   * @return the box around the pitched head
   */
  public static AxisAlignedBB pitchBox(AxisAlignedBB box, Pose pose, float signalYOffset) {
    double minY = Double.MAX_VALUE;
    double maxY = -Double.MAX_VALUE;
    double minZ = Double.MAX_VALUE;
    double maxZ = -Double.MAX_VALUE;
    double[] ys = {box.minY, box.maxY};
    double[] zs = {box.minZ, box.maxZ};
    for (double cornerY : ys) {
      for (double cornerZ : zs) {
        float y = (float) (cornerY * 16.0) - signalYOffset;
        float z = (float) (cornerZ * 16.0);
        double pitchedY = pose.pitchedY(y, z) + signalYOffset;
        double pitchedZ = pose.pitchedZ(y, z);
        minY = Math.min(minY, pitchedY);
        maxY = Math.max(maxY, pitchedY);
        minZ = Math.min(minZ, pitchedZ);
        maxZ = Math.max(maxZ, pitchedZ);
      }
    }
    return new AxisAlignedBB(box.minX, minY / 16.0, minZ / 16.0,
        box.maxX, maxY / 16.0, maxZ / 16.0);
  }

  /** The registry path of the separate plumbizer mount block. */
  private static final String PLUMBIZER_BLOCK = "plumbizer_signal_mount";

  /** Where a dynamic mount kit meets its arm: the back of the kit's block, behind the head's. */
  private static final float KIT_CLAMP_Z = 32.0f;

  /**
   * Works out the pivot of the head at {@code pos}; see
   * {@link TileEntityTrafficSignalHead#getPitchPivot()}, which keeps the answer.
   *
   * @return {@code {y, z}} in the head's drawn frame, never null
   */
  static float[] derivePivot(World world, BlockPos pos, TileEntityTrafficSignalHead self) {
    Extent own = Extent.of(world, pos, self);
    if (own == null) {
      return new float[]{0.0f, REAR_FACE_Z};
    }
    BlockPos topPos = TileEntityTrafficSignalHead.columnTop(world, pos);
    BlockPos bottomPos = TileEntityTrafficSignalHead.columnBottom(world, pos);
    TileEntityTrafficSignalHead top = headAt(world, topPos, pos, self);
    TileEntityTrafficSignalHead bottom = headAt(world, bottomPos, pos, self);

    boolean onWire = top.isOnClusterHanger() || !Vec3d.ZERO.equals(top.getSpanWireOffset());
    if (onWire || top.getMountType() == SignalHeadMountType.OVERHEAD) {
      Extent upper = top == self ? own : Extent.of(world, top.getPos(), top);
      if (upper == null) {
        upper = own;
        top = self;
      }
      float y = 16.0f * (top.getPos().getY() - pos.getY()) + upper.top + upper.resting
          - own.resting;
      // A wire's drop meets the middle of the body; an overhead post stands on the block's.
      float z = onWire
          ? BLOCK_CENTRE + (float) (TrafficSignalBoundingBoxHelper.BODY_CENTRE_SETBACK * 16.0)
          : BLOCK_CENTRE;
      return new float[]{y, z};
    }

    // Hardware that clamps to a mast arm tips the head about the clamp: a built-in plumbizer
    // about its stem, a dynamic mount kit about the arm it is bolted to, so the head stays on
    // the arm at any angle.
    for (BlockPos at = topPos; at.getY() >= bottomPos.getY(); at = at.down()) {
      TileEntityTrafficSignalHead head = headAt(world, at, pos, self);
      float blockBase = 16.0f * (at.getY() - pos.getY()) - own.resting;
      float blockY = blockBase + BLOCK_CENTRE;
      IBlockState state = world.getBlockState(at);
      if (state.getBlock() instanceof AbstractBlockControllableSignalHead) {
        EnumFacing facing = state.getValue(AbstractBlockControllableSignalHead.FACING);
        if (head.getMountType() == SignalHeadMountType.PLUMBIZER) {
          // At the height the arm's tube really runs: an angled arm, a curve or a truss carries
          // it off the middle of the cell.
          return new float[]{blockBase + tubeHeight(world, at, facing), REAR_FACE_Z};
        }
        BlockPos behindPos = at.offset(facing.getOpposite());
        IBlockState behind = world.getBlockState(behindPos);
        if (behind.getBlock() instanceof BlockTrafficLightMountKit
            && behind.getValue(BlockTrafficLightMountKit.FACING) == facing) {
          return new float[]{blockY, KIT_CLAMP_Z};
        }
        // The plumbizer block: its stub meets the housing's back at the block's middle.
        if (behind.getBlock().getRegistryName() != null && PLUMBIZER_BLOCK.equals(
            behind.getBlock().getRegistryName().getPath())) {
          return new float[]{blockY, REAR_FACE_Z};
        }
      }
    }

    Extent lower = bottom == self ? own : Extent.of(world, bottom.getPos(), bottom);
    if (lower == null) {
      lower = own;
      bottom = self;
    }
    float y = 16.0f * (bottom.getPos().getY() - pos.getY()) + lower.bottom + lower.resting
        - own.resting;
    float z = bottom.standsOnPoleTopMount() ? lower.bottomAnchorZ : REAR_FACE_Z;
    return new float[]{y, z};
  }

  /** The height of the arm tube behind a block, in sixteenths above the block's floor. */
  private static float tubeHeight(World world, BlockPos at, EnumFacing facing) {
    float[] tube = SignalHeadArmTube.behind(world, at, facing);
    return tube == null ? BLOCK_CENTRE : tube[1];
  }

  private static TileEntityTrafficSignalHead headAt(World world, BlockPos at, BlockPos own,
      TileEntityTrafficSignalHead self) {
    if (at.equals(own)) {
      return self;
    }
    TileEntity tileEntity = world.getTileEntity(at);
    return tileEntity instanceof TileEntityTrafficSignalHead
        ? (TileEntityTrafficSignalHead) tileEntity : self;
  }

  /** The vertical extent of one head's housing, in its own drawn frame. */
  private static final class Extent {

    final float top;
    final float bottom;
    final float resting;
    final float bottomAnchorZ;

    private Extent(float top, float bottom, float resting, float bottomAnchorZ) {
      this.top = top;
      this.bottom = bottom;
      this.resting = resting;
      this.bottomAnchorZ = bottomAnchorZ;
    }

    @Nullable
    static Extent of(World world, BlockPos pos, TileEntityTrafficSignalHead head) {
      IBlockState state = world.getBlockState(pos);
      TrafficSignalSectionInfo[] infos = head.getSectionInfos();
      if (!(state.getBlock() instanceof AbstractBlockControllableSignalHead) || infos == null
          || infos.length == 0) {
        return null;
      }
      EnumFacing facing = state.getValue(AbstractBlockControllableSignalHead.FACING);
      TileEntityTrafficSignalHead.RenderLayout layout =
          head.getRenderLayout(state, facing, infos.length);
      float top = -Float.MAX_VALUE;
      float bottom = Float.MAX_VALUE;
      int bottomSection = 0;
      for (int i = 0; i < infos.length; i++) {
        float centre = layout.sectionYPositions[i] + 6.0f;
        float half = layout.sectionSizes[i] / 2.0f;
        top = Math.max(top, centre + half);
        if (centre - half < bottom) {
          bottom = centre - half;
          bottomSection = i;
        }
      }
      float anchor = TrafficSignalVertexData.mountAnchorZ(infos, layout.sectionSizes,
          bottomSection) + TrafficSignalBoundingBoxHelper.computeZPushBack(layout.sectionSizes);
      return new Extent(top, bottom, layout.restingSignalYOffset, anchor);
    }
  }
}

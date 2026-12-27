package com.micatechnologies.minecraft.csm.trafficaccessories;

import javax.annotation.Nonnull;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A preemption confirmation light that mounts on top of a mast arm, beside the preempt detector:
 * a PAR lamp facing the approach, or a 360 degree dome. It is a preemption beacon in every way
 * that matters (linked to a circuit with the Signal Link Tool, lit while a preempt triggered from
 * that circuit runs, and by redstone; the glow is the traffic beacon renderer's), with its own
 * model, lens and flash.
 *
 * <p>Its models are {@code gen_preempt_detector.py}'s and stand in the cell above a thin traffic
 * pole, a mount stub reaching down to it. The lens boxes here must match that script's.</p>
 *
 * @since 2026.10
 */
public class BlockPreemptConfirmationLight extends BlockPreemptBeacon {

  /** The kinds of confirmation light. */
  public enum Lamp {
    PAR_WHITE(false, 1.0f, 0.97f, 0.88f),
    PAR_BLUE(false, 0.2f, 0.4f, 1.0f),
    /** Red, so it lights for every emergency preempt and double flashes, as the beacon does. */
    DOME_RED(true, 1.0f, 0.15f, 0.1f);

    /** A 360 degree dome rather than a PAR lamp facing the approach. */
    final boolean dome;
    final float red;
    final float green;
    final float blue;

    Lamp(boolean dome, float red, float green, float blue) {
      this.dome = dome;
      this.red = red;
      this.green = green;
      this.blue = blue;
    }
  }

  /** The PAR lamp's box facing north: the yoke and can on their mount stub. */
  static final AxisAlignedBB PAR_BOX =
      new AxisAlignedBB(4.6 / 16, 0.0, 4.7 / 16, 11.4 / 16, 7.0 / 16, 11.0 / 16);

  /** The dome's box: its base, dome and cap. */
  static final AxisAlignedBB DOME_BOX =
      new AxisAlignedBB(5.0 / 16, 0.0, 5.0 / 16, 11.0 / 16, 5.6 / 16, 11.0 / 16);

  /** The PAR lamp's lens, facing north. */
  static final float[] PAR_LENS_FROM = {5.5f, 1.3f, 4.6f};
  static final float[] PAR_LENS_TO = {10.5f, 6.3f, 4.75f};

  /** The dome's lens, all round. */
  static final float[] DOME_LENS_FROM = {5.5f, -0.6f, 5.5f};
  static final float[] DOME_LENS_TO = {10.5f, 5.2f, 10.5f};

  // The span wire versions (#321, IPreemptSpanHung): each device raised to hang from the top of
  // its cell, its top at 11.8 px and a hanger pipe on up to 16. The PAR lamp hangs in its yoke
  // turned over, so its can is 2 px higher than the arm one's; the dome is 6.2 px higher.

  /** The hung PAR lamp's box facing north: the can, the yoke over it and the hanger pipe. */
  static final AxisAlignedBB PAR_SPAN_BOX =
      new AxisAlignedBB(4.6 / 16, 2.6 / 16, 4.7 / 16, 11.4 / 16, 1.0, 11.0 / 16);

  /** The hung dome's box: base, dome and cap, and the hanger pipe. */
  static final AxisAlignedBB DOME_SPAN_BOX =
      new AxisAlignedBB(5.0 / 16, 4.0 / 16, 5.0 / 16, 11.0 / 16, 1.0, 11.0 / 16);

  /** The hung PAR lamp's lens, facing north. */
  static final float[] PAR_SPAN_LENS_FROM = {5.5f, 3.3f, 4.6f};
  static final float[] PAR_SPAN_LENS_TO = {10.5f, 8.3f, 4.75f};

  /** The hung dome's lens, all round. */
  static final float[] DOME_SPAN_LENS_FROM = {5.5f, 5.6f, 5.5f};
  static final float[] DOME_SPAN_LENS_TO = {10.5f, 11.4f, 10.5f};

  // The pole-side versions (#338, IPreemptPoleMounted): each device raised 5 px from where the
  // arm-top one stands, on a bracket running back into the pole's cell. The boxes stop at this
  // cell's edge; the bracket and clamp beyond it are drawn only.

  /** The pole-side PAR lamp's box facing north: the yoke, the can and the bracket to the edge. */
  static final AxisAlignedBB PAR_POLE_BOX =
      new AxisAlignedBB(4.6 / 16, 2.4 / 16, 4.7 / 16, 11.4 / 16, 12.0 / 16, 1.0);

  /** The pole-side dome's box: base, dome, cap and the bracket to the cell's edge. */
  static final AxisAlignedBB DOME_POLE_BOX =
      new AxisAlignedBB(5.0 / 16, 2.4 / 16, 5.0 / 16, 11.0 / 16, 10.6 / 16, 1.0);

  /** The pole-side PAR lamp's lens, facing north. */
  static final float[] PAR_POLE_LENS_FROM = {5.5f, 6.3f, 4.6f};
  static final float[] PAR_POLE_LENS_TO = {10.5f, 11.3f, 4.75f};

  /** The pole-side dome's lens, all round. */
  static final float[] DOME_POLE_LENS_FROM = {5.5f, 4.4f, 5.5f};
  static final float[] DOME_POLE_LENS_TO = {10.5f, 10.2f, 10.5f};

  private final Lamp lamp;
  private final AxisAlignedBB box;
  private final float[] lensFrom;
  private final float[] lensTo;

  /** A light on top of a mast arm. */
  public BlockPreemptConfirmationLight(String registryName, Lamp lamp) {
    this(registryName, lamp, lamp.dome ? DOME_BOX : PAR_BOX,
        lamp.dome ? DOME_LENS_FROM : PAR_LENS_FROM, lamp.dome ? DOME_LENS_TO : PAR_LENS_TO);
  }

  private BlockPreemptConfirmationLight(String registryName, Lamp lamp, AxisAlignedBB box,
      float[] lensFrom, float[] lensTo) {
    super(registryName);
    this.lamp = lamp;
    this.box = box;
    this.lensFrom = lensFrom;
    this.lensTo = lensTo;
  }

  /**
   * Faces the player placing it, never up or down: it is placed onto the top of an arm, where the
   * clicked face would point it at the sky.
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return box;
  }

  @Override
  public float[] getBeaconLensFrom() {
    return lensFrom;
  }

  @Override
  public float[] getBeaconLensTo() {
    return lensTo;
  }

  @Override
  public float getBeaconColorR() {
    return lamp.red;
  }

  @Override
  public float getBeaconColorG() {
    return lamp.green;
  }

  @Override
  public float getBeaconColorB() {
    return lamp.blue;
  }

  /** A PAR lamp answers its own approach only; the red dome answers all, as the beacon does. */
  @Override
  public boolean isLitForAnyEmergencyPreempt() {
    return lamp.dome;
  }

  /**
   * A PAR lamp flashes once a second, longer than the beacon's double strobe, which the dome
   * keeps (0).
   */
  @Override
  public long getBeaconCycleMillis() {
    return lamp.dome ? 0L : 1000L;
  }

  @Override
  public long getBeaconPulseMillis() {
    return 350L;
  }

  @Override
  public long getBeaconFadeMillis() {
    return 120L;
  }

  /** One hung from a span wire, under a span wire mount. */
  public static class SpanHung extends BlockPreemptConfirmationLight implements IPreemptSpanHung {

    public SpanHung(String registryName, Lamp lamp) {
      super(registryName, lamp, lamp.dome ? DOME_SPAN_BOX : PAR_SPAN_BOX,
          lamp.dome ? DOME_SPAN_LENS_FROM : PAR_SPAN_LENS_FROM,
          lamp.dome ? DOME_SPAN_LENS_TO : PAR_SPAN_LENS_TO);
    }
  }

  /**
   * One clamped to the side of a post or pedestal pole: place it on the face of the pole that
   * looks up the approach.
   */
  public static class PoleMounted extends BlockPreemptConfirmationLight
      implements IPreemptPoleMounted {

    public PoleMounted(String registryName, Lamp lamp) {
      super(registryName, lamp, lamp.dome ? DOME_POLE_BOX : PAR_POLE_BOX,
          lamp.dome ? DOME_POLE_LENS_FROM : PAR_POLE_LENS_FROM,
          lamp.dome ? DOME_POLE_LENS_TO : PAR_POLE_LENS_TO);
    }

    @Override
    @Nonnull
    public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
      return getDefaultState().withProperty(FACING,
          IPreemptPoleMounted.placementFacing(facing, placer));
    }
  }
}

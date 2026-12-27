package com.micatechnologies.minecraft.csm.transit.canopy;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A continuous LED strip hung under a bus station canopy deck, in the block under it as the
 * {@link BlockCanopyDownlight} is: a slim white diffuser in a steel channel, flush with the
 * soffit, running along {@link #AXIS}. Strips set end to end along the same axis join into one
 * line ({@link #NEG}, {@link #POS}, actual state), with an end cap only where the line stops.
 *
 * <p>Under a shaped tile it is raised to the soffit and turned to lie on it ({@link #SEAT}, one
 * of {@link CanopyStyle#SEATS}), and it runs across the profile, along the ridge or valley line
 * where the soffit is level, whatever axis it stores ({@link CanopyStyle#runAxisUnder}); under a
 * flat deck it runs the way it was placed.</p>
 *
 * <p>It behaves as the downlight does: lit when placed, light 15; a click with an empty hand or a
 * change of redstone power (at the strip, or at the deck above it, so a photocell on the roof
 * works it) switches every light under the same canopy, downlights and strips alike
 * ({@link CanopyLights}). Lit, a strip projects Core's light-up air into the floor below, from
 * every other block of a line (where x + z is even), since a strip light every block would place
 * twice the air for no more light. Stored: {@link #LIT} (1), {@link #POWERED} (2) and the axis
 * (4 for z).</p>
 *
 * @since 2026.11
 */
public class BlockCanopyLightStrip extends AbstractBlockCanopyLight {

  /** The way the strip runs: stored, but under a shaped tile the tile decides (actual). */
  public static final PropertyEnum<EnumFacing.Axis> AXIS = BlockCanopyDeck.AXIS;
  /** The reach and slope it is raised and turned to under a sloped tile (actual). */
  public static final PropertyInteger SEAT =
      PropertyInteger.create("seat", 0, CanopyStyle.SEATS.length - 1);
  /** The line carries on toward the axis's negative end (north or west) (actual). */
  public static final PropertyBool NEG = PropertyBool.create("neg");
  /** The line carries on toward the axis's positive end (south or east) (actual). */
  public static final PropertyBool POS = PropertyBool.create("pos");

  /** What is clicked: a little wider than the strip, so it can be found from the floor. */
  private static final AxisAlignedBB ALONG_X =
      new AxisAlignedBB(0, 14 / 16.0, 5.5 / 16, 1, 1, 10.5 / 16);
  private static final AxisAlignedBB ALONG_Z =
      new AxisAlignedBB(5.5 / 16, 14 / 16.0, 0, 10.5 / 16, 1, 1);

  /**
   * Constructs the light strip.
   *
   * @param registryName its registry name
   */
  public BlockCanopyLightStrip(String registryName) {
    super(registryName);
    setDefaultState(blockState.getBaseState().withProperty(LIT, true)
        .withProperty(POWERED, false).withProperty(AXIS, EnumFacing.Axis.X)
        .withProperty(SEAT, 0).withProperty(NEG, false).withProperty(POS, false));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, LIT, POWERED, AXIS, SEAT, NEG, POS);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(LIT, (meta & 1) != 0)
        .withProperty(POWERED, (meta & 2) != 0)
        .withProperty(AXIS, (meta & 4) != 0 ? EnumFacing.Axis.Z : EnumFacing.Axis.X);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return (state.getValue(LIT) ? 1 : 0) | (state.getValue(POWERED) ? 2 : 0)
        | (state.getValue(AXIS) == EnumFacing.Axis.Z ? 4 : 0);
  }

  /** The axis the strip at {@code pos} is drawn along. */
  private static EnumFacing.Axis runAxis(IBlockAccess world, BlockPos pos, IBlockState state) {
    return CanopyStyle.runAxisUnder(world.getBlockState(pos.up()), state.getValue(AXIS));
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    EnumFacing.Axis axis = runAxis(world, pos, state);
    EnumFacing neg = EnumFacing.getFacingFromAxis(EnumFacing.AxisDirection.NEGATIVE, axis);
    return state.withProperty(AXIS, axis)
        .withProperty(SEAT, CanopyStyle.seatUnder(world.getBlockState(pos.up())))
        .withProperty(NEG, joins(world, pos.offset(neg), axis))
        .withProperty(POS, joins(world, pos.offset(neg.getOpposite()), axis));
  }

  /** Whether a strip drawn along the same axis is at {@code at}. */
  private boolean joins(IBlockAccess world, BlockPos at, EnumFacing.Axis axis) {
    IBlockState s = world.getBlockState(at);
    return s.getBlock() == this && runAxis(world, at, s) == axis;
  }

  /**
   * Runs the way the placer looks, unless it is set at the end of a strip, whose line it then
   * carries on.
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    for (EnumFacing side : EnumFacing.HORIZONTALS) {
      IBlockState s = world.getBlockState(pos.offset(side));
      if (s.getBlock() == this && s.getValue(AXIS) == side.getAxis()) {
        return getDefaultState().withProperty(AXIS, side.getAxis());
      }
    }
    return getDefaultState().withProperty(AXIS, placer.getHorizontalFacing().getAxis());
  }

  /** Every other block of a line does. */
  @Override
  protected boolean projectsAir(BlockPos pos) {
    return ((pos.getX() + pos.getZ()) & 1) == 0;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState here = source.getBlockState(pos);
    IBlockState s = here.getBlock() == this ? here : state;
    return runAxis(source, pos, s) == EnumFacing.Axis.X ? ALONG_X : ALONG_Z;
  }
}

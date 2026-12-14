package com.micatechnologies.minecraft.csm.venues.concourse;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.venues.BlockVenue;
import com.micatechnologies.minecraft.csm.venues.VenueRunCorners;
import javax.annotation.Nonnull;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The concession stand's front counter ({@code concession_counter}): a block-high counter with a
 * solid-surface top overhanging a front panel, an LED strip under the lip and an open shelf on
 * the server's side. Side by side the counters join into one run; where it stops a counter draws
 * an end panel. Runs turn L and T corners by themselves, as stairs do (#428): its one
 * {@link #SHAPE} property (actual state, worked out by {@link CsmRunCorners} among concession
 * counters of any finish) says whether a counter is a straight piece, where its run stops, and
 * which corner it turns. One with another counter behind it facing across it is an outside
 * corner, drawn as {@link BlockConcessionCounterCorner} is (or its mirror image, turning the
 * other way); one with another in front facing across it is an inside corner, the fronts meeting
 * inside the L. Two back to back, or side by side facing opposite ways, stay two runs.
 *
 * <p>The hand-placed outside corner, {@link BlockConcessionCounterCorner}, stays and still turns
 * a run: a counter beside one that turns into it counts that side joined, so draws no end panel
 * against it.</p>
 *
 * <p><b>Metadata</b>: bits 0-1 the facing (S 0, W 1, N 2, E 3), the customers' side; bits 2-3
 * the front panel's finish: 0 stainless, 1 navy, 2 crimson, 3 black. Nothing about the run is
 * stored, so worlds saved before the corners load unchanged. A sneak-click with an empty hand
 * steps the finish. The top is a block high, so a card terminal or a register set on it
 * stands in the cell above at its floor.</p>
 *
 * @since 2026.10
 */
public class BlockConcessionCounter extends BlockVenue {

  /** The front panel's finish. */
  public static final PropertyInteger FINISH = PropertyInteger.create("finish", 0, 3);
  /** The run's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  private static final AxisAlignedBB BOX = new AxisAlignedBB(0, 0, 0, 1, 1, 1);

  /**
   * Constructs the counter.
   *
   * @param registryName its registry name
   */
  public BlockConcessionCounter(String registryName) {
    super(registryName, Material.IRON, SoundType.METAL, 1.5F);
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(FINISH, 0));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, FINISH, SHAPE);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(FINISH, (meta >> 2) & 3);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | state.getValue(FINISH) << 2;
  }

  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return super.getStateForPlacement(world, pos, facing, hitX, hitY, hitZ, meta, placer)
        .withProperty(FINISH, (meta >> 2) & 3);
  }

  @Override
  public int damageDropped(IBlockState state) {
    return 0;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    EnumFacing f = state.getValue(FACING);
    CsmRunShape shape = VenueRunCorners.shape(world, pos, this, FACING);
    return state.withProperty(SHAPE, VenueRunCorners.joinedTo(shape,
        cornerBlockTurns(world, pos.offset(f.rotateYCCW()), f, true),
        cornerBlockTurns(world, pos.offset(f.rotateY()), f, false)));
  }

  /**
   * Whether the block at {@code pos}, beside a counter facing {@code facing}, is a hand-placed
   * outside corner carrying its run on: on the left a corner facing the same way, on the right a
   * corner facing one quarter clockwise.
   */
  static boolean cornerBlockTurns(IBlockAccess world, BlockPos pos, EnumFacing facing,
      boolean left) {
    IBlockState s = world.getBlockState(pos);
    return s.getBlock() instanceof BlockConcessionCounterCorner
        && s.getValue(FACING) == (left ? facing : facing.rotateY());
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    ItemStack held = player.getHeldItem(hand);
    if (!player.isSneaking() || !held.isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      int finish = (state.getValue(FINISH) + 1) & 3;
      world.setBlockState(pos, state.withProperty(FINISH, finish), 3);
      player.sendStatusMessage(new TextComponentTranslation("csm.venues.counter.finish",
          new TextComponentTranslation("csm.venues.counter.finish." + finish)), true);
    }
    return true;
  }
}

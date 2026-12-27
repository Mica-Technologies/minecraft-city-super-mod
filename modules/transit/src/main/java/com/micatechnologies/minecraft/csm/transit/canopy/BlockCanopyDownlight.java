package com.micatechnologies.minecraft.csm.transit.canopy;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.light.CsmLightupAir;
import javax.annotation.Nonnull;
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
 * A downlight hung under a bus station canopy deck: it stands in the block under the deck,
 * flush with the soffit, raised into the deck's block and tilted to lie on a sloped tile's
 * soffit ({@link #REACH}, {@link #TILT}). It is lit when placed. A click with an empty hand,
 * or a change of redstone power (on when power comes, off when it goes), switches every
 * light under the same canopy, downlights and light strips alike ({@link CanopyLights}): the
 * decks joined to the one above this light, walked side to side up to {@link #WALK_LIMIT} tiles. Power at the deck above counts too
 * ({@link BlockCanopyDeck} passes its neighbour changes down), so an inverted daylight sensor set
 * on the roof works the canopy's lights as a photocell does. Stored: {@link #LIT} (1) and
 * {@link #POWERED} (2), the power it last saw.
 *
 * <p>Lit, it projects Core's light-up air into the floor below it, as the street lights do
 * ({@link CsmLightupAir#projectColumn}): a canopy is 4 to 12 blocks up, and its own light 15
 * would reach the pavement at a third of that. A light placed lit (by the tool, a paste or a
 * command) places its air on the tick after it arrives.</p>
 *
 * @since 2026.11
 */
public class BlockCanopyDownlight extends AbstractBlockCanopyLight {

  /** How far up into the deck's block the light is raised to meet a sloped soffit (actual). */
  public static final PropertyInteger REACH =
      PropertyInteger.create("reach", 0, CanopyStyle.REACH_PX.length - 1);
  /** Tilted to lie flush on a sloped soffit (actual): {@link CanopyStyle#tiltUnder}. */
  public static final PropertyInteger TILT = PropertyInteger.create("tilt", 0, 8);

  /** The most deck tiles a switch walks. */
  public static final int WALK_LIMIT = CanopyLights.WALK_LIMIT;

  private static final AxisAlignedBB PUCK =
      new AxisAlignedBB(4.5 / 16, 14.75 / 16, 4.5 / 16, 11.5 / 16, 1, 11.5 / 16);

  /**
   * Constructs the downlight.
   *
   * @param registryName its registry name
   */
  public BlockCanopyDownlight(String registryName) {
    super(registryName);
    setDefaultState(blockState.getBaseState().withProperty(LIT, true)
        .withProperty(POWERED, false).withProperty(REACH, 0).withProperty(TILT, 0));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, LIT, POWERED, REACH, TILT);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(LIT, (meta & 1) != 0)
        .withProperty(POWERED, (meta & 2) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return (state.getValue(LIT) ? 1 : 0) | (state.getValue(POWERED) ? 2 : 0);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    IBlockState above = world.getBlockState(pos.up());
    return state.withProperty(REACH, CanopyStyle.reachUnder(above))
        .withProperty(TILT, CanopyStyle.tiltUnder(above));
  }

  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState();
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return PUCK;
  }
}

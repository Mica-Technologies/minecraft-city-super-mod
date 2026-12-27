package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A kitchen fitting with a lamp: the range hoods (chimney and under-cabinet) and the
 * under-cabinet light. It is placed lit; right-click switches its lamp off and on. Lit, it
 * gives the light level it was made with and the blockstate shows its lens glowing.
 *
 * <p>It follows redstone too: a change of power switches it on or off ({@link LampSwitching}).
 * {@link #LIT} is stored in the bit above the facing, {@link LampSwitching#POWERED} in the top
 * bit.</p>
 *
 * @since 2026.9
 */
public class BlockKitchenLight extends BlockResidentialFurniture implements ISwitchable {

  /** Whether the lamp is on. */
  public static final PropertyBool LIT = LampSwitching.LIT;

  private final int lightLevel;

  /**
   * Constructs a kitchen light.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   * @param lightLevel   the light it gives when lit, 0 to 15
   */
  public BlockKitchenLight(String registryName, int[] box, int lightLevel) {
    super(registryName, box, false);
    this.lightLevel = lightLevel;
    setDefaultState(getDefaultState().withProperty(LIT, true)
        .withProperty(LampSwitching.POWERED, false));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LIT, LampSwitching.POWERED);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return LampSwitching.fromMeta(super.getStateFromMeta(meta & 3), meta);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return super.getMetaFromState(state) | LampSwitching.toMeta(state);
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getLightValue(@Nonnull IBlockState state) {
    return state.getValue(LIT) ? lightLevel : 0;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (player.isSneaking()) {
      return false;
    }
    if (!world.isRemote) {
      boolean lit = !state.getValue(LIT);
      world.setBlockState(pos, state.withProperty(LIT, lit), 3);
      LampSwitching.click(world, pos, lit ? 0.6F : 0.5F);
    }
    return true;
  }

  /**
   * A change of redstone power switches it: on when power comes, off when it goes
   * ({@link LampSwitching}), so a light switch, linked or beside it, works it.
   */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, block, fromPos);
    LampSwitching.follow(world, pos, state);
  }
}

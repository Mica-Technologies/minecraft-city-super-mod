package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole.TRAFFIC_POLE_COLOR;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.jetbrains.annotations.NotNull;

public abstract class AbstractBrightLightPoleColored extends AbstractBrightLight {

  public static final PropertyEnum<TRAFFIC_POLE_COLOR> COLOR =
      PropertyEnum.create("color", TRAFFIC_POLE_COLOR.class);

  public static final TRAFFIC_POLE_COLOR DEFAULT_COLOR = TRAFFIC_POLE_COLOR.BLACK;

  /**
   * Constructs a bright light coloured to match the pole under it.
   *
   * @param registryName its registry name
   */
  public AbstractBrightLightPoleColored(String registryName) {
    super(registryName);
  }

  /**
   * Creates a new {@link BlockStateContainer} for the block with the required properties for
   * rotation and state.
   *
   * @return a new {@link BlockStateContainer} for the block
   *
   * @see Block#createBlockState()
   * @since 1.0
   */
  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, STATE, COLOR);
  }

  @Override
  @SuppressWarnings("deprecation")
  public @NotNull IBlockState getActualState(@NotNull IBlockState state,
      @NotNull IBlockAccess worldIn,
      @NotNull BlockPos pos) {
    // Check if block below is a traffic pole
    AbstractBlockTrafficPole trafficPoleOrNull = getBlockBelowIfTrafficPole(worldIn, pos);
    TRAFFIC_POLE_COLOR color = DEFAULT_COLOR;
    if (trafficPoleOrNull != null) {
      color = trafficPoleOrNull.getTrafficPoleColor();
    }
    return state.withProperty(COLOR, color);
  }

  public static AbstractBlockTrafficPole getBlockBelowIfTrafficPole(IBlockAccess worldIn,
      BlockPos pos) {
    IBlockState stateOfBlockBelow = worldIn.getBlockState(pos.down());
    return (stateOfBlockBelow.getBlock() instanceof AbstractBlockTrafficPole)
        ? (AbstractBlockTrafficPole) stateOfBlockBelow.getBlock()
        : null;
  }
}

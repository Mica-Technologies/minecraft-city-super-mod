package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.transit.platform.BlockPlatformFixture;
import java.util.Random;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The body scanner's operator screen (issue #434): a monitor on a pedestal that stands beside
 * the lane, facing the officer, and shows the generic body outline. It follows any
 * {@link BlockBodyScanner} within {@link BlockBodyScanner#MONITOR_REACH} blocks: the outline
 * goes green on a clear scan and shows a marked box on an alarm, for as long as the scanner's
 * lamp does. On its own it is a prop.
 *
 * <p>Stored in metadata: the facing and {@link #LIGHT}.</p>
 *
 * @since 2026.12
 */
public class BlockBodyScannerMonitor extends BlockPlatformFixture {

  /** The screen: 0 idle, 1 clear, 2 alarm. */
  public static final PropertyInteger LIGHT = PropertyInteger.create("light", 0, 2);

  /**
   * Constructs a monitor.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockBodyScannerMonitor(String registryName, double[] box) {
    super(registryName, box, false, 4);
    setDefaultState(getDefaultState().withProperty(LIGHT, 0));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LIGHT);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(LIGHT, Math.min(2, (meta >> 2) & 3));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(LIGHT) << 2);
  }

  /**
   * Shows a scan's result on every monitor near a scanner.
   *
   * @param world  the world
   * @param origin the scanner's cell 0
   * @param reach  how far to look, in blocks, each way on the level; one block down, two up
   * @param light  what to show: 0 idle, 1 clear, 2 alarm
   */
  static void showNear(World world, BlockPos origin, int reach, int light) {
    for (BlockPos.MutableBlockPos p : BlockPos.getAllInBoxMutable(
        origin.add(-reach, -1, -reach), origin.add(reach, 2, reach))) {
      if (!world.isBlockLoaded(p)) {
        continue;
      }
      IBlockState state = world.getBlockState(p);
      if (state.getBlock() instanceof BlockBodyScannerMonitor
          && state.getValue(LIGHT) != light) {
        BlockPos at = p.toImmutable();
        world.setBlockState(at, state.withProperty(LIGHT, light), 3);
        if (light != 0) {
          // its own way back, in case the scanner is gone by then
          world.scheduleUpdate(at, state.getBlock(), BlockBodyScanner.HOLD_TICKS + 2);
        }
      }
    }
  }

  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    if (state.getValue(LIGHT) != 0) {
      world.setBlockState(pos, state.withProperty(LIGHT, 0), 3);
    }
  }

  @Override
  public int getLightValue(@Nonnull IBlockState state, IBlockAccess world,
      @Nonnull BlockPos pos) {
    return 4;
  }
}

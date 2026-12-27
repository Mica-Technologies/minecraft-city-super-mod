package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A segment of a linear LED light, the long slim fixture of a modern open office: one block a
 * segment, joined into one fixture along a run, flush to the ceiling or hung below it on aircraft
 * cables.
 *
 * <p>Stored: the facing and the light state, as every bright light (metadata is full). Everything
 * else is actual state:</p>
 * <ul>
 *   <li>{@code front} / {@code back}: whether the run goes on past this segment towards its facing
 *   and away from it, to a segment on the same axis at the same height; an end cap is drawn where
 *   it does not.</li>
 *   <li>{@code hung}: flush against the ceiling when the block above has a solid underside;
 *   otherwise the fixture hangs lower in its block on cables.</li>
 *   <li>{@code cable}: a hung segment's cable up out of the top of its block, at a run's ends,
 *   every fourth block along it, and under a {@link BlockLinearLightHanger}, which carries the
 *   cable up to the ceiling a block at a time.</li>
 * </ul>
 *
 * <p>A run is one fixture: a click switches every segment of it, and redstone powering any
 * segment powers the whole run, up to {@link LinearLightRun#MAX_SEGMENTS} segments; in a longer
 * one each segment answers for itself. The models come from
 * {@code dev-env-utils/scripts/gen_linear_lights.py}.</p>
 *
 * @since 2026.10
 */
public class BlockLinearLight extends AbstractBrightLight {

  public static final PropertyBool FRONT = PropertyBool.create("front");
  public static final PropertyBool BACK = PropertyBool.create("back");
  public static final PropertyBool HUNG = PropertyBool.create("hung");
  public static final PropertyBool CABLE = PropertyBool.create("cable");

  /**
   * Set on the server thread while a run is being switched. Every segment changed tells its
   * neighbours, which are segments of the same run: they have nothing to work out again.
   */
  private static boolean switching;

  private static final AxisAlignedBB BOX_SURFACE = new AxisAlignedBB(6.5 / 16, 13 / 16.0, 0,
      9.5 / 16, 1, 1);
  private static final AxisAlignedBB BOX_HUNG = new AxisAlignedBB(6.5 / 16, 10 / 16.0, 0,
      9.5 / 16, 13 / 16.0, 1);

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;

  public BlockLinearLight(String registryName) {
    this(initRegistryName(registryName), registryName);
  }

  private BlockLinearLight(Void ignored, String registryName) {
    this.registryName = registryName;
    setDefaultState(getDefaultState().withProperty(FRONT, false).withProperty(BACK, false)
        .withProperty(HUNG, false).withProperty(CABLE, false));
  }

  private static Void initRegistryName(String name) {
    PENDING_REGISTRY_NAME.set(name);
    return null;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  @Override
  public int getBrightLightXOffset() {
    return 0;
  }

  @Nonnull
  @Override
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, STATE, FRONT, BACK, HUNG, CABLE);
  }

  /** Whether a segment at {@code pos} hangs: the block above gives it no solid underside. */
  private static boolean hung(IBlockAccess world, BlockPos pos) {
    BlockPos up = pos.up();
    IBlockState above = world.getBlockState(up);
    return above.getBlockFaceShape(world, up, EnumFacing.DOWN) != BlockFaceShape.SOLID;
  }

  /** Whether the segment beside {@code pos} towards {@code side} continues this one's run. */
  private static boolean joins(IBlockAccess world, BlockPos pos, IBlockState state,
      EnumFacing side, boolean hung) {
    BlockPos next = pos.offset(side);
    IBlockState other = world.getBlockState(next);
    return other.getBlock() instanceof BlockLinearLight
        && other.getValue(FACING).getAxis() == state.getValue(FACING).getAxis()
        && hung(world, next) == hung;
  }

  @Nonnull
  @Override
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos) {
    EnumFacing facing = state.getValue(FACING);
    boolean hung = hung(world, pos);
    boolean front = joins(world, pos, state, facing, hung);
    boolean back = joins(world, pos, state, facing.getOpposite(), hung);
    int along = facing.getAxis() == EnumFacing.Axis.X ? pos.getX() : pos.getZ();
    boolean cable = hung && (!front || !back || Math.floorMod(along, 4) == 0
        || world.getBlockState(pos.up()).getBlock() instanceof BlockLinearLightHanger);
    return state.withProperty(FRONT, front).withProperty(BACK, back).withProperty(HUNG, hung)
        .withProperty(CABLE, cable);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return hung(source, pos) ? BOX_HUNG : BOX_SURFACE;
  }

  @Nonnull
  @Override
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  /** The run through {@code pos}, never reading a chunk that is not loaded. */
  private static LinearLightRun run(World world, BlockPos pos, IBlockState state) {
    boolean hung = hung(world, pos);
    return LinearLightRun.walk(pos, state.getValue(FACING), (at, side) -> {
      if (!world.isBlockLoaded(at.offset(side))) {
        return LinearLightRun.Next.UNLOADED;
      }
      return joins(world, at, state, side, hung) ? LinearLightRun.Next.JOINED
          : LinearLightRun.Next.END;
    });
  }

  /**
   * The automatic state (0 off, 1 on) redstone asks of a run; {@code current} while part of the
   * run or of its surroundings is not loaded and no power was found in the rest.
   */
  private static int automaticState(World world, LinearLightRun run, int current) {
    boolean known = run.isComplete();
    for (BlockPos at : run.getSegments()) {
      if (!world.isAreaLoaded(at, 2)) {
        known = false;
      } else if (world.isBlockPowered(at)) {
        return 1;
      }
    }
    return known ? 0 : current;
  }

  /**
   * Puts {@code stateValue} on every segment of the run, with its light-up air, then tells the
   * blocks around the changed segments once.
   *
   * @param automaticOnly leave the segments a player switched by hand as they are
   */
  private static void switchRun(World world, LinearLightRun run, int stateValue,
      boolean automaticOnly) {
    boolean lit = stateValue == 1 || stateValue == 3;
    List<BlockPos> changed = new ArrayList<>();
    boolean outer = switching;
    switching = true;
    try {
      for (BlockPos at : run.getSegments()) {
        IBlockState other = world.getBlockState(at);
        if (!(other.getBlock() instanceof BlockLinearLight)
            || other.getValue(STATE) == stateValue
            || automaticOnly && other.getValue(STATE) > 1) {
          continue;
        }
        world.setBlockState(at, other.withProperty(STATE, stateValue), 2);
        ((BlockLinearLight) other.getBlock()).handleAirLightBlock(lit, world, at);
        changed.add(at);
      }
      for (BlockPos at : changed) {
        world.notifyNeighborsOfStateChange(at, world.getBlockState(at).getBlock(), false);
      }
    } finally {
      switching = outer;
    }
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    if (world.isRemote) {
      return super.onBlockActivated(world, pos, state, player, hand, facing, hitX, hitY, hitZ);
    }
    boolean result;
    boolean outer = switching;
    switching = true;
    try {
      result = super.onBlockActivated(world, pos, state, player, hand, facing, hitX, hitY, hitZ);
    } finally {
      switching = outer;
    }
    IBlockState now = world.getBlockState(pos);
    if (now.getBlock() instanceof BlockLinearLight) {
      LinearLightRun run = run(world, pos, now);
      int stateValue = now.getValue(STATE);
      if (stateValue <= 1) {
        // back to automatic: any powered segment lights the whole run
        stateValue = automaticState(world, run, stateValue);
      }
      switchRun(world, run, stateValue, false);
    }
    return result;
  }

  @Override
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (world.isRemote || switching) {
      return;
    }
    int current = state.getValue(STATE);
    // redstone matters only in the automatic states (0 off, 1 on)
    if (current > 1) {
      return;
    }
    LinearLightRun run = run(world, pos, state);
    switchRun(world, run, automaticState(world, run, current), true);
  }
}

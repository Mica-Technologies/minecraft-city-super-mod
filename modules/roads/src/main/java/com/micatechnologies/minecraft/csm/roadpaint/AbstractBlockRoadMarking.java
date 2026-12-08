package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRoadMarking;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRoadSurfaceAware;
import com.micatechnologies.minecraft.csm.codeutils.RoadSurfaceHeight;
import com.micatechnologies.minecraft.csm.codeutils.RoadSurfaceHeight.MarkingBase;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Something painted on the road: a line ({@link BlockRoadPaint}) or a symbol
 * ({@link BlockRoadPaintSymbol}).
 *
 * <p>It is placed in the cell above the road and drawn down onto it, whatever height the road is
 * (any sixteenth, a slab, a full block). It has no collision and no height of its own, so nothing
 * walking or driving over it notices it. Markings stack: one placed on top of another is drawn on
 * the same road just above it, which is how a stop bar crosses a lane line. A bollard, a cone or any
 * other device that settles onto the road stands on the marking (see {@link ICsmRoadMarking} and
 * {@link RoadSurfaceHeight}).</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public abstract class AbstractBlockRoadMarking extends AbstractBlock
    implements ICsmRoadMarking, ICsmNoSnowAccumulation {

  /** How tall the selection box is: enough to click, not a height anything stands on. */
  private static final double SELECTION_HEIGHT = 1.0 / 16.0;

  /**
   * Carries the registry name to the superclass constructor, which asks for it before this
   * class's fields are assigned.
   */
  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;

  /**
   * Constructs an {@link AbstractBlockRoadMarking}.
   *
   * @param registryName the registry name
   */
  protected AbstractBlockRoadMarking(String registryName) {
    super(initRegistryName(registryName), SoundType.STONE, "pickaxe", 0, 0.3F, 1F, 0F, 0);
    this.registryName = registryName;
  }

  private static Material initRegistryName(String name) {
    PENDING_REGISTRY_NAME.set(name);
    return Material.CIRCUITS;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  @Override
  public int damageDropped(IBlockState state) {
    return 0;
  }

  // --- where it is drawn ----------------------------------------------------------------------

  /**
   * Where this marking lies, falling back to the bottom of its own cell where nothing below it
   * can be painted (a block set by command over air, say), so that it is still drawn and can still
   * be broken.
   */
  private static MarkingBase baseOf(IBlockAccess world, BlockPos pos) {
    MarkingBase base = RoadSurfaceHeight.markingBaseBelow(world, pos);
    return base != null ? base : new MarkingBase(0.0, 0);
  }

  @Override
  public double getMarkingRoadSurface(IBlockAccess world, BlockPos pos) {
    return baseOf(world, pos).surface;
  }

  @Override
  public int getMarkingLayer(IBlockAccess world, BlockPos pos) {
    return baseOf(world, pos).layer;
  }

  @Override
  @Nonnull
  public Block.EnumOffsetType getOffsetType() {
    return Block.EnumOffsetType.XYZ;
  }

  /** The model is drawn at the bottom of its cell; this moves it onto the road, plus its lift. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public Vec3d getOffset(IBlockState state, IBlockAccess world, BlockPos pos) {
    return new Vec3d(0.0, getMarkingTop(world, pos), 0.0);
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    if (source == null || pos == null) {
      return new AxisAlignedBB(0.0, 0.0, 0.0, 1.0, SELECTION_HEIGHT, 1.0);
    }
    double top = getMarkingTop(source, pos);
    return new AxisAlignedBB(0.0, top, 0.0, 1.0, top + SELECTION_HEIGHT, 1.0);
  }

  /** Nothing walking or driving over paint notices it. */
  @Nullable
  @Override
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return NULL_AABB;
  }

  @Override
  public boolean isPassable(IBlockAccess worldIn, BlockPos pos) {
    return true;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  /** Paint is a surface for nothing that attaches to a face: a torch on it would float. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public EnumPushReaction getPushReaction(IBlockState state) {
    return EnumPushReaction.DESTROY;
  }

  // --- placing and keeping it ------------------------------------------------------------------

  @Override
  public boolean canPlaceBlockAt(World worldIn, @Nonnull BlockPos pos) {
    return super.canPlaceBlockAt(worldIn, pos) && canPaintAt(worldIn, pos);
  }

  /**
   * Gets whether a marking could be painted at a position: something below it takes paint.
   *
   * @param world the world
   * @param pos   the position
   *
   * @return true if there is something to paint on
   */
  protected static boolean canPaintAt(IBlockAccess world, BlockPos pos) {
    return RoadSurfaceHeight.markingBaseBelow(world, pos) != null;
  }

  /**
   * Comes off with whatever it was painted on, and redraws (with whatever stands on it) when that
   * changes height.
   */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, blockIn, fromPos);
    if (!world.isRemote && fromPos.equals(pos.down()) && !canPaintAt(world, pos)) {
      dropBlockAsItem(world, pos, state, 0);
      world.setBlockToAir(pos);
      return;
    }
    RoadSurfaceHeight.markSurfaceRenderUpdate(world, pos, fromPos);
  }

  // --- clicking what stands on it ----------------------------------------------------------------

  /**
   * Also traces the markings and the device stacked on this one. Those are drawn down here, below
   * their own cells, and a look that only passes through this cell would otherwise never reach
   * them: a bollard standing on two layers of paint could not be broken from beside it.
   */
  @Nullable
  @Override
  @SuppressWarnings("deprecation")
  public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos,
      Vec3d start, Vec3d end) {
    RayTraceResult best = rayTrace(pos, start, end, state.getBoundingBox(world, pos));
    for (int k = 1; k <= RoadSurfaceHeight.MAX_MARKING_LAYERS; k++) {
      BlockPos up = pos.up(k);
      IBlockState above = world.getBlockState(up);
      Block block = above.getBlock();
      RayTraceResult hit;
      if (block instanceof AbstractBlockRoadMarking) {
        hit = rayTrace(up, start, end, above.getBoundingBox(world, up));
      } else if (block instanceof ICsmRoadSurfaceAware) {
        hit = above.collisionRayTrace(world, up, start, end);
      } else {
        break;
      }
      best = nearer(best, hit, start);
      if (!(block instanceof AbstractBlockRoadMarking)) {
        break;
      }
    }
    return best;
  }

  private static RayTraceResult nearer(RayTraceResult a, RayTraceResult b, Vec3d from) {
    if (a == null) {
      return b;
    }
    if (b == null) {
      return a;
    }
    return a.hitVec.squareDistanceTo(from) <= b.hitVec.squareDistanceTo(from) ? a : b;
  }
}

package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRoadMarking;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRoadSurfaceAware;
import com.micatechnologies.minecraft.csm.codeutils.RoadSurfaceHeight;
import com.micatechnologies.minecraft.csm.codeutils.RoadSurfaceHeight.MarkingBase;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A road paint line: one cell of a straight or slanted lane line, centre line, stop bar or
 * crosswalk bar, in one colour and one stroke.
 *
 * <p>The paint is placed in the cell above the road and drawn down onto it, whatever height the
 * road is (any sixteenth, a slab, a full block). It has no collision and no height of its own, so
 * nothing walking or driving over it notices it. Two pieces of paint stack: one placed on top of
 * another is drawn on the same road just above it, which is how a stop bar crosses a lane line. A
 * bollard, a cone or any other device that settles onto the road stands on the paint (see
 * {@link ICsmRoadMarking} and {@link RoadSurfaceHeight}).</p>
 *
 * <p>The block's metadata is the cell of the line and its direction ({@link RoadPaintShape},
 * a contract with world generators). Placed by hand, it continues a line of the same block it is
 * placed next to, or starts one running the way the player faces. With an empty hand,
 * right-clicking steps it to the next cell and sneak-right-clicking turns it.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockRoadPaint extends AbstractBlock
    implements ICsmRoadMarking, ICsmNoSnowAccumulation {

  /**
   * The metadata, which is the shape ({@link RoadPaintShape}). Every block has all sixteen
   * values, so that the property does not depend on the slope the constructor has not yet
   * stored when the superclass builds the state container; a slope that uses fewer reads the
   * spare values as shapes it does use.
   */
  public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 15);

  /** How tall the selection box is: enough to click, not a height anything stands on. */
  private static final double SELECTION_HEIGHT = 1.0 / 16.0;

  /**
   * Carries the registry name to the superclass constructor, which asks for it before this
   * class's fields are assigned.
   */
  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;
  private final RoadPaintColour colour;
  private final RoadPaintWidth width;
  private final RoadPaintSlope slope;

  /**
   * Constructs a {@link BlockRoadPaint}.
   *
   * @param colour the paint colour
   * @param width  the stroke
   * @param slope  the run of the line
   */
  public BlockRoadPaint(RoadPaintColour colour, RoadPaintWidth width, RoadPaintSlope slope) {
    super(initRegistryName(registryName(colour, width, slope)), SoundType.STONE, "pickaxe", 0,
        0.3F, 1F, 0F, 0);
    this.registryName = registryName(colour, width, slope);
    this.colour = colour;
    this.width = width;
    this.slope = slope;
    setDefaultState(blockState.getBaseState().withProperty(SHAPE, 0));
  }

  /**
   * Constructs the {@link BlockRoadPaint} a registry name names, as the tab lists them (the
   * guidebook generator reads the name off that line).
   *
   * @param registryName {@code road_paint_<colour>_<width>_<slope>}
   *
   * @throws IllegalArgumentException if the name is not a road paint block's
   */
  public BlockRoadPaint(String registryName) {
    this(parse(registryName, RoadPaintColour.values()), parse(registryName,
        RoadPaintWidth.values()), parse(registryName, RoadPaintSlope.values()));
  }

  /** Finds the one value of an enum that, with the others, spells out the registry name. */
  private static <E extends Enum<E>> E parse(String name, E[] values) {
    for (RoadPaintColour c : RoadPaintColour.values()) {
      for (RoadPaintWidth w : RoadPaintWidth.values()) {
        for (RoadPaintSlope s : RoadPaintSlope.values()) {
          if (registryName(c, w, s).equals(name)) {
            for (E e : values) {
              if (e == c || e == w || e == s) {
                return e;
              }
            }
          }
        }
      }
    }
    throw new IllegalArgumentException("Not a road paint block: " + name);
  }

  /**
   * Gets the registry name of the paint block of a colour, stroke and slope:
   * {@code road_paint_<colour>_<width>_<slope>}.
   *
   * @param colour the colour
   * @param width  the stroke
   * @param slope  the slope
   *
   * @return the registry name
   */
  public static String registryName(RoadPaintColour colour, RoadPaintWidth width,
      RoadPaintSlope slope) {
    return "road_paint_" + colour.getToken() + "_" + width.getToken() + "_" + slope.getToken();
  }

  private static Material initRegistryName(String name) {
    PENDING_REGISTRY_NAME.set(name);
    return Material.CIRCUITS;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  public RoadPaintColour getColour() {
    return colour;
  }

  public RoadPaintWidth getWidth() {
    return width;
  }

  public RoadPaintSlope getSlope() {
    return slope;
  }

  /**
   * Gets the shape a state of this block draws.
   *
   * @param state the state
   *
   * @return the shape
   */
  public RoadPaintShape getShape(IBlockState state) {
    return RoadPaintShape.fromMeta(slope, state.getValue(SHAPE));
  }

  /**
   * Gets the state of this block that draws a shape.
   *
   * @param shape the shape
   *
   * @return the state
   */
  public IBlockState stateFor(RoadPaintShape shape) {
    return getDefaultState().withProperty(SHAPE, RoadPaintShape.toMeta(slope, shape));
  }

  // --- state --------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, SHAPE);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(SHAPE, meta & 15);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(SHAPE);
  }

  @Override
  public int damageDropped(IBlockState state) {
    return 0;
  }

  // --- where it is drawn ----------------------------------------------------------------------

  /**
   * Where this paint lies, falling back to the bottom of its own cell where nothing below it can
   * be painted (a block set by command over air, say), so that it is still drawn and can still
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

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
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
    return super.canPlaceBlockAt(worldIn, pos)
        && RoadSurfaceHeight.markingBaseBelow(worldIn, pos) != null;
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
    if (!world.isRemote && fromPos.equals(pos.down())
        && RoadSurfaceHeight.markingBaseBelow(world, pos) == null) {
      dropBlockAsItem(world, pos, state, 0);
      world.setBlockToAir(pos);
      return;
    }
    RoadSurfaceHeight.markSurfaceRenderUpdate(world, pos, fromPos);
  }

  /**
   * Continues a line of this block placed beside it, or starts one running the way the player
   * faces.
   */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
    for (RoadPaintShape orientation : orientationsFor(placer)) {
      RoadPaintShape continued = continuation(world, pos, orientation);
      if (continued != null) {
        return stateFor(continued);
      }
    }
    return stateFor(orientationsFor(placer).get(0));
  }

  /**
   * The orientations this block can take (cell 0), the one the placer faces first.
   */
  private List<RoadPaintShape> orientationsFor(@Nullable EntityLivingBase placer) {
    double hx = 0.0;
    double hz = 1.0;
    if (placer != null) {
      float yaw = placer.rotationYaw * 0.017453292F;
      hx = -MathHelper.sin(yaw);
      hz = MathHelper.cos(yaw);
    }
    boolean alongX = slope.getFixedAlongX() != null ? slope.getFixedAlongX()
        : Math.abs(hx) > Math.abs(hz);
    double along = alongX ? hx : hz;
    double lateral = alongX ? hz : hx;
    boolean drift = slope != RoadPaintSlope.STRAIGHT && along * lateral < 0;

    List<RoadPaintShape> out = new ArrayList<>();
    out.add(new RoadPaintShape(0, drift, alongX));
    for (boolean ax : new boolean[]{alongX, !alongX}) {
      if (slope.getFixedAlongX() != null && ax != slope.getFixedAlongX()) {
        continue;
      }
      for (boolean dr : new boolean[]{drift, !drift}) {
        if (slope == RoadPaintSlope.STRAIGHT && dr) {
          continue;
        }
        RoadPaintShape shape = new RoadPaintShape(0, dr, ax);
        if (!out.contains(shape)) {
          out.add(shape);
        }
      }
    }
    return out;
  }

  /**
   * Gets the cell of a line with the given orientation that a block at this position would be,
   * judged from the paint beside it, or {@code null} if nothing beside it is part of such a line.
   */
  @Nullable
  private RoadPaintShape continuation(IBlockAccess world, BlockPos pos,
      RoadPaintShape orientation) {
    int n = slope.getCells();
    for (int cell = 0; cell < n; cell++) {
      RoadPaintShape mine = new RoadPaintShape(cell, orientation.driftNegative,
          orientation.alongX);
      // Something before this cell that this one follows, or after it that it leads into.
      RoadPaintShape before = sameRunAt(world, RoadPaintRuns.previous(slope, mine, pos), mine);
      if (before != null && RoadPaintRuns.nextCell(slope, before.cell) == cell) {
        return mine;
      }
      RoadPaintShape after = sameRunAt(world, RoadPaintRuns.next(slope, mine, pos), mine);
      if (after != null && RoadPaintRuns.previousCell(slope, after.cell) == cell) {
        return mine;
      }
    }
    // A slant leaving or joining a straight line of the same stroke at the middle of a unit.
    int middle = slope.getMiddleCell();
    if (middle > 0) {
      BlockPos back = orientation.alongX ? pos.west() : pos.north();
      BlockPos ahead = orientation.alongX ? pos.east() : pos.south();
      if (isStraightAlong(world, back, orientation.alongX)) {
        return new RoadPaintShape(middle, orientation.driftNegative, orientation.alongX);
      }
      if (isStraightAlong(world, ahead, orientation.alongX)) {
        return new RoadPaintShape(middle - 1, orientation.driftNegative, orientation.alongX);
      }
    }
    return null;
  }

  /** The shape of this same block at a position, a cell up or down included, if it runs alike. */
  @Nullable
  private RoadPaintShape sameRunAt(IBlockAccess world, BlockPos at, RoadPaintShape run) {
    for (int dy : new int[]{0, -1, 1}) {
      IBlockState state = world.getBlockState(at.up(dy));
      if (state.getBlock() == this) {
        RoadPaintShape shape = getShape(state);
        if (shape.sameRun(run)) {
          return shape;
        }
      }
    }
    return null;
  }

  /** Whether a straight line of this stroke runs along the given axis at a position. */
  private boolean isStraightAlong(IBlockAccess world, BlockPos at, boolean alongX) {
    for (int dy : new int[]{0, -1, 1}) {
      IBlockState state = world.getBlockState(at.up(dy));
      if (state.getBlock() instanceof BlockRoadPaint) {
        BlockRoadPaint other = (BlockRoadPaint) state.getBlock();
        if (other.slope == RoadPaintSlope.STRAIGHT && other.width == width
            && other.getShape(state).alongX == alongX) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * With an empty hand, steps the paint to the next cell of its line, or with sneak turns it to
   * the next direction. Holding anything, the click goes on to place it.
   */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      RoadPaintShape shape = getShape(state);
      RoadPaintShape next;
      if (player.isSneaking()) {
        List<RoadPaintShape> orientations = orientationsFor(null);
        int at = 0;
        for (int i = 0; i < orientations.size(); i++) {
          if (orientations.get(i).sameRun(shape)) {
            at = i;
          }
        }
        RoadPaintShape turned = orientations.get((at + 1) % orientations.size());
        next = new RoadPaintShape(shape.cell, turned.driftNegative, turned.alongX);
      } else {
        next = new RoadPaintShape(RoadPaintRuns.nextCell(slope, shape.cell),
            shape.driftNegative, shape.alongX);
      }
      world.setBlockState(pos, stateFor(next), 3);
    }
    return true;
  }

  // --- clicking what stands on it ----------------------------------------------------------------

  /**
   * Also traces the paint and the device stacked on this one. Those are drawn down here, below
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
      if (block instanceof BlockRoadPaint) {
        hit = rayTrace(up, start, end, above.getBoundingBox(world, up));
      } else if (block instanceof ICsmRoadSurfaceAware) {
        hit = above.collisionRayTrace(world, up, start, end);
      } else {
        break;
      }
      best = nearer(best, hit, start);
      if (!(block instanceof BlockRoadPaint)) {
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

package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A road paint line: one cell of a straight or slanted lane line, centre line, stop bar or
 * crosswalk bar, in one colour and one stroke.
 *
 * <p>How it lies on the road, stacks and carries devices is {@link AbstractBlockRoadMarking}'s.</p>
 *
 * <p>The block's metadata is the cell of the line and its direction ({@link RoadPaintShape},
 * a contract with world generators). Placed by hand, it continues a line of the same block it is
 * placed next to, or starts one running the way the player faces. With an empty hand,
 * right-clicking steps it to the next cell and sneak-right-clicking turns it.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockRoadPaint extends AbstractBlockRoadMarking {

  /**
   * The metadata, which is the shape ({@link RoadPaintShape}). Every block has all sixteen
   * values, so that the property does not depend on the slope the constructor has not yet
   * stored when the superclass builds the state container; a slope that uses fewer reads the
   * spare values as shapes it does use.
   */
  public static final PropertyInteger SHAPE = PropertyInteger.create("shape", 0, 15);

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
    super(registryName(colour, width, slope));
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
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }

  // --- placing and keeping it ------------------------------------------------------------------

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
}

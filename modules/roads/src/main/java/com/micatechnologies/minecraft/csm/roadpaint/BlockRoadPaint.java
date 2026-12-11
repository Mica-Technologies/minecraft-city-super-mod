package com.micatechnologies.minecraft.csm.roadpaint;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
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
    return RoadPaintLines.orientationsFor(slope, placer);
  }

  /**
   * Gets the cell of a line with the given orientation that a block at this position would be,
   * judged from the line beside it: this same block, or a reflector of the same slope sitting in
   * one of its gaps. A slant also leaves or joins a straight line of the same stroke.
   */
  @Nullable
  private RoadPaintShape continuation(IBlockAccess world, BlockPos pos,
      RoadPaintShape orientation) {
    return RoadPaintLines.continuation(world, pos, slope, orientation, this::lineShapeOf,
        this::straightShapeOf);
  }

  /** The shape of a state if it is a cell of a line of this block (or a reflector in it). */
  @Nullable
  private RoadPaintShape lineShapeOf(IBlockState state) {
    if (state.getBlock() == this) {
      return getShape(state);
    }
    if (state.getBlock() instanceof BlockRoadReflector
        && ((BlockRoadReflector) state.getBlock()).getSlope() == slope) {
      return ((BlockRoadReflector) state.getBlock()).getShape(state);
    }
    return null;
  }

  /** The shape of a state if it is a straight line of this stroke. */
  @Nullable
  private RoadPaintShape straightShapeOf(IBlockState state) {
    if (state.getBlock() instanceof BlockRoadPaint) {
      BlockRoadPaint other = (BlockRoadPaint) state.getBlock();
      if (other.slope == RoadPaintSlope.STRAIGHT && other.width == width) {
        return other.getShape(state);
      }
    }
    return null;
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

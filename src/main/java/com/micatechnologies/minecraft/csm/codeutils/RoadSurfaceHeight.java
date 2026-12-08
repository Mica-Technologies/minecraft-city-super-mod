package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Resolves the height of the surface a block is standing on, so that a block placed in the cell
 * above a road can settle onto it instead of floating above it.
 *
 * <p>Road surfaces are not all one block tall. A road that climbs is built from blocks whose top
 * face sits at some fraction of the way up their cell, and a device placed on such a road is
 * placed in the cell <em>above</em> it and must be pulled back down by whatever the road did not
 * fill. That is what {@link #offsetFor(IBlockAccess, BlockPos)} returns.</p>
 *
 * <p>Nothing here knows or asks which mod supplied the surface. The height is read from the
 * bounding box the block below already reports through the vanilla block API, which means the
 * same code lands a traffic cone correctly on a road that steps in sixteenths, on a vanilla
 * bottom slab, and on a snow layer, with no dependency on anything.</p>
 *
 * <p><b>Three consumers must agree.</b> A block using this has to apply the same offset to its
 * rendering ({@code getOffset}), to its bounding box (which in this codebase feeds both selection
 * and collision, see {@link AbstractBlock#getBoundingBox}), and to any tile entity renderer it
 * draws on top. A tile entity renderer draws in world space and knows nothing about
 * {@code getOffset}, so leaving it out puts the lit part of a device at a different height from
 * the device.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public final class RoadSurfaceHeight {

  /**
   * The surface height that means "do not move": the block below fills its cell, or is not
   * something that should be settled onto at all.
   *
   * @since 1.0
   */
  public static final double NO_OFFSET = 1.0;

  /**
   * The furthest a block may ever be pulled down, in blocks.
   *
   * <p>One block covers settling onto a road of any height. The second covers settling onto a
   * flat marking laid over such a road, which is itself drawn a cell high and pulled down, so its
   * own top face can sit below its cell. Anything asking for more than that is a surface this was
   * not written for, and dropping a device two metres through the world is worse than leaving it
   * where the player put it.</p>
   *
   * @since 1.0
   */
  private static final double MAX_DROP = 2.0;

  /**
   * How many markings may be painted one over another in a road column.
   *
   * <p>Two covers what roads actually carry -- a stop bar or a crosswalk across a lane line --
   * and keeps a device standing on the stack within {@link #MAX_MARKING_DROP}.</p>
   *
   * @since 2026.12
   */
  public static final int MAX_MARKING_LAYERS = 2;

  /**
   * The furthest anything may be pulled down onto a marking, in blocks: a device on the second
   * layer of paint over a road of the lowest part height is three cells above that road.
   *
   * @since 2026.12
   */
  public static final double MAX_MARKING_DROP = 1.0 + MAX_MARKING_LAYERS;

  /**
   * How far each layer of paint is drawn above the one below it (the first above the road), in
   * blocks. Enough to keep the depth buffer from mixing paint and road a long way off, little
   * enough that the paint reads as flat from the side.
   *
   * @since 2026.12
   */
  public static final double MARKING_LIFT = 0.01;

  /**
   * The tallest a foreign flat overlay may be and still be painted over as a marking, in blocks.
   *
   * @since 2026.12
   */
  private static final double FOREIGN_MARKING_MAX_HEIGHT = 1.0 / 16.0 + 1.0e-4;

  /**
   * How far a bounding box may fall short of its cell's horizontal extent and still count as a
   * full footprint, in blocks.
   *
   * @since 1.0
   */
  private static final double FOOTPRINT_TOLERANCE = 0.05;

  /**
   * Utility class; not instantiable.
   *
   * @since 1.0
   */
  private RoadSurfaceHeight() {
    throw new AssertionError("RoadSurfaceHeight is a utility class and must not be instantiated");
  }

  /**
   * Gets the height of the top face of the block below the given position, in that block's own
   * frame, or {@link #NO_OFFSET} if there is nothing there worth settling onto.
   *
   * <p>The cases, in the order they are tested:</p>
   * <ol>
   *   <li><b>Air.</b> Nothing to stand on, so nothing to settle onto.</li>
   *   <li><b>A CSM road marking</b> ({@link ICsmRoadMarking}). The top of its paint, which is
   *       drawn on the road below it however far down that is: a device stands on a painted
   *       cell, even over two layers of paint on a part-height road.</li>
   *   <li><b>Another surface-aware block.</b> Devices sit on each other as placed rather than
   *       compounding one another's offsets, which also keeps this from recursing down a
   *       stack.</li>
   *   <li><b>Not a full footprint.</b> A torch, a fence post or a block reporting a degenerate
   *       empty box is not a surface; settling onto its top face would leave a device floating
   *       in the middle of its cell.</li>
   *   <li><b>Fills or overfills its cell.</b> Nothing to settle by.</li>
   *   <li><b>Anything else.</b> The top of its box — which may be below its own cell, because a
   *       flat marking laid on a road that climbs is itself drawn pulled down onto that road. A
   *       device settles onto the top of whatever is actually there, so it stands on the marking
   *       rather than through it, at every road height alike.</li>
   * </ol>
   *
   * @param world the block access to read from
   * @param pos   the position of the block that is settling, not of the surface below it
   *
   * @return the height of the surface below, or {@link #NO_OFFSET} if there is none
   *
   * @since 1.0
   */
  public static double surfaceBelow(IBlockAccess world, BlockPos pos) {
    if (world == null || pos == null) {
      return NO_OFFSET;
    }

    BlockPos below = pos.down();
    IBlockState state = world.getBlockState(below);
    if (state.getBlock().isAir(state, world, below)) {
      return NO_OFFSET;
    }
    if (state.getBlock() instanceof ICsmRoadMarking) {
      // Stand on the paint, which is drawn on the road however many cells down that is.
      double top = ((ICsmRoadMarking) state.getBlock()).getMarkingTop(world, below);
      return top < 1.0 && top > 1.0 - MAX_MARKING_DROP ? top : NO_OFFSET;
    }
    if (state.getBlock() instanceof ICsmRoadSurfaceAware) {
      return NO_OFFSET;
    }

    AxisAlignedBB box;
    try {
      box = state.getBoundingBox(world, below);
    } catch (Exception e) {
      // A block that cannot describe itself here is not one to settle onto.
      return NO_OFFSET;
    }
    return surfaceFromBox(box);
  }

  /**
   * Gets the height of the surface a bounding box presents, or {@link #NO_OFFSET} if it does not
   * present one.
   *
   * <p>This is the whole of the decision described on
   * {@link #surfaceBelow(IBlockAccess, BlockPos)}, separated from reading the world so that it
   * can be exercised directly.</p>
   *
   * @param box the bounding box of the block below, in its own cell's frame
   *
   * @return the height of the surface it presents, or {@link #NO_OFFSET} if it presents none
   *
   * @since 1.0
   */
  public static double surfaceFromBox(AxisAlignedBB box) {
    if (box == null) {
      return NO_OFFSET;
    }

    boolean fullFootprint = box.minX <= FOOTPRINT_TOLERANCE
        && box.maxX >= 1.0 - FOOTPRINT_TOLERANCE
        && box.minZ <= FOOTPRINT_TOLERANCE
        && box.maxZ >= 1.0 - FOOTPRINT_TOLERANCE;
    if (!fullFootprint) {
      return NO_OFFSET;
    }

    if (box.maxY >= 1.0 || box.maxY <= -MAX_DROP + 1.0) {
      return NO_OFFSET;
    }
    return box.maxY;
  }

  /**
   * Gets the vertical offset a block must apply to settle onto a surface at the given height.
   *
   * @param surface the height of the surface, as returned by {@link #surfaceFromBox}
   *
   * @return the offset to apply, at most zero and never below {@code -}{@link #MAX_DROP}
   *
   * @since 1.0
   */
  public static double offsetForSurface(double surface) {
    if (surface >= NO_OFFSET) {
      return 0.0;
    }
    return Math.max(-(NO_OFFSET - surface), -MAX_DROP);
  }

  /**
   * Gets the vertical offset a block at the given position must apply to sit flush on the
   * surface below it.
   *
   * @param world the block access to read from
   * @param pos   the position of the block that is settling
   *
   * @return the offset to apply, at most zero and never below {@code -}{@link #MAX_DROP}
   *
   * @since 1.0
   */
  public static double offsetFor(IBlockAccess world, BlockPos pos) {
    double surface = surfaceBelow(world, pos);
    if (surface >= NO_OFFSET) {
      return 0.0;
    }
    // A generic surface never asks for more than MAX_DROP (surfaceFromBox refuses one that
    // would); only a marking reports a top far enough down to need the deeper limit.
    return Math.max(-(NO_OFFSET - surface), -MAX_MARKING_DROP);
  }

  /**
   * Redraws a settling block when the surface beneath it changes.
   *
   * <p>The offset is read from a neighbour, so a change to that neighbour marks the neighbour's
   * chunk section for a rebuild and not the settling block's. The two are usually the same
   * section, but a device standing on the top block of one is not, which is exactly the case that
   * would be missed.</p>
   *
   * <p>Only a change directly below matters, so the column check is what keeps this from
   * redrawing on every unrelated neighbour update. The range covers one block either side, which
   * carries the update along a stack of settling blocks.</p>
   *
   * @param world   the world the block is in
   * @param pos     the position of the settling block
   * @param fromPos the position of the neighbour that changed
   *
   * @since 1.0
   */
  public static void markSurfaceRenderUpdate(World world, BlockPos pos, BlockPos fromPos) {
    if (world == null || pos == null || fromPos == null) {
      return;
    }
    if (fromPos.getX() != pos.getX() || fromPos.getZ() != pos.getZ()
        || fromPos.getY() >= pos.getY()) {
      return;
    }
    // Up to the device standing on a full stack of markings, which reads its height from a road
    // that is not its neighbour.
    world.markBlockRangeForRenderUpdate(pos.down(), pos.up(MAX_MARKING_LAYERS));
  }

  /**
   * Gets the lift a marking on the given layer of a stack is drawn at above the road.
   *
   * @param layer the layer, {@code 0} for paint on the road itself
   *
   * @return the lift, in blocks
   *
   * @since 2026.12
   */
  public static double markingLift(int layer) {
    return MARKING_LIFT * (Math.max(0, layer) + 1);
  }

  /**
   * Where a marking placed at a position would be painted: the road it lies on and which layer
   * of the stack it would be.
   *
   * @since 2026.12
   */
  public static final class MarkingBase {

    /** The road's height in the marking's own frame, at most {@code 0}. */
    public final double surface;

    /** The layer of the stack, {@code 0} for paint on the road itself. */
    public final int layer;

    /**
     * Constructs a {@link MarkingBase}.
     *
     * @param surface the road's height in the marking's frame
     * @param layer   the layer of the stack
     */
    public MarkingBase(double surface, int layer) {
      this.surface = surface;
      this.layer = layer;
    }
  }

  /**
   * Works out where a marking at the given position is painted, or that it cannot be painted
   * there at all.
   *
   * <p>The cases, in order:</p>
   * <ol>
   *   <li><b>Air</b>, or a <b>device</b> ({@link ICsmRoadSurfaceAware}): nothing to paint.</li>
   *   <li><b>Another CSM marking.</b> The same road, one layer up -- unless that marking is
   *       already the top layer {@link #MAX_MARKING_LAYERS} allows.</li>
   *   <li><b>A flat overlay from another mod</b>: a full-footprint box no taller than a
   *       sixteenth that is itself drawn at an offset, which is how a painted marking that
   *       settles onto a road describes itself. That overlay counts as the first layer, so
   *       this one is painted as the second, on the road below it. A carpet does not count: it
   *       is not drawn at an offset.</li>
   *   <li><b>A full block</b>: its top, the bottom of this cell.</li>
   *   <li><b>A part-height surface</b>: its top, as {@link #surfaceFromBox} reads it.</li>
   *   <li><b>Anything else</b> (a torch, a fence post, a block overfilling its cell): nothing to
   *       paint.</li>
   * </ol>
   *
   * @param world the block access to read from
   * @param pos   the position of the marking
   *
   * @return where it is painted, or {@code null} if it cannot be
   *
   * @since 2026.12
   */
  public static MarkingBase markingBaseBelow(IBlockAccess world, BlockPos pos) {
    if (world == null || pos == null) {
      return null;
    }
    BlockPos below = pos.down();
    IBlockState state = world.getBlockState(below);
    if (state.getBlock().isAir(state, world, below)) {
      return null;
    }
    if (state.getBlock() instanceof ICsmRoadMarking) {
      ICsmRoadMarking marking = (ICsmRoadMarking) state.getBlock();
      int layer = marking.getMarkingLayer(world, below) + 1;
      if (layer >= MAX_MARKING_LAYERS) {
        return null;
      }
      return new MarkingBase(marking.getMarkingRoadSurface(world, below) - 1.0, layer);
    }
    if (state.getBlock() instanceof ICsmRoadSurfaceAware) {
      return null;
    }

    AxisAlignedBB box;
    try {
      box = state.getBoundingBox(world, below);
    } catch (Exception e) {
      return null;
    }
    return markingBaseFromBox(box, state.getBlock().getOffsetType() != Block.EnumOffsetType.NONE);
  }

  /**
   * The decision {@link #markingBaseBelow} makes for a block that is not a CSM one, separated
   * from reading the world so that it can be exercised directly.
   *
   * @param box    the bounding box of the block below, in its own cell's frame
   * @param offset whether that block is drawn at an offset from its cell
   *
   * @return where a marking above it is painted, or {@code null} if it cannot be
   *
   * @since 2026.12
   */
  public static MarkingBase markingBaseFromBox(AxisAlignedBB box, boolean offset) {
    if (box == null) {
      return null;
    }
    boolean fullFootprint = box.minX <= FOOTPRINT_TOLERANCE
        && box.maxX >= 1.0 - FOOTPRINT_TOLERANCE
        && box.minZ <= FOOTPRINT_TOLERANCE
        && box.maxZ >= 1.0 - FOOTPRINT_TOLERANCE;
    if (!fullFootprint || box.maxY - box.minY <= 0.0) {
      return null;
    }
    if (offset && box.maxY - box.minY <= FOREIGN_MARKING_MAX_HEIGHT && box.maxY < 1.0
        && box.minY > -1.0) {
      return new MarkingBase(box.minY - 1.0, 1);
    }
    if (box.maxY >= 1.0) {
      return box.maxY <= 1.0 + 1.0e-4 ? new MarkingBase(0.0, 0) : null;
    }
    double surface = surfaceFromBox(box);
    return surface >= NO_OFFSET ? null : new MarkingBase(surface - 1.0, 0);
  }
}

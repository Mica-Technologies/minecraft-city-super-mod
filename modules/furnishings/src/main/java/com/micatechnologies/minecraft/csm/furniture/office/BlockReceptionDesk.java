package com.micatechnologies.minecraft.csm.furniture.office;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenCabinet;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenFront;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenLine;
import java.util.Locale;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The reception desk: a transaction counter a block high over a front panel, the
 * receptionist's work surface behind it at a desk's height, a drawer bank under that. Desks of
 * one laminate join left and right into one counter as the kitchen's base cabinets join into one
 * countertop ({@link BlockKitchenCabinet}), side panels only where the run stops, and, like
 * stairs, turn a corner by themselves: a desk whose neighbour at its back faces across it is an
 * outside corner, the counter and its front panel wrapping round the outside of the L; one whose
 * neighbour at its front faces across it is an inside corner, the two counters meeting in the
 * inside of the L. Nothing is placed by hand and nothing is stored: {@link #CORNER} is actual
 * state, read from the neighbours as the run's ends are.
 *
 * <p>A corner is drawn in one orientation per kind. An outside corner between a desk facing
 * north and one facing east is the same desk whichever way it was placed, so the actual state
 * turns it to the facing that has the other arm on its right ({@link #shape}); with
 * {@link #LEFT} or {@link #RIGHT} pinned on the side a corner never ends on, the corners add
 * eight drawn states to the run's sixteen.</p>
 *
 * <p>The service desk and the pharmacy counters, drawn from this desk's parts, stay
 * {@link BlockKitchenCabinet}s of {@link KitchenLine#RECEPTION}: straight runs.</p>
 *
 * @since 2026.12
 */
public class BlockReceptionDesk extends BlockKitchenCabinet {

  /** Which corner a desk turns, if any. */
  public enum Corner implements IStringSerializable {
    /** A straight run. */
    NONE,
    /** The counter wraps round the outside of the L. */
    OUTER,
    /** The counters meet in the inside of the L. */
    INNER;

    @Nonnull
    @Override
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  /** The corner this desk turns (actual state). */
  public static final PropertyEnum<Corner> CORNER = PropertyEnum.create("corner", Corner.class);

  /** Full block: an outside corner's counter runs the whole of two sides. */
  private static final int[] BOX = {0, 0, 0, 16, 16, 16};

  /**
   * Constructs a reception desk.
   *
   * @param registryName its registry name, ending in its laminate
   */
  public BlockReceptionDesk(String registryName) {
    super(registryName, BOX, KitchenLine.RECEPTION, 9, KitchenFront.DRAWERS);
    setDefaultState(getDefaultState().withProperty(CORNER, Corner.NONE));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LEFT, RIGHT, CORNER);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world, BlockPos pos) {
    IBlockState actual = super.getActualState(state, world, pos);
    Shape shape = shape(world, pos, state.getValue(FACING));
    if (shape.corner == Corner.NONE) {
      return actual.withProperty(CORNER, Corner.NONE);
    }
    EnumFacing g = shape.facing;
    IBlockState s = actual.withProperty(FACING, g).withProperty(CORNER, shape.corner);
    if (shape.corner == Corner.OUTER) {
      // The run it ends goes on to its left; the other arm is at its back.
      return s.withProperty(LEFT, joins(world, pos, g.rotateYCCW(), g)).withProperty(RIGHT, true);
    }
    // The run it ends goes on to its right; the other arm is in front of it.
    return s.withProperty(RIGHT, joins(world, pos, g.rotateY(), g)).withProperty(LEFT, true);
  }

  /**
   * Takes a straight run facing its own way on either side; an outside corner, its run on its
   * left and the other arm at its back; an inside corner, its run on its right and the other arm
   * in front of it.
   */
  @Override
  public boolean acceptsRun(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side,
      EnumFacing runFacing) {
    Shape shape = shape(world, pos, state.getValue(FACING));
    EnumFacing g = shape.facing;
    switch (shape.corner) {
      case OUTER:
        return (side == g.rotateYCCW() && runFacing == g)
            || (side == g.getOpposite() && runFacing == g.rotateY());
      case INNER:
        return (side == g.rotateY() && runFacing == g)
            || (side == g && runFacing == g.rotateY());
      default:
        return acceptsRun(state, side, runFacing);
    }
  }

  /**
   * Which corner the desk at {@code pos}, stored facing {@code f}, turns, and the facing it is
   * drawn at. Read from the neighbours' stored facings only, never their actual state, so two
   * corners side by side never ask each other.
   *
   * <p>Outside: the desk behind it faces across it. Inside: the desk in front of it does. Either
   * way the side the turn leaves free must not carry on the run straight, or the desk is the
   * middle of a run with another desk butting into it, and stays straight.</p>
   */
  private Shape shape(IBlockAccess world, BlockPos pos, EnumFacing f) {
    EnumFacing back = facingOf(world, pos.offset(f.getOpposite()));
    if (back != null && back.getAxis() != f.getAxis()) {
      // Turned so that the other arm faces the corner's right.
      EnumFacing g = back == f.rotateY() ? f : back;
      if (facingOf(world, pos.offset(g.rotateY())) != g) {
        return new Shape(Corner.OUTER, g);
      }
    }
    EnumFacing front = facingOf(world, pos.offset(f));
    if (front != null && front.getAxis() != f.getAxis()) {
      EnumFacing g = front == f.rotateY() ? f : front;
      if (facingOf(world, pos.offset(g.rotateYCCW())) != g) {
        return new Shape(Corner.INNER, g);
      }
    }
    return new Shape(Corner.NONE, f);
  }

  /** The stored facing of a reception desk of this laminate at {@code pos}, or null. */
  @Nullable
  private EnumFacing facingOf(IBlockAccess world, BlockPos pos) {
    IBlockState other = world.getBlockState(pos);
    if (!(other.getBlock() instanceof BlockReceptionDesk)) {
      return null;
    }
    BlockReceptionDesk desk = (BlockReceptionDesk) other.getBlock();
    return desk.getFinish().equals(getFinish()) ? other.getValue(FACING) : null;
  }

  /** A corner and the facing it is drawn at. */
  private static final class Shape {

    private final Corner corner;
    private final EnumFacing facing;

    private Shape(Corner corner, EnumFacing facing) {
      this.corner = corner;
      this.facing = facing;
    }
  }
}

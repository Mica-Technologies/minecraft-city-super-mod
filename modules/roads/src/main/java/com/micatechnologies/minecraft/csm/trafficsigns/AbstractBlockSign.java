package com.micatechnologies.minecraft.csm.trafficsigns;

import com.micatechnologies.minecraft.csm.trafficaccessories.BlockTrafficPoleMastArmCurve;
import com.micatechnologies.minecraft.csm.trafficaccessories.truss.ISignTruss;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableHZEight;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPole;
import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.DirectionEight;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmPostPassesThrough;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import com.micatechnologies.minecraft.csm.codeutils.SignShift;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.ISpanWireHangable;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.SpanWireHangOffset;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import mcp.MethodsReturnNonnullByDefault;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.jetbrains.annotations.NotNull;

@MethodsReturnNonnullByDefault
public abstract class AbstractBlockSign extends AbstractBlockRotatableHZEight
    implements ICsmNoSnowAccumulation, ISpanWireHangable {

  public static final PropertyBool DOWNWARD = PropertyBool.create("downward");
  /**
   * How far behind the middle of the block a setback sign's own post sits, in blocks.
   *
   * <p>Read off the setback model: the panel is a thin plate at z 12.5 to 13, and the post behind
   * it runs z 13 to 16, centre 14.5 -- which is 0.40625 past the middle of the block.
   *
   * <p>The post, deliberately, and not the panel. A span's drop coming down to the panel plane
   * clips through the face of the sign; coming down to the post it lands squarely on top of the
   * mounting the sign already has, which is where a real one would be bolted.
   */
  private static final double SETBACK_PANEL_OFFSET = 0.40625;

  /**
   * Brings a span's drop hardware back onto the panel instead of through its face.
   *
   * <p>Only in setback, which is the mode a sign on a span is always put into -- see
   * {@code SpanWireHangOffset.hangsFromSpan}. In any other mode the panel is at the front of its
   * block, where a drop coming down the centre line is already behind it and needs no help.
   */
  /**
   * A sign is bolted to the wire and wired to nothing, so its mount shows no coiled conductor.
   */
  @Override
  public boolean needsSpanConductorFeed() {
    return false;
  }

  /**
   * Where a span's drop should come down to: the top of the panel as actually drawn.
   *
   * <p>Taken from the bounding box, so a sign shifted downward in its block is met at its real top
   * rather than at the top of the block it nominally occupies.
   */
  @Override
  public double getSpanHangerTopY(IBlockAccess world, BlockPos pos, IBlockState state) {
    return pos.getY() + getBlockBoundingBox(state.getActualState(world, pos), world, pos).maxY;
  }

  @Override
  public net.minecraft.util.math.Vec3d getSpanHardwareOffset(IBlockAccess world, BlockPos pos,
      IBlockState state) {
    final IBlockState actual = state.getActualState(world, pos);
    if (actual.getValue(SHIFT) != SignShift.SETBACK) {
      return net.minecraft.util.math.Vec3d.ZERO;
    }
    final DirectionEight back = actual.getValue(FACING).getOpposite();
    // Normalised, because a sign may face a diagonal and its raw step is then (+-1, +-1) --
    // root two long, which would set a diagonal sign back further than a square-on one.
    final double length = Math.hypot(back.getOffsetX(), back.getOffsetZ());
    if (length < 1.0e-9) {
      return net.minecraft.util.math.Vec3d.ZERO;
    }
    final double scale = SETBACK_PANEL_OFFSET / length;
    return new net.minecraft.util.math.Vec3d(
        back.getOffsetX() * scale, 0.0, back.getOffsetZ() * scale);
  }

  public static final PropertyEnum<SignShift> SHIFT =
      PropertyEnum.create("shift", SignShift.class);

  /** Constructs a sign whose class names itself. */
  public AbstractBlockSign() {
    this(null);
  }

  /**
   * Constructs a sign whose class is used for more than one block.
   *
   * @param registryName the registry name, or {@code null} if the class overrides
   *                     {@link #getBlockRegistryName()}
   */
  protected AbstractBlockSign(@Nullable String registryName) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  /**
   * Retrieves the bounding box of the block.
   *
   * @param state  the block state
   * @param source the block access
   * @param pos    the block position
   *
   * @return The bounding box of the block.
   *
   * @since 1.0
   */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    SignShift shift = state.getValue(SHIFT);
    double minY = reachesIntoSlab(state, source, pos) ? -0.5 : 0.0;

    switch (shift) {
      case SETBACK:
        // Sign panel at z~12.5 model units; 5-unit deep box centered on sign
        return new AxisAlignedBB(0, minY, 0.625, 1, 1, 0.9375);
      case BACKTOBACK:
        // Sign panel at z~28.5 model units; box extends past block edge to cover sign
        return new AxisAlignedBB(0, 0, 0.6875, 1, 1, 1.8125);
      default:
        return new AxisAlignedBB(0, minY, 0, 1, 1, 0.21875);
    }
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nullable
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess worldIn,
      BlockPos pos) {
    IBlockState actualState = state.getActualState(worldIn, pos);
    SignShift shift = actualState.getValue(SHIFT);

    switch (shift) {
      case BACKTOBACK:
        return NULL_AABB;
      case SETBACK:
        double minY = reachesIntoSlab(actualState, worldIn, pos) ? -0.5 : 0.0;
        AxisAlignedBB bb = new AxisAlignedBB(0, minY, 0.75, 1, 1, 0.8125);
        return RotationUtils.rotateBoundingBoxByFacing(bb, actualState.getValue(FACING));
      default:
        return RotationUtils.rotateBoundingBoxByFacing(
            getBlockBoundingBox(actualState, worldIn, pos), actualState.getValue(FACING));
    }
  }

  /**
   * Retrieves whether the block is an opaque cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is an opaque cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block is a full cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is a full cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block connects to redstone.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return {@code true} if the block connects to redstone, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return false;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  public boolean getBlockBelowIsSlab(IBlockAccess source, BlockPos pos) {
    return source.getBlockState(pos.down()).getBlock() instanceof BlockSlab;
  }

  /**
   * Whether the block below is a low barrier — a guardrail — that this sign's post passes down
   * through to the ground rather than stopping on.
   *
   * @param source the block access
   * @param pos    the position of this sign
   *
   * @return true if the post should reach one block further down, through the block below
   *
   * @see ICsmPostPassesThrough
   * @since 2026.9
   */
  public boolean getBlockBelowPassesPostThrough(IBlockAccess source, BlockPos pos) {
    return source.getBlockState(pos.down()).getBlock() instanceof ICsmPostPassesThrough;
  }

  /**
   * Whether the box should reach half a block down into a slab below.
   *
   * <p>{@link #DOWNWARD} draws the post reaching down onto a slab or through a guardrail, but only
   * the slab's case extends the BOX: a guardrail has a box of its own in that cell, and a sign box
   * lapping over it would take the clicks meant for the rail.</p>
   */
  protected boolean reachesIntoSlab(IBlockState state, @Nullable IBlockAccess source,
      BlockPos pos) {
    return state.getValue(DOWNWARD) && source != null && getBlockBelowIsSlab(source, pos);
  }

  /**
   * {@inheritDoc}
   *
   * <p>Any sign block on any other: a sign on its post, and a post on a post, are one assembly.
   * Nothing else passes its facing up — a sign put up on a guardrail faces the road the player
   * chose, not the way the rail happens to.</p>
   */
  @Override
  protected boolean inheritsFacingFrom(IBlockState below) {
    return below.getBlock() instanceof AbstractBlockSign;
  }

  /**
   * Whether {@code state} is signal arm hardware a sign hangs in front of: a pole or straight arm,
   * or a cell of a curved mast arm upsweep (#269), which is not a traffic pole block but carries
   * the same tube through its cell.
   */
  private static boolean isSignalArm(IBlockState state) {
    return state.getBlock() instanceof AbstractBlockTrafficPole
        || state.getBlock() instanceof BlockTrafficPoleMastArmCurve;
  }

  public boolean getBlockIsInFrontOfSignalArm(IBlockAccess source, BlockPos pos) {
    IBlockState sourceBlockState = source.getBlockState(pos);
    if (!(sourceBlockState.getBlock() instanceof AbstractBlockSign)) {
      return false;
    }
    DirectionEight facing8 = source.getBlockState(pos).getValue(FACING);
    if (facing8 == DirectionEight.N) {
      return isSignalArm(source.getBlockState(pos.offset(
              BlockUtils.getRelativeFacing(EnumFacing.NORTH, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.S) {
      return isSignalArm(source.getBlockState(pos.offset(
              BlockUtils.getRelativeFacing(EnumFacing.SOUTH, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.E) {
      return isSignalArm(source.getBlockState(
              pos.offset(BlockUtils.getRelativeFacing(EnumFacing.EAST, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.W) {
      return isSignalArm(source.getBlockState(
              pos.offset(BlockUtils.getRelativeFacing(EnumFacing.WEST, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.NE) {
      return isSignalArm(source.getBlockState(pos.offset(
              BlockUtils.getRelativeFacing(EnumFacing.NORTH, EnumFacing.SOUTH)))) || isSignalArm(source.getBlockState(
              pos.offset(BlockUtils.getRelativeFacing(EnumFacing.EAST, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.NW) {
      return isSignalArm(source.getBlockState(pos.offset(
              BlockUtils.getRelativeFacing(EnumFacing.NORTH, EnumFacing.SOUTH)))) || isSignalArm(source.getBlockState(
              pos.offset(BlockUtils.getRelativeFacing(EnumFacing.WEST, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.SE) {
      return isSignalArm(source.getBlockState(pos.offset(
              BlockUtils.getRelativeFacing(EnumFacing.SOUTH, EnumFacing.SOUTH)))) || isSignalArm(source.getBlockState(
              pos.offset(BlockUtils.getRelativeFacing(EnumFacing.EAST, EnumFacing.SOUTH))));
    } else if (facing8 == DirectionEight.SW) {
      return isSignalArm(source.getBlockState(pos.offset(
              BlockUtils.getRelativeFacing(EnumFacing.SOUTH, EnumFacing.SOUTH)))) || isSignalArm(source.getBlockState(
              pos.offset(BlockUtils.getRelativeFacing(EnumFacing.WEST, EnumFacing.SOUTH))));
    }
    return false;
  }

  /**
   * What the back-to-back rule needs to know about the blocks around a sign, so the rule can be
   * run, and tested, without a world.
   *
   * @since 2026.12
   */
  interface SignStackView {

    /**
     * The facing of the sign at {@code pos}, or {@code null} if there is no sign there.
     */
    @Nullable
    DirectionEight signFacing(BlockPos pos);

    /**
     * Whether {@code pos} holds something other than a sign that a sign's post stands on: a slab,
     * a traffic pole, a guardrail the post passes down through, or the ground -- any block with a
     * solid top.
     *
     * <p>The ground was missing until #399. Two posts built side by side on the ground, facing
     * opposite ways, then counted as a pair hung in the air, and the tie-break moved one of them
     * back to back: the bottom block of that post, whose back-to-back model is empty because the
     * partner's post is meant to be standing there, simply vanished, leaving its box behind.</p>
     */
    boolean isPostSupport(BlockPos pos);
  }

  /**
   * How far down a column of stacked signs the rule follows the stack before it takes a sign below
   * as support without asking how that sign is drawn. Far taller than any real assembly; it only
   * bounds the work on a pathological pillar of signs.
   */
  static final int MAX_STACK_DEPTH = 16;

  /** The world as the back-to-back rule sees it. */
  private static SignStackView viewOf(IBlockAccess source) {
    return new SignStackView() {
      @Override
      @Nullable
      public DirectionEight signFacing(BlockPos pos) {
        IBlockState state = source.getBlockState(pos);
        return state.getBlock() instanceof AbstractBlockSign ? state.getValue(FACING) : null;
      }

      @Override
      public boolean isPostSupport(BlockPos pos) {
        IBlockState state = source.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof AbstractBlockSign) {
          // a sign below is support only while it keeps its post here: the stack walk decides
          return false;
        }
        if (block instanceof BlockSlab || block instanceof AbstractBlockTrafficPole
            || block instanceof ICsmPostPassesThrough
            // the ground, or anything else with a solid top a post can stand on (#399)
            || state.getBlockFaceShape(source, pos, EnumFacing.UP) == BlockFaceShape.SOLID) {
          return true;
        }
        // or a smaller block with something under the post: a bollard, a pole's cap
        return state.getBlockFaceShape(source, pos, EnumFacing.UP) == BlockFaceShape.CENTER_BIG;
      }
    };
  }

  /**
   * Whether the sign at {@code pos} stands on something that carries its post: the ground, a slab,
   * a traffic pole, a guardrail the post passes down through, or a sign that keeps its own post in
   * this column.
   *
   * <p>A sign below used to count as support whatever it was doing, and that broke a stacked
   * back-to-back assembly (#394). Hang two signs on the back of a posted pair and the lower one,
   * with nothing under it, correctly moves its plate behind the partner's post -- dropping its own
   * post as it goes -- but the upper one stood "on" that lower sign, counted as supported, and
   * stayed where it was: its plate a whole block behind the assembly, on a stub of post standing
   * on nothing. A sign below that has itself gone back to back has left this column, so it carries
   * nothing; asking it how it is drawn walks the stack down, which is what makes every sign of the
   * hung column move and every sign of the posted one stay.
   *
   * @since 2026.9.17
   */
  private static boolean hasSupportBelow(SignStackView view, BlockPos pos,
      Map<BlockPos, Boolean> memo, int depth) {
    BlockPos below = pos.down();
    if (view.isPostSupport(below)) {
      return true;
    }
    if (view.signFacing(below) == null) {
      return false;
    }
    if (depth >= MAX_STACK_DEPTH) {
      return true;
    }
    return !isBackToBack(view, below, memo, depth + 1);
  }

  /**
   * The back-to-back rule for the sign at {@code pos}, read off {@code view}: whether it has a
   * partner facing the other way in the block behind and is the one of the pair that moves (see
   * {@link #shouldBackToBack}), where support below follows the stack down as
   * {@link #hasSupportBelow} describes.
   *
   * @param view the blocks around the sign
   * @param pos  the sign's position
   *
   * @return {@code true} if the sign should render in back-to-back mode
   *
   * @since 2026.12
   */
  static boolean isBackToBack(SignStackView view, BlockPos pos) {
    return isBackToBack(view, pos, null, 0);
  }

  private static boolean isBackToBack(SignStackView view, BlockPos pos,
      @Nullable Map<BlockPos, Boolean> memo, int depth) {
    DirectionEight facing = view.signFacing(pos);
    if (facing == null || facing.isDiagonal()) {
      return false;
    }
    DirectionEight opposite = facing.getOpposite();
    BlockPos behind = pos.add(opposite.getOffsetX(), 0, opposite.getOffsetZ());
    if (view.signFacing(behind) != opposite) {
      return false;
    }
    // Only a pair pays for the walk down the stack, and only a pair allocates. The two columns are
    // asked about the same blocks again and again on the way down, so the answers are kept.
    if (memo == null) {
      memo = new HashMap<>();
    }
    Boolean known = memo.get(pos);
    if (known != null) {
      return known;
    }
    boolean result = shouldBackToBack(facing, true, hasSupportBelow(view, pos, memo, depth),
        hasSupportBelow(view, behind, memo, depth));
    memo.put(pos, result);
    return result;
  }

  /**
   * Of a facing-opposite pair with nothing under either of them, the one that moves.
   *
   * <p>The back-to-back model puts a sign's plate a block behind itself, on the far side of the
   * partner's post, which is only right when exactly ONE of the pair moves. Support below is
   * normally what decides that -- the one standing on its own post keeps its place -- but a pair
   * hung in the air, on span wire or on a mast, has support under neither, and both used to
   * qualify. They then swapped blocks: each ended up behind the other, art pointing inward,
   * blank backs to the world and a block and a half of daylight between them.
   *
   * <p>So the pair needs a tie-break, and it has to be one both blocks compute identically no
   * matter which of them is asked first, since each is rendered from its own
   * {@code getActualState} with no knowledge of what the other decided. Facing is the only thing
   * about the pair that is symmetric and fixed: their facings are always opposite, so exactly one
   * of them is north or west. That one moves. Nothing here reads a shift a neighbour has stored --
   * a sign below is asked afresh how it is drawn -- so there is no order to get wrong and no state
   * to go stale.
   *
   * @param facing the facing of the sign being asked about
   *
   * @return {@code true} if this is the sign of the pair that moves
   *
   * @since 2026.9.17
   */
  static boolean isDesignatedShifter(DirectionEight facing) {
    return facing == DirectionEight.N || facing == DirectionEight.W;
  }

  /**
   * The back-to-back rule as a pure function of what the world says, so it can be reasoned about
   * and tested without one.
   *
   * @param facing           this sign's facing
   * @param hasPartnerBehind whether the block behind holds a sign facing the opposite way
   * @param supportedHere    whether this sign has support below
   * @param supportedBehind  whether the partner has support below
   *
   * @return {@code true} if this sign should render in back-to-back mode
   *
   * @since 2026.9.17
   */
  static boolean shouldBackToBack(DirectionEight facing, boolean hasPartnerBehind,
      boolean supportedHere, boolean supportedBehind) {
    if (facing == null || facing.isDiagonal() || !hasPartnerBehind || supportedHere) {
      return false;
    }
    // The partner stands on something: it keeps its place and this one goes behind it. Neither
    // does: the tie-break picks one, so the pair still produces exactly one shifted sign.
    return supportedBehind || isDesignatedShifter(facing);
  }

  /**
   * Determines the shift mode for this sign. Back-to-back is detected when the block directly
   * behind this sign (opposite its facing direction) contains another {@link AbstractBlockSign}
   * facing the opposite direction, and this sign is the one of the pair that moves: the
   * unsupported one when only one of them is unsupported, and otherwise the one
   * {@link #isDesignatedShifter} picks. Signs with support below never shift; a sign below counts
   * as support only while it keeps its own post in this column (see {@link #hasSupportBelow}).
   *
   * <p>Back-to-back takes priority over signal-arm setback.
   *
   * @param source the block access
   * @param pos    the position of this sign
   *
   * @return {@code true} if this sign should render in back-to-back mode
   */
  public boolean getShouldBackToBack(IBlockAccess source, BlockPos pos) {
    return isBackToBack(viewOf(source), pos);
  }

  /**
   * Whether an overhead sign truss is directly behind this sign, a span a sign can hang from.
   * Square-on facings only: a diagonal sign has no truss face to sit against.
   *
   * @param source the block access
   * @param pos    the position of this sign
   *
   * @return {@code true} if the sign hangs on a truss behind it
   *
   * @since 2026.10
   */
  public static boolean getBlockIsInFrontOfSignTruss(IBlockAccess source, BlockPos pos) {
    IBlockState state = source.getBlockState(pos);
    if (!(state.getBlock() instanceof AbstractBlockSign)) {
      return false;
    }
    DirectionEight facing = state.getValue(FACING);
    if (facing.isDiagonal()) {
      return false;
    }
    DirectionEight back = facing.getOpposite();
    IBlockState behind = source.getBlockState(pos.add(back.getOffsetX(), 0, back.getOffsetZ()));
    return behind.getBlock() instanceof ISignTruss
        && ((ISignTruss) behind.getBlock()).getSignTrussTop(behind) >= 0;
  }

  public boolean getShouldSetback(IBlockAccess source, BlockPos pos) {
    // A sign hung from a span wire sets back for the same reason it does in front of a signal
    // arm: it has to sit in line with the hardware beside it rather than centred in its block.
    // Setback was built for wall and pole mounting rather than for this, but the shift it
    // produces is exactly the one a span needs -- one step backwards, into line with the wire
    // and the signal housings -- so it is reused rather than duplicated. A sign is a plain block
    // model and cannot take the sub-block offset a signal head does, which is what makes this
    // the only lever available.
    if (SpanWireHangOffset.hangsFromSpan(source, pos)) {
      return true;
    }

    if (getBlockIsInFrontOfSignalArm(source, pos)) {
      return true;
    }

    // Hung on an overhead sign truss: set back so the sign's post is against the truss, where it
    // reads as the hanger (the low-profile truss draws clips from its chords out to it).
    if (getBlockIsInFrontOfSignTruss(source, pos)) {
      return true;
    }

    if (source.getBlockState(pos.up()).getBlock() instanceof AbstractBlockSign) {
      if (getBlockIsInFrontOfSignalArm(source, pos.up())) {
        return true;
      }
    }

    if (source.getBlockState(pos.down()).getBlock() instanceof AbstractBlockSign) {
      if (getBlockIsInFrontOfSignalArm(source, pos.down())) {
        return true;
      }
    }

    return false;
  }


  /**
   * Creates a new {@link BlockStateContainer} for the block with the required property for
   * rotation.
   *
   * @return a new {@link BlockStateContainer} for the block
   *
   * @see Block#createBlockState()
   * @since 1.0
   */
  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, DOWNWARD, SHIFT);
  }

  /*
   * The shift is worked out from the neighbours on every call, and deliberately not cached.
   *
   * There used to be a per-position cache in front of getShouldSetback, dropped on a neighbour
   * change at the sign. It could not be kept honest. A hand placement is predicted on the
   * client, which rebuilds the render section from the cached answer before the server's clear
   * has landed, and the server's block change packet then carries a state identical to the
   * prediction, which the chunk code drops without re-rendering -- so a pole placed behind a
   * sign left the sign drawn a block forward of it until something else rebuilt the section.
   * A span mount can also sit up to three blocks above its sign, out of reach of any neighbour
   * notification at all. Both were fixed for good by removing the cache: the client's first
   * rebuild after a prediction already sees the placed block, so an uncached answer is right the
   * first time. What it costs is one to three block lookups for the signal arm check and a few
   * tile entity lookups for the span check, beside the four block lookups the back-to-back
   * check has always made uncached.
   */

  @Override
  @SuppressWarnings("deprecation")
  public @NotNull IBlockState getActualState(IBlockState state,
      @NotNull
      IBlockAccess worldIn,
      @NotNull
      BlockPos pos) {
    SignShift shift;
    if (getShouldBackToBack(worldIn, pos)) {
      shift = SignShift.BACKTOBACK;
    } else if (getShouldSetback(worldIn, pos)) {
      shift = SignShift.SETBACK;
    } else {
      shift = SignShift.NONE;
    }
    // The post reaches down onto a slab, and through a guardrail to the ground beneath it.
    boolean downward = shift != SignShift.BACKTOBACK && (getBlockBelowIsSlab(worldIn, pos)
        || getBlockBelowPassesPostThrough(worldIn, pos));
    return state.withProperty(DOWNWARD, downward).withProperty(SHIFT, shift);
  }
}

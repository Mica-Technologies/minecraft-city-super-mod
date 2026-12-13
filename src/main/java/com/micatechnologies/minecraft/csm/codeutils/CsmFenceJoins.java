package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The one rule every CSM fence and railing joins its neighbours by (#400).
 *
 * <p>A fence runs a panel to the side of a neighbour that is:</p>
 * <ul>
 *   <li>a CSM fence ({@link ICsmFence}) that accepts it -- all of them, whatever their family or
 *   material, apart from the few that only join their own (the barbed-wire tops);</li>
 *   <li>any fence ({@link BlockFence}: vanilla's, CSM's, another mod's) or wall
 *   ({@link BlockWall}), whatever its material -- vanilla only joins fences of the same material,
 *   which left a CSM metal fence standing apart from a CSM brick one;</li>
 *   <li>a fence gate, on the side its posts are (the side vanilla's fences join);</li>
 *   <li>a pane: vanilla's glass panes and iron bars, CSM's glazing panes and windows
 *   ({@link ICsmJoinsFences}), which frame their end against the fence in turn (#428);</li>
 *   <li>a block whose face there is shaped like a fence or wall post ({@code MIDDLE_POLE},
 *   {@code MIDDLE_POLE_THICK}): another mod's fences and walls;</li>
 *   <li>a solid face, except the blocks vanilla's fences do not join either (glass, leaves,
 *   pumpkins, pistons and so on).</li>
 * </ul>
 *
 * <p>The other way round, a CSM fence that is not a {@link BlockFence} answers Forge's
 * {@code canBeConnectedTo} through {@link #canBeConnectedTo}, so a vanilla fence or wall beside it
 * joins it too.</p>
 *
 * <p>A fence that stacks (a stack group) also steps (#428): where a run of it steps up a block,
 * {@link #stepsUp} makes the lower run's top course a step post rising to meet the upper run, and
 * {@link #stepsDown} has the upper run run its panel across to it. {@link #joins} is untouched by
 * this, so nothing else ever joins diagonally.</p>
 *
 * @since 2026.12
 */
public final class CsmFenceJoins {

  private CsmFenceJoins() {
  }

  /**
   * What a neighbour is, as far as joining a fence to it goes.
   *
   * @since 2026.12
   */
  public enum Neighbour {
    /** A CSM fence that accepts the join. */
    CSM_FENCE,
    /** A CSM fence that refuses it (it joins only its own kind). */
    CSM_FENCE_REFUSING,
    /** A {@link BlockFence} that is not a CSM fence: vanilla's, another mod's. */
    FENCE,
    /** A {@link BlockWall}. */
    WALL,
    /** A fence gate's side with its post on it. */
    GATE_POST,
    /** A fence gate's side that is the opening (its front or back). */
    GATE_OPENING,
    /** A face shaped like a fence or wall post. */
    POST_SHAPED,
    /**
     * A glass pane or iron bars ({@code BlockPane}), or a CSM glazing pane or window
     * ({@link ICsmJoinsFences}): fences, hedges and panes join each other (#428).
     */
    PANE,
    /** A solid face. */
    SOLID,
    /** A solid face of a block vanilla fences do not join: glass, leaves, a pumpkin... */
    SOLID_EXCLUDED,
    /** Something else that says, through Forge, that fences connect to it. */
    OPTED_IN,
    /** Anything else: air, a plant, a torch, a slab's edge. */
    OTHER
  }

  /**
   * Whether a fence joins a neighbour of this kind. Pure: the table the rule is.
   *
   * @param neighbour what the neighbour is
   *
   * @return whether the fence runs a panel to it
   *
   * @since 2026.12
   */
  public static boolean joins(Neighbour neighbour) {
    switch (neighbour) {
      case CSM_FENCE:
      case FENCE:
      case WALL:
      case GATE_POST:
      case POST_SHAPED:
      case PANE:
      case SOLID:
      case OPTED_IN:
        return true;
      default:
        return false;
    }
  }

  /**
   * What the block at {@code at} is to a fence on its {@code face} side.
   *
   * @param world the world
   * @param at    the neighbour's position
   * @param face  the neighbour's face toward the fence
   *
   * @return its kind
   *
   * @since 2026.12
   */
  public static Neighbour classify(IBlockAccess world, BlockPos at, EnumFacing face) {
    IBlockState other = world.getBlockState(at);
    Block block = other.getBlock();
    if (block instanceof ICsmFence) {
      return ((ICsmFence) block).acceptsFenceJoin(world, at, other, face) ? Neighbour.CSM_FENCE
          : Neighbour.CSM_FENCE_REFUSING;
    }
    if (block instanceof BlockFence) {
      return Neighbour.FENCE;
    }
    if (block instanceof BlockWall) {
      return Neighbour.WALL;
    }
    if (isPaneLike(block)) {
      return Neighbour.PANE;
    }
    BlockFaceShape shape = other.getBlockFaceShape(world, at, face);
    if (block instanceof BlockFenceGate) {
      return shape == BlockFaceShape.MIDDLE_POLE ? Neighbour.GATE_POST : Neighbour.GATE_OPENING;
    }
    if (shape == BlockFaceShape.MIDDLE_POLE || shape == BlockFaceShape.MIDDLE_POLE_THICK) {
      return Neighbour.POST_SHAPED;
    }
    if (shape == BlockFaceShape.SOLID) {
      return Excluded.excluded(block) ? Neighbour.SOLID_EXCLUDED : Neighbour.SOLID;
    }
    return block.canBeConnectedTo(world, at, face) ? Neighbour.OPTED_IN : Neighbour.OTHER;
  }

  /**
   * Whether the fence at {@code pos} runs a panel to its {@code side}.
   *
   * @param world the world
   * @param pos   the fence's position
   * @param side  the side
   *
   * @return whether it joins what is there
   *
   * @since 2026.12
   */
  public static boolean joins(IBlockAccess world, BlockPos pos, EnumFacing side) {
    return joinsAt(world, pos.offset(side), side.getOpposite());
  }

  /**
   * Whether a fence joins the block at {@code at}, on that block's {@code face}: the shape of
   * vanilla's {@code BlockFence.canConnectTo}.
   *
   * @param world the world
   * @param at    the neighbour's position
   * @param face  the neighbour's face toward the fence
   *
   * @return whether the fence runs a panel to it
   *
   * @since 2026.12
   */
  public static boolean joinsAt(IBlockAccess world, BlockPos at, EnumFacing face) {
    return joins(classify(world, at, face));
  }

  /**
   * Whether a block is one a fence beside it might be: a fence, wall or gate, CSM's or not.
   *
   * @param block a block
   *
   * @return whether it is fence-like
   *
   * @since 2026.12
   */
  public static boolean isFenceLike(@Nullable Block block) {
    return block instanceof ICsmFence || block instanceof BlockFence || block instanceof BlockWall
        || block instanceof BlockFenceGate;
  }

  /**
   * Whether a block is a pane a fence joins (#428): vanilla's glass panes and iron bars, and
   * CSM's glazing panes and windows.
   *
   * @param block a block
   *
   * @return whether it is pane-like
   *
   * @since 2026.12
   */
  public static boolean isPaneLike(@Nullable Block block) {
    return block instanceof BlockPane || block instanceof ICsmJoinsFences;
  }

  /**
   * Forge's {@code canBeConnectedTo} for a CSM fence that is not a {@link BlockFence}: true when
   * the block asking, on {@code facing}, is a fence or wall and this fence accepts it, so vanilla
   * fences and walls join CSM's.
   *
   * @param self   the CSM fence
   * @param world  the world
   * @param pos    the CSM fence's position
   * @param facing the side the block asking is on
   *
   * @return whether the block asking should join
   *
   * @since 2026.12
   */
  public static boolean canBeConnectedTo(ICsmFence self, IBlockAccess world, BlockPos pos,
      EnumFacing facing) {
    Block asking = world.getBlockState(pos.offset(facing)).getBlock();
    return (isFenceLike(asking) || isPaneLike(asking)) && self.acceptsFenceJoin(world, pos, world.getBlockState(pos),
        facing);
  }

  /**
   * Whether the block at {@code pos} stacks with {@code group}: a CSM fence of that group.
   *
   * @param world the world
   * @param pos   the position above or below
   * @param group a stack group, or null
   *
   * @return whether it is the same fence going on
   *
   * @since 2026.12
   */
  public static boolean stacksWith(IBlockAccess world, BlockPos pos, @Nullable String group) {
    if (group == null) {
      return false;
    }
    Block block = world.getBlockState(pos).getBlock();
    return block instanceof ICsmFence && group.equals(((ICsmFence) block).getFenceStackGroup());
  }

  /**
   * Whether a stacking fence run steps up one block on one side (#428). Pure: the rule the world
   * versions below apply.
   *
   * <p>The lower fence is the top course of its run, the cell above it (the step cell) is not the
   * same fence going on, and the upper fence stands diagonally above, beside the step cell, without
   * already joining it. Then the lower fence's post rises a block as the step post, with a half
   * panel up to it on that side, and the upper fence runs its panel across to the step post. A step
   * cell holding air, a plant, or a barbed-wire top (which refuses fence joins) is free; one holding
   * a solid block, a wall or another fence is joined by the upper fence instead, and stays as it
   * was.</p>
   *
   * @param lowerInGroup    the lower block is a fence of the group
   * @param cellInGroup     the step cell, above the lower fence, is a fence of the group
   * @param upperInGroup    the block beside the step cell is a fence of the group
   * @param upperJoinsCell  that upper fence joins whatever is in the step cell
   *
   * @return whether the run steps there
   *
   * @since 2026.12
   */
  public static boolean steps(boolean lowerInGroup, boolean cellInGroup, boolean upperInGroup,
      boolean upperJoinsCell) {
    return lowerInGroup && !cellInGroup && upperInGroup && !upperJoinsCell;
  }

  /**
   * Whether the fence at {@code pos} is a step post on its {@code side}: it is the top course of a
   * run of {@code group}, and the same fence stands one block up on that side, so the post rises a
   * block to meet it (#428). Looks no further than one block from {@code pos}, diagonals included,
   * so a change that alters the answer always re-renders the fence.
   *
   * @param world the world
   * @param pos   the lower fence's position
   * @param side  the side the run steps up toward
   * @param group the lower fence's stack group, or null (a fence that does not stack never steps)
   *
   * @return whether the post rises there
   *
   * @since 2026.12
   */
  public static boolean stepsUp(IBlockAccess world, BlockPos pos, EnumFacing side,
      @Nullable String group) {
    if (group == null) {
      return false;
    }
    BlockPos cell = pos.up();
    BlockPos upper = cell.offset(side);
    boolean upperInGroup = stacksWith(world, upper, group);
    return steps(stacksWith(world, pos, group), stacksWith(world, cell, group), upperInGroup,
        upperInGroup && joins(world, upper, side.getOpposite()));
  }

  /**
   * Whether the fence at {@code pos} meets a step post one block down on its {@code side}: the
   * other end of {@link #stepsUp}, asked of the upper fence, which then runs its panel across to
   * the step post as if it joined it.
   *
   * @param world the world
   * @param pos   the upper fence's position
   * @param side  the side the run steps down toward
   * @param group the upper fence's stack group, or null
   *
   * @return whether a step post is there
   *
   * @since 2026.12
   */
  public static boolean stepsDown(IBlockAccess world, BlockPos pos, EnumFacing side,
      @Nullable String group) {
    return stacksWith(world, pos, group)
        && stepsUp(world, pos.offset(side).down(), side.getOpposite(), group);
  }

  /**
   * Whether the fence of {@code group} at {@code pos} carries a panel on its {@code side}: it joins
   * what is there, or meets a step post down there ({@link #stepsDown}).
   *
   * @param world the world
   * @param pos   the fence's position
   * @param side  the side
   * @param group its stack group, or null
   *
   * @return whether a panel runs out that side
   *
   * @since 2026.12
   */
  public static boolean panelOn(IBlockAccess world, BlockPos pos, EnumFacing side,
      @Nullable String group) {
    return joins(world, pos, side) || stepsDown(world, pos, side, group);
  }

  /**
   * Reaches vanilla's list of blocks fences do not join, which is protected on {@link BlockFence}.
   * Never constructed.
   */
  private static final class Excluded extends BlockFence {

    private Excluded() {
      super(Material.WOOD, Material.WOOD.getMaterialMapColor());
    }

    static boolean excluded(Block block) {
      return isExcepBlockForAttachWithPiston(block);
    }
  }
}

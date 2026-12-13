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

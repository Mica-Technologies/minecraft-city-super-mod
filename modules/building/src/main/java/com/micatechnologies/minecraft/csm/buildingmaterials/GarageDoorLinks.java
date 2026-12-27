package com.micatechnologies.minecraft.csm.buildingmaterials;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * Linking a wall control to a garage door: sneak-click the control, then within thirty seconds
 * sneak-click any block of the door, or its opener.
 *
 * <p>The control a player is linking is remembered per player, and separately on each side: the
 * client needs to know too, so that the second sneak-click is taken by the door rather than going
 * on to place whatever the player is holding against it. The two sides are kept apart because a
 * singleplayer game runs both in one process, and one side finishing the link must not take it
 * away from the other before it has seen the click. Nothing here is saved.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public final class GarageDoorLinks {

  /** How long a started link waits for its door, in ticks. */
  private static final long WAIT_TICKS = 600L;

  private static final Map<UUID, Pending> CLIENT = new HashMap<>();
  private static final Map<UUID, Pending> SERVER = new HashMap<>();

  private GarageDoorLinks() {
  }

  private static final class Pending {

    final int dimension;
    final BlockPos control;
    final long started;

    Pending(int dimension, BlockPos control, long started) {
      this.dimension = dimension;
      this.control = control;
      this.started = started;
    }
  }

  private static Map<UUID, Pending> side(World world) {
    return world.isRemote ? CLIENT : SERVER;
  }

  /**
   * The player sneak-clicked a control: remember it.
   *
   * @param player  the player
   * @param world   the world
   * @param control the control
   *
   * @since 1.0
   */
  static synchronized void start(EntityPlayer player, World world, BlockPos control) {
    side(world).put(player.getUniqueID(), new Pending(world.provider.getDimension(),
        control.toImmutable(), world.getTotalWorldTime()));
    if (!world.isRemote) {
      player.sendStatusMessage(new TextComponentTranslation("gui.csm.garage.link_start"), true);
    }
  }

  /**
   * The player sneak-clicked a door or an opener: finish the link they started, if they started
   * one. A door locked by another player's keypad is refused: a control opens a door past its lock,
   * so linking one would be a way round the code. An operator may link to any door.
   *
   * @param player the player
   * @param world  the world
   * @param target the door or opener
   *
   * @return whether a link was waiting, and so whether the click was taken
   *
   * @since 1.0
   */
  static synchronized boolean finish(EntityPlayer player, World world, BlockPos target) {
    Pending p = side(world).remove(player.getUniqueID());
    if (p == null || p.dimension != world.provider.getDimension()
        || world.getTotalWorldTime() - p.started > WAIT_TICKS) {
      return false;
    }
    if (!world.isRemote) {
      TileEntity te = world.getTileEntity(p.control);
      if (te instanceof TileEntityGarageDoorControl) {
        if (!mayLink(player, world, target)) {
          player.sendStatusMessage(new TextComponentTranslation("gui.csm.garage.link_not_owner"),
              true);
          return true;
        }
        ((TileEntityGarageDoorControl) te).setTarget(target);
        player.sendStatusMessage(new TextComponentTranslation("gui.csm.garage.link_done"), true);
      }
    }
    return true;
  }

  private static boolean mayLink(EntityPlayer player, World world, BlockPos target) {
    if (player.canUseCommand(2, "")) {
      return true;
    }
    for (BlockPos leaf : leaves(world, target)) {
      // The first test clears a lock whose keypad has gone, which must not keep anyone out.
      if (DoorLocks.holds(world, leaf)
          && DoorLocks.get(world).isAnothers(leaf, player.getUniqueID())) {
        return false;
      }
    }
    return true;
  }

  /** The leaves a control linked to {@code target} would open, where each one's lock is kept. */
  private static List<BlockPos> leaves(World world, BlockPos target) {
    IBlockState state = world.getBlockState(target);
    if (state.getBlock() instanceof BlockBuildingDoor) {
      return ((BlockBuildingDoor) state.getBlock()).leaves(world, target);
    }
    if (state.getBlock() instanceof BlockCathedralDoor) {
      List<BlockPos> out = new ArrayList<>(2);
      out.add(target);
      BlockPos other = ((BlockCathedralDoor) state.getBlock()).partnerMaster(world, target, state);
      if (other != null) {
        out.add(other);
      }
      return out;
    }
    return Collections.singletonList(target);
  }
}

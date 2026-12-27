package com.micatechnologies.minecraft.csm.codeutils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

/**
 * Places many blocks for a player outside an item use (from a packet, say), and lets claim mods
 * refuse them.
 *
 * <p>Forge asks claim mods about blocks an item places, with a place event. Blocks a packet
 * handler sets raise no event, so without this a multi-block built from a screen could be built
 * into land the player may not build on.</p>
 *
 * @since 2026.12
 */
public final class CsmBlockPlacing {

  private CsmBlockPlacing() {
  }

  /**
   * Places {@code blocks} as one placement by {@code player}. If the placement is refused, every
   * position is put back as it was.
   *
   * <p>This does not check spawn protection ({@code World.isBlockModifiable}), whether the
   * positions are free or whether their chunks are loaded; the caller does that first.</p>
   *
   * @param world  the server world
   * @param player who is building, or {@code null} for no one, which nothing can refuse
   * @param blocks the state to place at each position
   *
   * @return {@code true} if the blocks are placed, {@code false} if a claim mod refused them
   */
  public static boolean place(World world, @Nullable EntityPlayer player,
      Map<BlockPos, IBlockState> blocks) {
    if (blocks.isEmpty()) {
      return true;
    }
    if (player == null || world.captureBlockSnapshots) {
      // While an item is being used, Forge records every block set and asks about them itself.
      for (Map.Entry<BlockPos, IBlockState> e : blocks.entrySet()) {
        world.setBlockState(e.getKey(), e.getValue(), 3);
      }
      return true;
    }
    List<BlockSnapshot> before = new ArrayList<>(blocks.size());
    for (Map.Entry<BlockPos, IBlockState> e : blocks.entrySet()) {
      before.add(BlockSnapshot.getBlockSnapshot(world, e.getKey(), 3));
      // The neighbours are told once the placement is accepted.
      world.setBlockState(e.getKey(), e.getValue(), 2);
    }
    if (ForgeEventFactory.onPlayerMultiBlockPlace(player, before, EnumFacing.UP,
        EnumHand.MAIN_HAND).isCanceled()) {
      world.restoringBlockSnapshots = true;
      try {
        for (int i = before.size() - 1; i >= 0; i--) {
          before.get(i).restore(true, false);
        }
      } finally {
        world.restoringBlockSnapshots = false;
      }
      return false;
    }
    for (BlockSnapshot snapshot : before) {
      world.notifyNeighborsRespectDebug(snapshot.getPos(), snapshot.getReplacedBlock().getBlock(),
          true);
    }
    return true;
  }
}

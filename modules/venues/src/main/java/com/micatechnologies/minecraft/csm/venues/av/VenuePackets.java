package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import com.micatechnologies.minecraft.csm.venues.BlockVenue;
import com.micatechnologies.minecraft.csm.venues.BlockVenueUnit;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * What the venues module's packet handlers share: the check that a player may edit a board.
 *
 * <p>A unit's screen is opened from any of its cells but names its master, which on a
 * centre-hung scoreboard may be eleven blocks from the cell clicked. So a unit is in reach when
 * the nearest point of its outline is within the standard 8 blocks of the player's eyes, and
 * anything else when its own block is. Either way the player must be allowed to build there
 * ({@link CsmPacketUtils#mayEdit}'s rules), and the chunk must already be loaded: a packet never
 * loads one.</p>
 *
 * @since 2026.10
 */
public final class VenuePackets {

  private static final double REACH_SQ = 8.0 * 8.0;

  private VenuePackets() {
  }

  /**
   * Whether a player may edit the block at {@code pos} by packet.
   *
   * @param player the sender
   * @param pos    the block (a unit's master)
   *
   * @return true if the handler may go on
   */
  public static boolean canReach(EntityPlayerMP player, BlockPos pos) {
    if (player == null || pos == null || player.world == null
        || !player.world.isBlockLoaded(pos)) {
      return false;
    }
    World world = player.world;
    IBlockState s = world.getBlockState(pos);
    if (!(s.getBlock() instanceof BlockVenueUnit)) {
      return CsmPacketUtils.mayEdit(player, pos);
    }
    if (player.isSpectator() || !player.capabilities.allowEdit
        || !world.isBlockModifiable(player, pos)) {
      return false;
    }
    AxisAlignedBB box = ((BlockVenueUnit) s.getBlock()).worldOutline(pos,
        s.getValue(BlockVenue.FACING));
    Vec3d eye = player.getPositionEyes(1.0F);
    double x = Math.max(box.minX, Math.min(box.maxX, eye.x));
    double y = Math.max(box.minY, Math.min(box.maxY, eye.y));
    double z = Math.max(box.minZ, Math.min(box.maxZ, eye.z));
    return eye.squareDistanceTo(x, y, z) <= REACH_SQ;
  }
}

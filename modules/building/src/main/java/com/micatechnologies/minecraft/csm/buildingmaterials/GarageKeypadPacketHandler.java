package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a {@link GarageKeypadPacket} on the server.
 *
 * <p>The conventions every CSM packet follows (see "Network safety" in
 * {@code assets/docs/PERFORMANCE_AND_SECURITY.md}): the work is scheduled onto the server thread,
 * its first check is that the player can reach the keypad, and the block there must really be a
 * keypad. Setting a code also needs the player to be allowed to build there; entering one is for
 * any visitor. The code is checked, and the owner for setting one, by the tile entity, which also
 * counts wrong tries; nothing the client says about who owns the keypad is believed.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class GarageKeypadPacketHandler
    extends CsmBlockPacketHandler<GarageKeypadPacket, TileEntityGarageDoorControl> {

  public GarageKeypadPacketHandler() {
    super(TileEntityGarageDoorControl.class);
  }

  @Override
  protected boolean mayApply(EntityPlayerMP player, GarageKeypadPacket message) {
    return CsmPacketUtils.canPlayerReach(player, message.getPos());
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityGarageDoorControl keypad,
      GarageKeypadPacket message) {
    IBlockState state = player.world.getBlockState(message.getPos());
    String entry = message.getEntry();
    if (!(state.getBlock() instanceof BlockGarageDoorControl)
        || ((BlockGarageDoorControl) state.getBlock()).kind()
        != BlockGarageDoorControl.Kind.KEYPAD || entry == null) {
      return;
    }
    if (message.getAction() == GarageKeypadPacket.SET) {
      if (CsmPacketUtils.mayEdit(player, message.getPos())) {
        keypad.setCode(player, entry);
      }
    } else {
      keypad.enter(player, entry);
    }
  }
}

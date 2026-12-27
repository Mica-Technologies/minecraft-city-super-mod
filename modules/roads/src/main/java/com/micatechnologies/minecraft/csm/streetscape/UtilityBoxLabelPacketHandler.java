package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a utility box's ID number on the server, if the player can reach the box.
 *
 * @version 1.0
 */
public class UtilityBoxLabelPacketHandler
    extends CsmBlockPacketHandler<UtilityBoxLabelPacket, TileEntityUtilityBoxLabel> {

  public UtilityBoxLabelPacketHandler() {
    super(TileEntityUtilityBoxLabel.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityUtilityBoxLabel label,
      UtilityBoxLabelPacket message) {
    label.setLines(message.getLine1(), message.getLine2());
    Block block = player.world.getBlockState(message.getPos()).getBlock();
    if (message.getPhone() != null && block instanceof BlockUtilityBoxLabelled
        && ((BlockUtilityBoxLabelled) block).getSpec().getPhone() != null) {
      label.setPhone(message.getPhone());
    }
    label.markDirtySync(player.world, message.getPos(), true);
  }
}

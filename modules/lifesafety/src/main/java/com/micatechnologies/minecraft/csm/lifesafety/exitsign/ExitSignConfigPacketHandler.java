package com.micatechnologies.minecraft.csm.lifesafety.exitsign;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies an {@link ExitSignConfigPacket} on the server, from a player in reach of the sign who may
 * build there: no operator is needed, but a visitor in adventure mode cannot. A setup with an
 * out-of-range option is dropped; one with a value the sign does not offer is clamped to it.
 *
 * @since 2026.9
 */
public class ExitSignConfigPacketHandler extends
    CsmBlockPacketHandler<ExitSignConfigPacket, TileEntityExitSign> {

  public ExitSignConfigPacketHandler() {
    super(TileEntityExitSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityExitSign sign,
      ExitSignConfigPacket message) {
    Block block = player.world.getBlockState(message.getPos()).getBlock();
    ExitSignConfig config = ExitSignConfig.unpack(message.getPackedConfig());
    if (block instanceof AbstractBlockExitSign && config != null) {
      sign.setConfig(((AbstractBlockExitSign) block).getSpec().clamp(config));
    }
  }
}

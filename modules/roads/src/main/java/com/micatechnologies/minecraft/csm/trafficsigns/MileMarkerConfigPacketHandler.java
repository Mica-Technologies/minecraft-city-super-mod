package com.micatechnologies.minecraft.csm.trafficsigns;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignShieldType;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link MileMarkerConfigPacket}: checks the player may edit
 * here, then hands every value to the tile entity, which clamps each to the plate the block is --
 * so a crafted packet can only ever produce a legend the plate has room for.
 *
 * @since 2026.9
 */
public class MileMarkerConfigPacketHandler
    extends CsmBlockPacketHandler<MileMarkerConfigPacket, TileEntityMileMarkerSign> {

  public MileMarkerConfigPacketHandler() {
    super(TileEntityMileMarkerSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityMileMarkerSign sign,
      MileMarkerConfigPacket packet) {
    Block block = player.world.getBlockState(packet.getPos()).getBlock();
    if (!(block instanceof BlockMileMarkerSign)) {
      return;
    }
    sign.configure(((BlockMileMarkerSign) block).getLayout(),
        packet.getMile(), packet.getTenth(),
        GuideSignShieldType.fromOrdinal(packet.getShieldOrdinal()), packet.getRoute(),
        packet.getDirection());
  }
}

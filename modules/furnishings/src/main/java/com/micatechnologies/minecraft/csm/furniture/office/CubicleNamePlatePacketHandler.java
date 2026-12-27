package com.micatechnologies.minecraft.csm.furniture.office;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;

/**
 * Applies a cubicle name plate's words on the server, if the player can reach the panel and may
 * change blocks there (not in adventure mode, not inside spawn protection). Only as many lines as
 * the panel's plate carries are kept.
 *
 * @since 2026.10
 */
public class CubicleNamePlatePacketHandler
    extends CsmBlockPacketHandler<CubicleNamePlatePacket, TileEntityCubicleNamePlate> {

  public CubicleNamePlatePacketHandler() {
    super(TileEntityCubicleNamePlate.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityCubicleNamePlate plate,
      CubicleNamePlatePacket message) {
    World world = player.world;
    Block block = world.getBlockState(message.getPos()).getBlock();
    if (!(block instanceof BlockCubiclePanelNamed)) {
      return;
    }
    int count = ((BlockCubiclePanelNamed) block).getStyle().getLineCount();
    String[] lines = message.getLines();
    for (int i = 0; i < TileEntityCubicleNamePlate.MAX_LINES; i++) {
      plate.setLine(i, i < count && i < lines.length ? lines[i] : "");
    }
    plate.markDirtySync(world, message.getPos(), true);
  }
}

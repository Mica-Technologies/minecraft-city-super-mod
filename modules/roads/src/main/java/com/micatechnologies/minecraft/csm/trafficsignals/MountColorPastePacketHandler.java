package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.trafficaccessories.spanwire.TileEntitySignalClusterHanger;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Server-side handler for {@link MountColorPastePacket}: paints a signal cluster hanger, or a
 * signal head's mount, in the pasted colour, and says so on the action bar.
 */
public class MountColorPastePacketHandler
    extends CsmBlockPacketHandler<MountColorPastePacket, TileEntity> {

  public MountColorPastePacketHandler() {
    super(TileEntity.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntity te,
      MountColorPastePacket packet) {
    TrafficSignalBodyColor color = TrafficSignalBodyColor.fromNBT(packet.getColor());
    final String key;
    if (te instanceof TileEntitySignalClusterHanger) {
      ((TileEntitySignalClusterHanger) te).setColor(color);
      key = "csm.signalappearance.pasted_hanger";
    } else if (te instanceof TileEntityTrafficSignalHead) {
      ((TileEntityTrafficSignalHead) te).setMountColor(color);
      key = "csm.signalappearance.pasted_mount";
    } else {
      return;
    }
    player.sendStatusMessage(new TextComponentTranslation(key, color.getFriendlyName()), true);
  }
}

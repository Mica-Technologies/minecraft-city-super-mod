package com.micatechnologies.minecraft.csm.trafficaccessories.spanwire;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Applies a mount configuration change on the server.
 *
 * <p>Reach-checked and bounds-checked like every other config packet in the mod: the position and
 * the action both arrive from a client and neither can be trusted.
 */
public class SpanWireMountConfigPacketHandler
    extends CsmBlockPacketHandler<SpanWireMountConfigPacket, TileEntitySpanWireHanger> {

  public SpanWireMountConfigPacketHandler() {
    super(TileEntitySpanWireHanger.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntitySpanWireHanger hanger,
      SpanWireMountConfigPacket message) {
    final SpanWireMountConfigAction action =
        message.getAction(SpanWireMountConfigAction.values());
    if (action == null) {
      return;
    }
    switch (action) {
      case CYCLE_MOUNT_STYLE:
        hanger.cycleMountStyle();
        break;
      case CYCLE_COIL_STYLE:
        hanger.cycleCoilStyle();
        break;
      case CYCLE_SIGNAL_SIDE:
        hanger.cycleSignalSide();
        break;
      case TOGGLE_BOX_SPAN:
        hanger.toggleBoxSpan();
        break;
      case CYCLE_SAG:
        hanger.cycleSag();
        break;
      case CYCLE_CLUSTER_WIDTH:
        if (hanger instanceof TileEntitySpanWireClusterMount) {
          ((TileEntitySpanWireClusterMount) hanger).cycleClusterWidth();
        }
        break;
      case CYCLE_HANGER_COLOR:
        if (hanger instanceof TileEntitySignalClusterHanger) {
          ((TileEntitySignalClusterHanger) hanger).cycleColor();
        }
        break;
      default:
        break;
    }
  }
}

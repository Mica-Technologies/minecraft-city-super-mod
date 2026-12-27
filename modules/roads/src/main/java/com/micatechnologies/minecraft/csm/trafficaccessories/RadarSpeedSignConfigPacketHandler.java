package com.micatechnologies.minecraft.csm.trafficaccessories;

import static com.micatechnologies.minecraft.csm.trafficaccessories.RoadsideSignOptions.stepSpeed;
import static com.micatechnologies.minecraft.csm.trafficaccessories.RoadsideSignOptions.wrap;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link RadarSpeedSignConfigPacket}. Validates the tile entity and the
 * action ordinal, then applies the change. Every value is clamped or wrapped by the tile entity
 * itself, so a crafted packet can only ever produce a legal configuration.
 */
public class RadarSpeedSignConfigPacketHandler
    extends CsmBlockPacketHandler<RadarSpeedSignConfigPacket, TileEntityRadarSpeedSign> {

  public RadarSpeedSignConfigPacketHandler() {
    super(TileEntityRadarSpeedSign.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityRadarSpeedSign sign,
      RadarSpeedSignConfigPacket packet) {
    RadarSpeedSignConfigAction action = packet.getAction(RadarSpeedSignConfigAction.values());
    if (action == null) {
      return;
    }
    // A step of zero would make a click do nothing, which reads as a broken button; treat it
    // as the forward direction.
    int step = packet.getStep() == 0 ? 1 : packet.getStep();

    switch (action) {
      case CYCLE_POSTED_SPEED:
        sign.setPostedSpeed(stepSpeed(sign.getPostedSpeed(), step,
            TileEntityRadarSpeedSign.MIN_SPEED, TileEntityRadarSpeedSign.MAX_SPEED));
        break;
      case CYCLE_MULTIPLIER:
        sign.setMultiplierIndex(wrap(sign.getMultiplierIndex() + step,
            TileEntityRadarSpeedSign.MULTIPLIERS.length));
        break;
      case CYCLE_SCALE:
        sign.setScaleIndex(wrap(sign.getScaleIndex() + step,
            RoadsideSignOptions.SCALES.length));
        break;
      case CYCLE_FACE_COLOR:
        sign.setFaceColor(MutcdSignFaceColor.values()[
            wrap(sign.getFaceColor().ordinal() + step,
                MutcdSignFaceColor.values().length)]);
        break;
      case TOGGLE_HEADER:
        sign.setShowHeader(!sign.isShowHeader());
        break;
      case CLEAR_ZONE:
        sign.clearZoneCorners();
        break;
      default:
        break;
    }
  }
}

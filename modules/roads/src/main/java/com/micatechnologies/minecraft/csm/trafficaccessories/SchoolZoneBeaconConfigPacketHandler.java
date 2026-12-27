package com.micatechnologies.minecraft.csm.trafficaccessories;

import static com.micatechnologies.minecraft.csm.trafficaccessories.RoadsideSignOptions.stepSpeed;
import static com.micatechnologies.minecraft.csm.trafficaccessories.RoadsideSignOptions.wrap;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link SchoolZoneBeaconConfigPacket}. Validates the tile entity and
 * the action ordinal, then applies the change. Every value is clamped or wrapped by the tile
 * entity itself, so a crafted packet can only ever produce a legal configuration.
 */
public class SchoolZoneBeaconConfigPacketHandler
    extends CsmBlockPacketHandler<SchoolZoneBeaconConfigPacket, TileEntitySchoolZoneBeacon> {

  public SchoolZoneBeaconConfigPacketHandler() {
    super(TileEntitySchoolZoneBeacon.class);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntitySchoolZoneBeacon beacon,
      SchoolZoneBeaconConfigPacket packet) {
    SchoolZoneBeaconConfigAction action = packet.getAction(SchoolZoneBeaconConfigAction.values());
    if (action == null) {
      return;
    }
    // A step of zero would make a click do nothing, which reads as a broken button; treat it
    // as the forward direction.
    int step = packet.getStep() == 0 ? 1 : packet.getStep();

    switch (action) {
      case CYCLE_SPEED_LIMIT:
        beacon.setSpeedLimit(stepSpeed(beacon.getSpeedLimit(), step,
            TileEntitySchoolZoneBeacon.MIN_SPEED, TileEntitySchoolZoneBeacon.MAX_SPEED));
        break;
      case CYCLE_SCALE:
        beacon.setScaleIndex(wrap(beacon.getScaleIndex() + step,
            RoadsideSignOptions.SCALES.length));
        break;
      case CYCLE_ARRANGEMENT:
        beacon.setArrangement(wrap(beacon.getArrangement() + step,
            TileEntitySchoolZoneBeacon.BEACON_ARRANGEMENT_COUNT));
        break;
      case CYCLE_BEACON_SIZE:
        beacon.setBeaconSize(wrap(beacon.getBeaconSize() + step,
            TileEntitySchoolZoneBeacon.BEACON_SIZE_COUNT));
        break;
      // These three cycle an index into the beacon's own option tables rather than the signal
      // enums' ordinals: a beacon offers a subset of each, so stepping the enum directly would
      // walk into visors and colours it does not support.
      case CYCLE_BULB_STYLE:
        beacon.setBulbStyleIndex(wrap(beacon.getBulbStyleIndex() + step,
            TileEntitySchoolZoneBeacon.BULB_STYLES.length));
        break;
      case CYCLE_VISOR_TYPE:
        beacon.setVisorTypeIndex(wrap(beacon.getVisorTypeIndex() + step,
            TileEntitySchoolZoneBeacon.VISOR_TYPES.length));
        break;
      case CYCLE_HOUSING_COLOR:
        beacon.setHousingColorIndex(wrap(beacon.getHousingColorIndex() + step,
            TileEntitySchoolZoneBeacon.HOUSING_COLORS.length));
        break;
      case CYCLE_BANNER_COLOR:
        beacon.setBannerColor(MutcdSignFaceColor.values()[
            wrap(beacon.getBannerColor().ordinal() + step,
                MutcdSignFaceColor.values().length)]);
        break;
      case CYCLE_MODE:
        beacon.setMode(wrap(beacon.getMode() + step,
            TileEntitySchoolZoneBeacon.MODE_COUNT));
        break;
      case ADJUST_SCHEDULE_HOUR: {
        int which = packet.getIndex();
        if (which < 0 || which > 3) {
          return;
        }
        beacon.setScheduleHour(which, beacon.getScheduleHour(which) + step);
        break;
      }
      default:
        break;
    }
  }
}

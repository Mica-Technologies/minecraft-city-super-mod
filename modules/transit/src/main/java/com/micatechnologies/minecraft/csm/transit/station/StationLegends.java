package com.micatechnologies.minecraft.csm.transit.station;

import com.micatechnologies.minecraft.csm.transit.platform.BlockStationNameSign;

/**
 * What an entrance name board says: SUBWAY, METRO, then the station name sign's ten invented
 * names ({@link BlockStationNameSign#NAMES}), in the order {@code gen_transit_stations.py}'s
 * {@code LEGENDS} draws them. The roof counts one more at the front, for no board at all.
 *
 * @since 2026.9
 */
public final class StationLegends {

  /** What each board reads, in order. */
  public static final String[] LEGENDS = new String[2 + BlockStationNameSign.NAMES.length];

  static {
    LEGENDS[0] = "SUBWAY";
    LEGENDS[1] = "METRO";
    System.arraycopy(BlockStationNameSign.NAMES, 0, LEGENDS, 2,
        BlockStationNameSign.NAMES.length);
  }

  private StationLegends() {
  }
}

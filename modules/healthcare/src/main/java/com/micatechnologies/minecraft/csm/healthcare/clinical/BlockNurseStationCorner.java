package com.micatechnologies.minecraft.csm.healthcare.clinical;

import net.minecraft.block.properties.IProperty;

/**
 * The hand-placed nurses' station corner ({@code nurse_station_corner}): the front drawn along
 * its north and west sides (model space), turning the run round an outside corner. Counters now
 * turn their corners by themselves (#428), so this piece is optional; it stays registered, and
 * in the tab, for the worlds that hold it and for anyone who wants a corner without a run on
 * both sides of it.
 *
 * <p>It stores only its facing and works nothing out from its neighbours: it is always the same
 * corner. Counters beside it read its facing as any station piece's, so one facing the same way
 * joins it on its east side and one facing its {@code rotateYCCW()} joins it on its south side.
 * </p>
 *
 * @since 2026.12
 */
public class BlockNurseStationCorner extends BlockNurseStation {

  private static final IProperty<?>[] NONE = new IProperty<?>[0];

  /**
   * Constructs the corner.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockNurseStationCorner(String registryName, int[] box) {
    super(registryName, box);
  }

  @Override
  protected IProperty<?>[] actualProperties() {
    return NONE;
  }
}

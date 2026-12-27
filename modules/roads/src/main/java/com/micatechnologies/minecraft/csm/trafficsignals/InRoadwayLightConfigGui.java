package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Configuration GUI for an in-roadway warning light, opened by the signal head configuration
 * tool the same way the RRFB and blankout box GUIs are. Reads from the client-side tile entity
 * every frame, so the labels catch up on their own once the server has processed each click.
 */
@SideOnly(Side.CLIENT)
public class InRoadwayLightConfigGui extends AbstractDeviceConfigGui {

  /** In the order of {@link InRoadwayLightConfigAction}: a label's index is its action. */
  private static final String[] LABELS = {
      "Links As",
      "Flash Pattern",
  };

  private final TileEntityInRoadwayWarningLight tileEntity;
  private final BlockPos blockPos;

  public InRoadwayLightConfigGui(TileEntityInRoadwayWarningLight tileEntity) {
    super("In-Roadway Warning Light", LABELS, 1, 220);
    this.tileEntity = tileEntity;
    this.blockPos = tileEntity.getPos();
  }

  /**
   * Changing the mode does not move an existing link, so say so rather than letting someone
   * wonder why a re-configured fixture still flashes with the beacon.
   */
  @Override
  protected String getNote() {
    return "Re-link after changing how it links";
  }

  @Override
  protected String getCurrentValue(int actionOrdinal) {
    if (actionOrdinal >= InRoadwayLightConfigAction.values().length) {
      return "N/A";
    }
    switch (InRoadwayLightConfigAction.values()[actionOrdinal]) {
      case CYCLE_LINK_MODE:
        return tileEntity.getLinkMode().getFriendlyName();
      case CYCLE_PATTERN:
        return tileEntity.getPattern().getFriendlyName();
      default:
        return "N/A";
    }
  }

  @Override
  protected void sendAction(int setting) {
    CsmRoads.NETWORK.sendToServer(new InRoadwayLightConfigPacket(blockPos, setting));
  }
}

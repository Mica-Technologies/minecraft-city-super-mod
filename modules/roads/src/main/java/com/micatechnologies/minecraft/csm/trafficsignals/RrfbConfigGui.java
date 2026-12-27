package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Configuration GUI for an RRFB, opened by the signal head configuration tool the same way the
 * blankout box and crosswalk signal GUIs are. Reads from the client-side tile entity every
 * frame, so the labels catch up on their own once the server has processed each click.
 *
 * <p>Only appearance is offered. When the beacon flashes is the controller's business, and the
 * sequence itself is fixed by IA-21 rather than being a preference.</p>
 */
@SideOnly(Side.CLIENT)
public class RrfbConfigGui extends AbstractDeviceConfigGui {

  /** Indexes line up with {@link RrfbConfigAction} ordinals. */
  private static final String[] LABELS = {
      "Housing Color",
      "Sides",
  };

  private final TileEntityRrfb tileEntity;
  private final BlockPos blockPos;

  public RrfbConfigGui(TileEntityRrfb tileEntity) {
    super("RRFB Configuration", LABELS, 1, 200);
    this.tileEntity = tileEntity;
    this.blockPos = tileEntity.getPos();
  }

  @Override
  protected String getCurrentValue(int actionOrdinal) {
    if (actionOrdinal >= RrfbConfigAction.values().length) {
      return "N/A";
    }
    switch (RrfbConfigAction.values()[actionOrdinal]) {
      case CYCLE_HOUSING_COLOR:
        return tileEntity.getHousingColor().getFriendlyName();
      case TOGGLE_DOUBLE_SIDED:
        return tileEntity.isDoubleSided() ? "Double (both faces)" : "Single (front only)";
      default:
        return "N/A";
    }
  }

  @Override
  protected void sendAction(int setting) {
    CsmRoads.NETWORK.sendToServer(new RrfbConfigPacket(blockPos, setting));
  }
}

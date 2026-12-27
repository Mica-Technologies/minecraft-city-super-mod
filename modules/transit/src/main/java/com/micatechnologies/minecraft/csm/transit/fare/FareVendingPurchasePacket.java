package com.micatechnologies.minecraft.csm.transit.fare;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import net.minecraft.util.math.BlockPos;

/**
 * Client → server packet sent when the player presses a purchase button in the
 * {@link FareVendingGui}. Carries the vending-machine block position (so the server can
 * verify the player is still nearby) and the ordinal of the {@link FareVendingPurchase}
 * the player selected.
 *
 * @author Mica Technologies
 * @since 2026.5
 */
public class FareVendingPurchasePacket extends CsmBlockActionPacket {

  public FareVendingPurchasePacket() {
    // Required by Forge
  }

  public FareVendingPurchasePacket(BlockPos vendingPos, FareVendingPurchase purchase) {
    super(vendingPos, purchase.ordinal());
  }
}

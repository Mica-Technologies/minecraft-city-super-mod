package com.micatechnologies.minecraft.csm.transit.fare;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPacketHandler;
import com.micatechnologies.minecraft.csm.codeutils.CsmPacketUtils;
import net.minecraft.entity.player.EntityPlayerMP;

/**
 * Server-side handler for {@link FareGateOpModePacket}. Applies the new mode to the
 * targeted {@link TileEntityFareGate} on the next server tick. Validates that the packet
 * sender is within ~6 blocks of the gate (basic anti-replay distance check), that the player may
 * change blocks there ({@link CsmPacketUtils#mayEdit}) and that the targeted block is actually a
 * fare gate.
 *
 * @author Mica Technologies
 * @since 2026.5
 */
public class FareGateOpModeHandler
    extends CsmBlockPacketHandler<FareGateOpModePacket, TileEntityFareGate> {

  private static final double MAX_INTERACT_DISTANCE = 6.0;

  public FareGateOpModeHandler() {
    super(TileEntityFareGate.class);
  }

  @Override
  protected boolean mayApply(EntityPlayerMP player, FareGateOpModePacket message) {
    return CsmPacketUtils.isPlayerWithin(player, message.getPos(), MAX_INTERACT_DISTANCE)
        && super.mayApply(player, message);
  }

  @Override
  protected void apply(EntityPlayerMP player, TileEntityFareGate gate,
      FareGateOpModePacket message) {
    gate.setOpMode(FareGateOpMode.fromOrdinal(message.getActionOrdinal()));
  }
}

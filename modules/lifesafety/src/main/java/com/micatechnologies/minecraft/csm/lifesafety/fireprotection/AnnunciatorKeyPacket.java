package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockActionPacket;
import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmPanelConfigAction;
import net.minecraft.util.math.BlockPos;

/**
 * A key pressed on a remote annunciator's GUI (#403), client to server: the annunciator's
 * position and the {@link FireAlarmPanelConfigAction} ordinal. It names the annunciator, not the
 * panel, since the panel may be far beyond the player's reach; the server finds the panel through
 * the annunciator's own link.
 *
 * @since 2026.12
 */
public class AnnunciatorKeyPacket extends CsmBlockActionPacket {

  public AnnunciatorKeyPacket() {
  }

  public AnnunciatorKeyPacket(BlockPos pos, FireAlarmPanelConfigAction action) {
    super(pos, action.ordinal());
  }
}

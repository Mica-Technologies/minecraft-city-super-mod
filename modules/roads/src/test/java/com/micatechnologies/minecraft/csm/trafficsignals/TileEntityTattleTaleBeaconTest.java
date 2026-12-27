package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableSignal.SIGNAL_SIDE;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

/** The mirrored signal side is saved under the key existing worlds already use. */
class TileEntityTattleTaleBeaconTest {

  @Test
  void theSavedSideIsReadAndWrittenBack() {
    SIGNAL_SIDE[] sides = {SIGNAL_SIDE.LEFT, SIGNAL_SIDE.THROUGH, SIGNAL_SIDE.RIGHT,
        SIGNAL_SIDE.PROTECTED, SIGNAL_SIDE.FLASHING_LEFT};
    for (int i = 0; i < sides.length; i++) {
      NBTTagCompound saved = new NBTTagCompound();
      saved.setInteger("modeval", i);
      TileEntityTattleTaleBeacon te = new TileEntityTattleTaleBeacon();
      te.readNBT(saved);
      assertEquals(sides[i], te.getSignalSide());
      assertEquals(saved, te.writeNBT(new NBTTagCompound()));
    }
  }
}

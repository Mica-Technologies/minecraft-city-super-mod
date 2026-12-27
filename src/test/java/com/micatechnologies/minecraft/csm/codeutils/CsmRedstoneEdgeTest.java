package com.micatechnologies.minecraft.csm.codeutils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge.Change;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

/** What counts as a redstone signal starting or ending, also across a save. */
class CsmRedstoneEdgeTest {

  private static final String KEY = "pw";

  private static CsmRedstoneEdge reload(CsmRedstoneEdge edge) {
    NBTTagCompound compound = new NBTTagCompound();
    edge.writeToNBT(compound, KEY);
    CsmRedstoneEdge loaded = new CsmRedstoneEdge();
    loaded.readFromNBT(compound, KEY);
    return loaded;
  }

  @Test
  void reportsEachChangeOnce() {
    CsmRedstoneEdge edge = new CsmRedstoneEdge();
    assertEquals(Change.NONE, edge.update(false));
    assertEquals(Change.RISING, edge.update(true));
    assertEquals(Change.NONE, edge.update(true));
    assertEquals(Change.FALLING, edge.update(false));
    assertEquals(Change.NONE, edge.update(false));
  }

  @Test
  void firstReadingIsOnlyRecordedUnlessAsked() {
    CsmRedstoneEdge edge = new CsmRedstoneEdge();
    assertFalse(edge.isKnown());
    assertEquals(Change.NONE, edge.update(true));
    assertTrue(edge.isKnown());
    assertTrue(edge.isPowered());
    assertEquals(Change.FALLING, edge.update(false));

    assertEquals(Change.RISING, new CsmRedstoneEdge().update(true, true));
    assertEquals(Change.NONE, new CsmRedstoneEdge().update(false, true));
  }

  @Test
  void savedPowerIsComparedAfterALoad() {
    CsmRedstoneEdge on = new CsmRedstoneEdge();
    on.update(true);
    assertEquals(Change.NONE, reload(on).update(true));
    assertEquals(Change.FALLING, reload(on).update(false));

    CsmRedstoneEdge off = new CsmRedstoneEdge();
    off.update(false);
    assertEquals(Change.RISING, reload(off).update(true));
  }

  @Test
  void nothingRememberedIsNotSavedAsUnpowered() {
    CsmRedstoneEdge loaded = reload(new CsmRedstoneEdge());
    assertFalse(loaded.isKnown());
    assertEquals(Change.NONE, loaded.update(true));
  }

  @Test
  void loadingWithoutTheKeyForgets() {
    CsmRedstoneEdge edge = new CsmRedstoneEdge();
    edge.update(true);
    edge.readFromNBT(new NBTTagCompound(), KEY);
    assertFalse(edge.isKnown());
    assertFalse(edge.isPowered());
  }
}

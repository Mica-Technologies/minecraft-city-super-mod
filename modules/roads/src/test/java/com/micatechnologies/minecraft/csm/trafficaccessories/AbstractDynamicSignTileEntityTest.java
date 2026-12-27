package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignData;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What the dynamic guide and street signs save, and when what is worked out from it is dropped. */
class AbstractDynamicSignTileEntityTest {

  @Test
  @DisplayName("both signs save their JSON and power under the same keys")
  void savesJsonAndPower() {
    checkSaved(new TileEntityDynamicGuideSign(), new GuideSignData().toJson());
    checkSaved(new TileEntityDynamicStreetSign(), new StreetSignData().toJson());
  }

  private static void checkSaved(AbstractDynamicSignTileEntity<?> sign, String json) {
    sign.setSignDataJson(json);
    sign.setPowered(true);
    NBTTagCompound tag = sign.writeNBT(new NBTTagCompound());
    assertEquals(json, tag.getString("signData"));
    assertTrue(tag.getBoolean("lightPowered"));
    sign.setSignDataJson(null);
    assertEquals("", sign.getSignDataJson());
    sign.setPowered(false);
    sign.readNBT(tag);
    assertEquals(json, sign.getSignDataJson());
    assertTrue(sign.isPowered());
  }

  @Test
  @DisplayName("the data is read once, and again after a change")
  void dropsWhatItWorkedOut() {
    TileEntityDynamicStreetSign sign = new TileEntityDynamicStreetSign();
    StreetSignData first = sign.getSignData();
    assertSame(first, sign.getSignData());
    sign.setRenderCache("layout");
    sign.clearStateDirty();
    assertFalse(sign.isStateDirty());

    sign.setSignDataJson(first.toJson());
    assertNotSame(first, sign.getSignData());
    assertNull(sign.getRenderCache());
    assertTrue(sign.isStateDirty());
  }
}

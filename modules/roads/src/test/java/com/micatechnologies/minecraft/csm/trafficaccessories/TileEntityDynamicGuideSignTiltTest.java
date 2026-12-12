package com.micatechnologies.minecraft.csm.trafficaccessories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.PostType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyTilt;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Issue #422: {@code /blockdata x y z {tlt:N}} turns a guide sign without rewriting its JSON. */
class TileEntityDynamicGuideSignTiltTest {

  private static NBTTagCompound saved(TrafficSignalBodyTilt tilt) {
    GuideSignData data = new GuideSignData();
    data.setPostType(PostType.LEFT.ordinal());
    data.setTilt(tilt);
    NBTTagCompound tag = new NBTTagCompound();
    tag.setString("signData", data.toJson());
    return tag;
  }

  @Test
  @DisplayName("a top-level tlt moves into the sign's JSON and is never written back")
  void tltTagSetsTheTilt() {
    NBTTagCompound tag = saved(TrafficSignalBodyTilt.NONE);
    tag.setInteger("tlt", TrafficSignalBodyTilt.LEFT_1X3.ordinal());
    TileEntityDynamicGuideSign sign = new TileEntityDynamicGuideSign();
    sign.readNBT(tag);
    assertEquals(TrafficSignalBodyTilt.LEFT_1X3, sign.getSignData().getTilt());
    NBTTagCompound written = sign.writeNBT(new NBTTagCompound());
    assertFalse(written.hasKey("tlt"));
    assertEquals(TrafficSignalBodyTilt.LEFT_1X3,
        GuideSignData.fromJson(written.getString("signData")).getTilt());
  }

  @Test
  @DisplayName("tlt of NONE squares a turned sign; an out-of-range one squares it too")
  void tltTagSquares() {
    for (int ordinal : new int[]{TrafficSignalBodyTilt.NONE.ordinal(), 42}) {
      NBTTagCompound tag = saved(TrafficSignalBodyTilt.RIGHT_ANGLE);
      tag.setInteger("tlt", ordinal);
      TileEntityDynamicGuideSign sign = new TileEntityDynamicGuideSign();
      sign.readNBT(tag);
      assertEquals(TrafficSignalBodyTilt.NONE, sign.getSignData().getTilt());
    }
  }

  @Test
  @DisplayName("without tlt the JSON's own tilt stands")
  void noTagKeepsTheJson() {
    TileEntityDynamicGuideSign sign = new TileEntityDynamicGuideSign();
    sign.readNBT(saved(TrafficSignalBodyTilt.RIGHT_TILT));
    assertEquals(TrafficSignalBodyTilt.RIGHT_TILT, sign.getSignData().getTilt());
  }
}

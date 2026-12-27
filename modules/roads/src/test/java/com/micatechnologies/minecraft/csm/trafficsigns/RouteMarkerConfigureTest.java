package com.micatechnologies.minecraft.csm.trafficsigns;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignShieldType;
import org.junit.jupiter.api.Test;

/** The route marker takes both its values in one edit, and says when nothing changed. */
class RouteMarkerConfigureTest {

  @Test
  void onlyARealChangeCounts() {
    TileEntityDynamicRouteMarkerSign sign = new TileEntityDynamicRouteMarkerSign();
    GuideSignShieldType other = GuideSignShieldType.INTERSTATE.next();

    assertFalse(sign.configure(GuideSignShieldType.INTERSTATE, "95"));
    assertFalse(sign.configure(null, " 9-5 "), "the same marker once it is cleaned up");
    assertTrue(sign.configure(GuideSignShieldType.INTERSTATE, "101a"));
    assertEquals("101A", sign.getRouteNumber());
    assertTrue(sign.configure(other, "101A"));
    assertEquals(other, sign.getShield());
    assertFalse(sign.configure(other, "101A"));
  }
}

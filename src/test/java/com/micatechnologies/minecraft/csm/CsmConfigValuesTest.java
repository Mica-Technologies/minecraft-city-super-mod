package com.micatechnologies.minecraft.csm;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Decimal settings are held to their range, and pawning never pays more than buying back costs. */
class CsmConfigValuesTest {

  @Test
  void decimalsAreClamped() {
    assertEquals(0.5, CsmConfig.clampSetting(0.5, 0.4, 0.0, 1.0));
    assertEquals(1.0, CsmConfig.clampSetting(1.5, 0.4, 0.0, 1.0));
    assertEquals(0.01, CsmConfig.clampSetting(0.0, 10.0, 0.01, 1000.0));
    assertEquals(1000.0, CsmConfig.clampSetting(Double.POSITIVE_INFINITY, 10.0, 0.01, 1000.0));
    assertEquals(10.0, CsmConfig.clampSetting(Double.NaN, 10.0, 0.01, 1000.0));
  }

  @Test
  void resaleIsNeverUnderThePayout() {
    assertEquals(1.5, CsmConfig.resaleMarkupFor(0.4, 1.5));
    assertEquals(0.9, CsmConfig.resaleMarkupFor(0.9, 0.5));
  }
}

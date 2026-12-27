package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockTrafficPoleDiagonal;

/**
 * The angled thin traffic pole, in one colour. The concrete one is round only: an angle is an
 * arm, and the arm hardware on a real octagonal concrete pole is round steel. See
 * {@link BlockTrafficPoleConcrete}.
 *
 * @since 2026.12
 */
public class BlockTrafficPoleHorizontalAngle extends AbstractBlockTrafficPoleDiagonal {

  private final TRAFFIC_POLE_COLOR color;

  /**
   * Constructs an angled pole.
   *
   * @param registryName its registry name
   * @param color        its colour; silver for concrete, as for
   *                     {@link BlockTrafficPoleConcrete#getTrafficPoleColor()}
   */
  public BlockTrafficPoleHorizontalAngle(String registryName, TRAFFIC_POLE_COLOR color) {
    super(registryName);
    this.color = color;
  }

  @Override
  public Class<?>[] getIgnoreBlock() {
    return null;
  }

  @Override
  public TRAFFIC_POLE_COLOR getTrafficPoleColor() {
    return color;
  }
}

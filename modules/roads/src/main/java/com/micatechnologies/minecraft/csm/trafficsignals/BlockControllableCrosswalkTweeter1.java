package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockControllableCrosswalkTweeter;

/**
 * Crosswalk tweeter speaker block (variant 1). Emits an audible cuckoo tone when the crosswalk
 * signal is in the walk phase, using the APS sound packet system.
 *
 * @author Mica Technologies
 * @since 1.0
 */
public class BlockControllableCrosswalkTweeter1 extends AbstractBlockControllableCrosswalkTweeter {

  @Override
  protected String getTweetSound() {
    return "csm:crosswalk_cookoo_1";
  }

  /**
   * Retrieves the registry name of the block.
   *
   * @return The registry name of the block.
   *
   * @since 1.0
   */
  @Override
  public String getBlockRegistryName() {
    return "controllablecrosswalktweeter1";
  }
}

package com.micatechnologies.minecraft.csm.parks.planters;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * A planter has to hand five of {@code Block}'s own methods on to {@link Planters}, which an
 * interface cannot do for it. One that forgets draws no plant, or loses it when broken.
 */
class PlanterOverridesTest {

  private static final List<Class<? extends ICsmPlanter>> PLANTERS = Arrays.asList(
      BlockPlanter.class, BlockPlanterBed.class, BlockPlanterTrough.class,
      BlockPlanterPot.class);

  private static final List<String> FORWARDED = Arrays.asList("getExtendedState",
      "canRenderInLayer", "onBlockActivated", "onBlockHarvested", "breakBlock");

  @Test
  void everyPlanterForwardsItsBlockMethods() {
    for (Class<?> planter : PLANTERS) {
      Set<String> declared = Arrays.stream(planter.getDeclaredMethods()).map(Method::getName)
          .collect(Collectors.toCollection(HashSet::new));
      assertTrue(declared.containsAll(FORWARDED),
          planter.getSimpleName() + " does not forward all of " + FORWARDED);
    }
  }
}

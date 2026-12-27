package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWUDFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRetiringBlock;
import java.util.Collections;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * A legacy piece of a concrete pole, from before the concrete poles joined the traffic pole
 * family: {@code ocp...} of the octagon pole, {@code rcp...} of the round one, followed by
 * {@code b} for a base, {@code m} for a middle or {@code t} for a top. It retires into
 * {@code trafficpoleverticalconcreteoctagon} or {@code trafficpoleverticalconcrete}, the one block
 * that now draws the base, shaft and top for itself (see {@code BlockTrafficPoleConcrete}); the
 * facing carries over. Registered in the hidden tab so worlds that have it keep it until it
 * converts.
 *
 * @since 2026.12
 */
public class BlockConcretePolePiece extends BlockRotatableNSEWUDFactory
    implements ICsmRetiringBlock {

  private final String replacementBlockId;
  @Nullable
  private final Map<String, String> replacementProperties;

  public BlockConcretePolePiece(String registryName, CsmBlockSettings settings) {
    super(registryName, settings);
    replacementBlockId = registryName.startsWith("ocp") ? "trafficpoleverticalconcreteoctagon"
        : "trafficpoleverticalconcrete";
    replacementProperties = propertiesFor(registryName.charAt(3));
  }

  /**
   * What the pole starts with. A middle piece never had a base: where one stood on the ground with
   * no base piece under it, the pole it retires into stays bare instead of growing a plinth. A top
   * keeps its finial.
   */
  @Nullable
  private static Map<String, String> propertiesFor(char piece) {
    switch (piece) {
      case 'm':
        return Collections.singletonMap("base", "none");
      case 't':
        return Collections.singletonMap("top", "finial");
      default:
        return null;
    }
  }

  @Override
  public String getReplacementBlockId() {
    return replacementBlockId;
  }

  @Nullable
  @Override
  public Map<String, String> getReplacementProperties() {
    return replacementProperties;
  }
}

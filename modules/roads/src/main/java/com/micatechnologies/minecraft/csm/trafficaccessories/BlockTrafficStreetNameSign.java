package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;

/** The older street name signs with a fixed face, which differ in their box and their light. */
public class BlockTrafficStreetNameSign extends BlockRotatableNSEWFactory
    implements ICsmNoSnowAccumulation {

  /** What they share; each adds its box and its light. */
  public static final CsmBlockSettings SETTINGS =
      CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F);

  public BlockTrafficStreetNameSign(String registryName, CsmBlockSettings settings) {
    super(registryName, settings);
  }

  /** The bracket for one, which a pole beside it does not reach for. */
  public static class Mount extends BlockTrafficStreetNameSign implements ICsmTrafficPoleIgnored {

    public Mount(String registryName, CsmBlockSettings settings) {
      super(registryName, settings);
    }
  }
}

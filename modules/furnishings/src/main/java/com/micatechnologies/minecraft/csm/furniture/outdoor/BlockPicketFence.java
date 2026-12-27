package com.micatechnologies.minecraft.csm.furniture.outdoor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockFence;
import com.micatechnologies.minecraft.csm.codeutils.CsmPending;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;

/**
 * A white picket fence: a vanilla fence in every way that matters -- it joins any fence or
 * railing (CSM's one fence rule, {@code CsmFenceJoins}), a fence gate (its own
 * {@link BlockPicketGate} included) and the solid side of a block,
 * stands a fence's height to jump over, and takes a lead -- drawn as a square post with a capped
 * top and, toward each neighbour it joins, two rails with pointed pickets on them
 * ({@code gen_furniture_outdoor.py}).
 *
 * @since 2026.9
 */
public class BlockPicketFence extends AbstractBlockFence {

  private static final CsmPending<String> NAME = new CsmPending<>();

  private final String registryName;

  /**
   * Constructs a picket fence.
   *
   * @param registryName its registry name, ending in its paint
   */
  public BlockPicketFence(String registryName) {
    super(NAME.stash(registryName, Material.WOOD), SoundType.WOOD, "axe", 0, 2.0F, 5.0F, 0.0F, 0);
    this.registryName = registryName;
    NAME.clear();
  }

  @Override
  public String getBlockRegistryName() {
    return NAME.resolve(registryName);
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }
}

package com.micatechnologies.minecraft.csm.venues;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockUnitTowardPart;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * An invisible cell of a {@link BlockVenueUnit} ({@code venue_unit_part}, hidden), as
 * Healthcare's unit part is for its scanners.
 *
 * <p>Its metadata is the {@link EnumFacing} index (D 0, U 1, N 2, S 3, W 4, E 5) of the step
 * towards its master; the master writes it when it fills its footprint. Everything else comes
 * from the master: this cell's share of the unit's boxes for collision, the whole unit's outline,
 * the unit's item when picked, and the unit itself when broken. The master draws the whole unit,
 * so this draws nothing.</p>
 *
 * @since 2026.10
 */
public class BlockVenueUnitPart extends AbstractBlockUnitTowardPart {

  /** The one registry name every part shares. */
  public static final String REGISTRY_NAME = "venue_unit_part";

  /** Constructs the part block. */
  public BlockVenueUnitPart() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 0, 2F, 4F, BlockVenueUnit.class);
  }

  /**
   * {@link #REGISTRY_NAME}, spelled out: the source-reading tools find a block's registry name
   * from a literal returned here.
   */
  @Override
  public String getBlockRegistryName() {
    return "venue_unit_part";
  }

  /**
   * A neighbour change at a part is passed to a master that listens for one (the scoreboard's
   * redstone), with the part's position, so a wire may run to any cell of the unit.
   */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (world.isRemote) {
      return;
    }
    BlockPos master = findMaster(world, pos);
    if (master != null) {
      IBlockState s = world.getBlockState(master);
      if (s.getBlock() instanceof IVenueUnitListener) {
        ((IVenueUnitListener) s.getBlock()).onUnitNeighborChanged(world, master, s, pos);
      }
    }
  }
}

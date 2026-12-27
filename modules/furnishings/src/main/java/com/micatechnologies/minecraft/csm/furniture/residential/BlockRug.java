package com.micatechnologies.minecraft.csm.furniture.residential;

import javax.annotation.Nonnull;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * An area rug, a sixteenth thick on the floor, that joins on all four sides into a rug of any
 * size, as the dining table does: {@link #NORTH}, {@link #EAST}, {@link #SOUTH} and
 * {@link #WEST} say whether the same rug continues on that side, in world directions, and the
 * multipart blockstate draws its bound border only on an open side, and a corner of it only
 * where a side beside the corner is open. So blocks laid 3 x 4 are one rug with one border
 * round it. The field's pattern tiles across blocks, so the rug does not show where one block
 * ends. Nothing is stored in metadata.
 *
 * @since 2026.9
 */
public class BlockRug extends BlockFourWayJoined {

  /**
   * Constructs a rug.
   *
   * @param registryName its registry name
   */
  public BlockRug(String registryName) {
    super(registryName, Material.CARPET, SoundType.CLOTH, "axe", 0, 0.2F, 0.4F, 1);
  }

  /** A rug lies on something: it cannot be laid on air. */
  @Override
  public boolean canPlaceBlockAt(World world, @Nonnull BlockPos pos) {
    return super.canPlaceBlockAt(world, pos) && !world.isAirBlock(pos.down());
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
  }
}

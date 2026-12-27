package com.micatechnologies.minecraft.csm.venues.field;

import com.micatechnologies.minecraft.csm.venues.arena.BlockPaintedFloor;
import javax.annotation.Nonnull;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A football or soccer field cell that shows its piece of the field ({@code football_painted},
 * {@code soccer_painted}): the ballpark's painted cell, for a whole field. It looks round itself,
 * nearest ring first, for a {@link BlockFieldAnchor} of its family on the same level, works out
 * where it sits in that anchor's frame and shows the picture the anchor's table gives there,
 * turned with the anchor (and a further half turn where the table says so). The tables are
 * disjoint, so only the anchor that owns a cell draws anything at it.
 *
 * <p>Nothing is stored: metadata is always 0. Both properties are actual state: {@code cell} (the
 * picture) and {@code rot} (its quarter turns from north). The mowing tone and the end zone colour
 * are tints ({@link FieldTint}).</p>
 *
 * <p>The search reads at most 625 blocks (radius 12), and only when the block's chunk section is
 * built: lay these only where a marking is.</p>
 *
 * @since 2026.10
 */
public class BlockFieldPainted extends BlockPaintedFloor implements IFieldCell {

  private final FieldFamily family;

  /**
   * Constructs a painted field block.
   *
   * @param registryName its registry name
   * @param family       the pictures it shows
   */
  public BlockFieldPainted(String registryName, FieldFamily family) {
    super(registryName, Surface.TURF, family.cells, family.radius);
    this.family = family;
  }

  @Override
  public int tintRotation(IBlockState actualState) {
    return actualState.getBlock() == this ? actualState.getValue(ROT) : 0;
  }

  @Override
  protected EnumFacing anchorFacing(IBlockState state) {
    if (!(state.getBlock() instanceof BlockFieldAnchor)) {
      return null;
    }
    BlockFieldAnchor anchor = (BlockFieldAnchor) state.getBlock();
    return anchor.family() == family ? anchor.forward(state) : null;
  }

  @Override
  protected int pictureAt(IBlockState state, int i, int j) {
    return family.at(((BlockFieldAnchor) state.getBlock()).kindIndex(state), i, j);
  }

  /** The table's value is the picture and, in its low bit, a further half turn. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    int[] found = find(world, pos);
    int v = found[0];
    return v < 0 ? painted(state, 0, 0)
        : painted(state, Math.min(v >> 1, family.cells - 1), (found[1] + 2 * (v & 1)) & 3);
  }
}

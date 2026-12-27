package com.micatechnologies.minecraft.csm.venues.arena;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.venues.RingOrder;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * A floor block that shows its piece of a picture laid out round an anchor on the same level. It
 * looks round itself, nearest ring first ({@link RingOrder}), works out where it sits in an
 * anchor's frame (cells to its right, cells forward) and shows what the anchor draws there,
 * turned with it. The nearest anchor that draws something at the cell wins.
 *
 * <p>Nothing is stored: metadata is always 0. Both properties are actual state: {@code cell} (the
 * picture) and {@code rot} (its quarter turns from north). The search runs only when the block's
 * chunk section is built.</p>
 *
 * @since 2026.12
 */
public abstract class BlockPaintedFloor extends BlockArenaFloorBase {

  /** The quarter turns of the picture from north. Actual. */
  public static final PropertyInteger ROT = PropertyInteger.create("rot", 0, 3);

  private PropertyInteger cell;
  private final int[] order;

  /**
   * Constructs a painted floor block.
   *
   * @param registryName its registry name
   * @param surface      what it is made of
   * @param cells        how many pictures there are
   * @param radius       how far to look for an anchor, in cells
   */
  protected BlockPaintedFloor(String registryName, Surface surface, int cells, int radius) {
    super(registryName, surface, cells);
    order = RingOrder.within(radius);
    setDefaultState(blockState.getBaseState().withProperty(cell, 0).withProperty(ROT, 0));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    cell = PropertyInteger.create("cell", 0, (Integer) pendingArg() - 1);
    return new CsmBlockStateContainer(this, cell, ROT);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState();
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return 0;
  }

  /** The way an anchor's picture faces, or null when the block is not an anchor of this kind. */
  @Nullable
  protected abstract EnumFacing anchorFacing(IBlockState state);

  /**
   * What an anchor draws.
   *
   * @param anchor the anchor's state
   * @param i      cells to its right
   * @param j      cells forward of it
   *
   * @return the picture, or -1 where it draws nothing
   */
  protected abstract int pictureAt(IBlockState anchor, int i, int j);

  /**
   * The picture this cell shows: {picture, rot}, or {-1, rot} where no anchor draws anything
   * (rot that of the nearest anchor, 0 with none).
   */
  protected final int[] find(IBlockAccess world, BlockPos pos) {
    int rot = -1;
    BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    for (int n = 2; n < order.length; n += 2) {
      int dx = order[n];
      int dz = order[n + 1];
      at.setPos(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
      IBlockState s = world.getBlockState(at);
      EnumFacing f = anchorFacing(s);
      if (f == null) {
        continue;
      }
      EnumFacing right = f.rotateY();
      // this block's offset from the anchor, in the anchor's frame
      int j = -dx * f.getXOffset() - dz * f.getZOffset();
      int i = -dx * right.getXOffset() - dz * right.getZOffset();
      int q = (f.getHorizontalIndex() + 2) & 3;
      if (rot < 0) {
        rot = q;
      }
      int c = pictureAt(s, i, j);
      if (c >= 0) {
        return new int[]{c, q};
      }
    }
    return new int[]{-1, Math.max(rot, 0)};
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    int[] found = find(world, pos);
    return painted(state, Math.max(0, found[0]), found[1]);
  }

  /** {@code state} showing a picture, turned. */
  protected final IBlockState painted(IBlockState state, int picture, int rot) {
    return state.withProperty(cell, picture).withProperty(ROT, rot);
  }
}

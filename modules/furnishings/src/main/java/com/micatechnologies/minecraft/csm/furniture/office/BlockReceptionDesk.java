package com.micatechnologies.minecraft.csm.furniture.office;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmJoinFamilies;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.codeutils.CsmRunShape;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenCabinet;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenFront;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenLine;
import javax.annotation.Nonnull;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * The reception desk: a transaction counter a block high over a front panel, the
 * receptionist's work surface behind it at a desk's height, a drawer bank under that. Desks join
 * left and right into one counter, side panels only where the run stops, and turn L and T
 * corners by themselves as stairs do (#428): its one {@link #SHAPE} property (actual state,
 * never stored, worked out by {@link CsmRunCorners}) says whether it is a straight piece, where
 * its run stops, and which corner it turns. A desk whose neighbour behind it faces across it is
 * an outside corner, the counter and its front panel wrapping round the outside of the L; one
 * whose neighbour in front faces across it is an inside corner, the two counters meeting in the
 * inside of the L. Two desks back to back, or side by side facing opposite ways, stay two desks.
 *
 * <p>It joins any reception desk, whatever its laminate ({@link CsmJoinFamilies#same}). Each
 * corner is drawn turning right, and a corner turning left with its mirror image, at the desk's
 * own facing. Only the facing is stored, as it was when the desk kept a corner property and left
 * and right joins of its own, so a world saved then loads unchanged.</p>
 *
 * <p>The service desk and the pharmacy counters (the Market &amp; Store tab's
 * {@code BlockStoreCounter}) are drawn from this desk's parts and turn corners the same way, but
 * do not join it.</p>
 *
 * @since 2026.12
 */
public class BlockReceptionDesk extends BlockKitchenCabinet {

  /** The desk's shape (actual state). */
  public static final PropertyEnum<CsmRunShape> SHAPE = CsmRunCorners.SHAPE;

  /** Full block: an outside corner's counter runs the whole of two sides. */
  private static final int[] BOX = {0, 0, 0, 16, 16, 16};

  /**
   * Constructs a reception desk.
   *
   * @param registryName its registry name, ending in its laminate
   */
  public BlockReceptionDesk(String registryName) {
    super(registryName, BOX, KitchenLine.RECEPTION, 9, KitchenFront.DRAWERS);
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, SHAPE);
  }

  @Override
  protected IBlockState joinRun(IBlockState s, IBlockAccess world, BlockPos pos) {
    return s.withProperty(SHAPE, CsmRunCorners.shape(world, pos, this, FACING));
  }

  /** No other kitchen-line cabinet runs on through a reception desk. */
  @Override
  public boolean acceptsRun(IBlockState state, EnumFacing side, EnumFacing runFacing) {
    return false;
  }

  /** No other kitchen-line cabinet runs on through a reception desk. */
  @Override
  public boolean acceptsRun(IBlockAccess world, BlockPos pos, IBlockState state, EnumFacing side,
      EnumFacing runFacing) {
    return false;
  }
}

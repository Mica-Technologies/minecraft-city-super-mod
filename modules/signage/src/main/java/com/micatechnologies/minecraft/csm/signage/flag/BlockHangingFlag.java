package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A flag hung by its hoist from a rod under a ceiling, the way a terminal's concourse or an
 * arena's rafters fly a row of nations: one mount block, with the cloth (3 wide by 5 high, or
 * the small one's 1.8 by 3) hanging below it through the open air. Only the rod is a block: the
 * cloth takes no cells, stops nothing and is walked through, so a row hangs over a concourse
 * without filling it.
 *
 * <p>The rod is the baked model; {@link TileEntityHangingFlagRenderer} draws the cloth, and
 * {@link TileEntityHangingFlag} holds which flag it is. An empty hand opens the editor.</p>
 *
 * @since 2026.12
 */
public class BlockHangingFlag extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider {

  /** The editor's GUI id; ids are global across the mod. */
  public static final int GUI_ID = 82;

  /** The cloth's width and height in blocks: large, then small. Both are 3 to 5. */
  public static final float LARGE_WIDTH = 2.88f;
  public static final float LARGE_HEIGHT = 4.8f;
  public static final float SMALL_WIDTH = 1.8f;
  public static final float SMALL_HEIGHT = 3.0f;

  /** The rod, facing north: across the cell at its top. */
  private static final AxisAlignedBB ROD =
      new AxisAlignedBB(0.0, 14.0 / 16.0, 7.0 / 16.0, 1.0, 1.0, 9.0 / 16.0);

  private final boolean large;

  /**
   * @param registryName its registry name
   * @param large        the 3 by 5 flag; the small one otherwise
   */
  public BlockHangingFlag(String registryName, boolean large) {
    super(registryName, Material.IRON, SoundType.CLOTH, "pickaxe", 0, 0.8F, 3.0F, 0F, 0);
    this.large = large;
  }

  public boolean isLarge() {
    return large;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return ROD;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (world.isRemote) {
      player.openGui(Csm.instance, GUI_ID, world, pos.getX(), pos.getY(), pos.getZ());
    }
    return true;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityHangingFlag.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityhangingflag";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityHangingFlag();
  }
}

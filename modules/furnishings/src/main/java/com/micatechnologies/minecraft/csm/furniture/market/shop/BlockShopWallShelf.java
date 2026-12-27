package com.micatechnologies.minecraft.csm.furniture.market.shop;

import com.micatechnologies.minecraft.csm.furniture.residential.BlockResidentialRun;
import com.micatechnologies.minecraft.csm.furniture.residential.ResidentialStorageHelper;
import net.minecraft.util.BlockRenderLayer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A shop wall shelf: store shelving hung against a wall, its item drawn on its shelves by
 * {@link TileEntityShopRenderer}. Shelves side by side join into one run, brackets only at its
 * ends ({@link #LEFT}, {@link #RIGHT}).
 *
 * @since 2026.10
 */
public class BlockShopWallShelf extends BlockResidentialRun implements ICsmTileEntityProvider,
    IShopBlock {

  private final ShopDisplay display;

  /**
   * Constructs a shop wall shelf.
   *
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   * @param display      where its item is drawn
   */
  public BlockShopWallShelf(String registryName, int[] box, ShopDisplay display) {
    super(registryName, box, false);
    this.display = display;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  /** What it held drops where it stood. */
  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state) {
    ResidentialStorageHelper.dropContents(world, pos);
    super.breakBlock(world, pos, state);
  }

  @Override
  public ShopDisplay getShopDisplay() {
    return display;
  }

  // --- the shop ------------------------------------------------------------------------

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    return ShopBlocks.activate(world, pos, player, hand, this);
  }

  @Override
  public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    ShopBlocks.placed(world, pos, this, placer);
  }

  @Override
  public boolean removedByPlayer(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos,
      @Nonnull EntityPlayer player, boolean willHarvest) {
    return ShopBlocks.mayBreak(world, pos, player, this)
        && super.removedByPlayer(state, world, pos, player, willHarvest);
  }

  @Override
  @SuppressWarnings("deprecation")
  public float getPlayerRelativeBlockHardness(@Nonnull IBlockState state,
      @Nonnull EntityPlayer player, @Nonnull World world, @Nonnull BlockPos pos) {
    return ShopBlocks.mayDig(world, pos, player, this)
        ? super.getPlayerRelativeBlockHardness(state, player, world, pos) : 0.0F;
  }

  @Override
  public float getExplosionResistance(World world, BlockPos pos, @Nullable Entity exploder,
      Explosion explosion) {
    return ShopBlocks.RESISTANCE;
  }

  /** The Wither and the dragon ignore blast resistance; this is what they ask. */
  @Override
  public boolean canEntityDestroy(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos, @Nonnull Entity entity) {
    return false;
  }

  @Override
  public boolean hasTileEntity(IBlockState state) {
    return true;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityShop.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityshop";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityShop();
  }
}

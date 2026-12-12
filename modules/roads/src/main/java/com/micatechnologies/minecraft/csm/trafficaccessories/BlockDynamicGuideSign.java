package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmDeferredSync;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public class BlockDynamicGuideSign extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider {

  public BlockDynamicGuideSign() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  @Override
  public String getBlockRegistryName() {
    return "dynamic_guide_sign";
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityDynamicGuideSign.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitydynamicguidesign";
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityDynamicGuideSign();
  }

  /**
   * Opens the editor, and consumes the click on BOTH sides.
   *
   * <p>The GUI is client-only -- {@code CsmGuiHandler.getServerGuiElement} returns null for every
   * id, so {@code openGui} does nothing when called from the server and the screen has to be
   * opened here. That is why this carried {@code @SideOnly(Side.CLIENT)}.
   *
   * <p>Which was the bug. Side-stripping removes the whole override from the server, so the server
   * ran {@code Block.onBlockActivated}, got {@code false}, and went on to use whatever the player
   * was holding -- right-clicking to edit a sign placed a block. The client is not the side that
   * decides that. The method now exists on both sides and returns true on both; only the
   * {@code openGui} call is client-guarded.
   */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing,
      float hitX, float hitY, float hitZ) {
    // The Signal Head Config Tool steps a post-mounted sign's tilt; let its own click run (on
    // both sides alike, for the reason above).
    if (player.getHeldItem(hand).getItem()
        instanceof com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalHeadConfigTool) {
      return false;
    }
    if (world.isRemote) {
      player.openGui(Csm.instance, 14, world, pos.getX(), pos.getY(), pos.getZ());
    }
    return true;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    // Thin slab matching the visible sign panel, in WORLD orientation -- already correct for
    // the block's facing, not a canonical box waiting to be rotated. See getBoundingBox below,
    // which stops the base class rotating it a second time.
    //
    // The panel is modeled at z = 14.5..16 reading toward -Z, and rotated by 0/90/180/270
    // degrees for NORTH/WEST/SOUTH/EAST. It therefore sits on the side OPPOSITE the direction it
    // reads toward, in every case: north face for SOUTH, east face for WEST, south face for
    // NORTH, west face for EAST. That is not a typo, and it is now uniform -- the north/south
    // pair used to be listed the other way round, which matched a renderer that drew those two
    // backwards.
    EnumFacing facing = state.getValue(BlockHorizontal.FACING);
    final double t = 1.5 / 16.0;
    switch (facing) {
      case SOUTH:
        return new AxisAlignedBB(0.0, 0.0, 0.0, 1.0, 1.0, t);
      case NORTH:
        return new AxisAlignedBB(0.0, 0.0, 1.0 - t, 1.0, 1.0, 1.0);
      case WEST:
        return new AxisAlignedBB(1.0 - t, 0.0, 0.0, 1.0, 1.0, 1.0);
      case EAST:
        return new AxisAlignedBB(0.0, 0.0, 0.0, t, 1.0, 1.0);
      default:
        return new AxisAlignedBB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
    }
  }

  /**
   * Takes the box above as final instead of rotating it.
   *
   * <p>{@link AbstractBlockRotatableNSEW#getBoundingBox} rotates whatever
   * {@code getBlockBoundingBox} returns by the block's facing, which is the right service for a
   * block that describes itself once in a canonical orientation. This one does not: it knows
   * where the TESR put its panel for each facing and says so directly, so going through that
   * rotation turned the box a second time and landed it on the wrong face.
   *
   * <p>The measured result before this override: the box came out on the north face for
   * <em>all four</em> facings, so only a north-facing sign was ever right. That is invisible in
   * a screenshot -- the block still has a hitbox, still inside itself -- and the earlier attempt
   * to fix it by turning the switch above another 90 degrees was compensating for the second
   * rotation rather than removing it, which is why the mapping kept looking wrong.
   */
  @Override
  @Nonnull
  public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return getBlockBoundingBox(state, source, pos);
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
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  /**
   * The sign itself has no redstone behavior, but its lighting can be wired: a sign whose
   * light mode is REDSTONE lights while the block is powered. The power state is cached on
   * the tile entity (and synced) rather than kept in block meta, which is full with FACING.
   */
  @Override
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, blockIn, fromPos);
    updatePoweredState(world, pos);
    // A truss sign's renderer caches the truss behind it (TileEntityDynamicGuideSign#getTrussTop),
    // and the client never gets neighborChanged, so tell it: the sync's readNBT drops the cache.
    // Only the cell behind, and only for a sign hung on a truss, costs a packet.
    if (!world.isRemote
        && fromPos.equals(pos.offset(state.getValue(BlockHorizontal.FACING).getOpposite()))) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityDynamicGuideSign
          && ((TileEntityDynamicGuideSign) te).getSignData().getPostType()
          == com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.PostType.TRUSS) {
        // At the end of the tick, behind the block change that caused this.
        CsmDeferredSync.syncAfterBlockChanges((TileEntityDynamicGuideSign) te);
      }
    }
  }

  @Override
  public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    updatePoweredState(world, pos);
    // Placed against an overhead sign truss: hang it on the truss rather than stand it on posts.
    // The panel sits on the side opposite the way the sign faces, so the truss is behind it there.
    if (!world.isRemote && world.getBlockState(pos.offset(
        state.getValue(BlockHorizontal.FACING).getOpposite())).getBlock()
        instanceof com.micatechnologies.minecraft.csm.trafficaccessories.truss.ISignTruss) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityDynamicGuideSign) {
        TileEntityDynamicGuideSign sign = (TileEntityDynamicGuideSign) te;
        com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData data =
            sign.getSignData().copy();
        data.setPostType(
            com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.PostType.TRUSS
                .ordinal());
        sign.setSignData(data);
      }
    }
  }

  private void updatePoweredState(World world, BlockPos pos) {
    if (world.isRemote) {
      return;
    }
    TileEntity tileEntity = world.getTileEntity(pos);
    if (tileEntity instanceof TileEntityDynamicGuideSign) {
      ((TileEntityDynamicGuideSign) tileEntity)
          .setPowered(world.getRedstonePowerFromNeighbors(pos) > 0);
    }
  }

  /** Redstone wire runs up to the sign so its lighting can be switched. */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      EnumFacing facing) {
    return true;
  }
}

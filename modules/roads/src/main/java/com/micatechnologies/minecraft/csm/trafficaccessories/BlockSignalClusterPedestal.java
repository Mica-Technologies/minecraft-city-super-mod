package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalHeadConfigTool;
import com.micatechnologies.minecraft.csm.trafficsignals.ItemSignalHeadConfigToolMode;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalBodyColor;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The signal cluster pedestal mount: placed on top of a traffic pole, level with a cluster of
 * signal heads in the columns round it, it draws the bracketing that holds them -- the pole up to
 * a top bar, arms and drops to each head's top, and a lower arm to each head's underside. See
 * {@link TileEntitySignalClusterPedestal}.
 *
 * <p>Its block model is never drawn in the world: the renderer draws all of it, in any signal body
 * colour. Sneak with an empty hand, or click with the signal head config tool in its body colour
 * mode, to cycle the colour.</p>
 *
 * @since 2026.12
 */
public class BlockSignalClusterPedestal extends AbstractBlock
    implements ICsmTileEntityProvider, ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  /** The pole through the block, at the large pole's width. */
  private static final AxisAlignedBB BOX =
      new AxisAlignedBB(0.5 - 0.4375, 0.0, 0.5 - 0.4375, 0.5 + 0.4375, 1.0, 0.5 + 0.4375);

  public BlockSignalClusterPedestal() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  @Override
  public String getBlockRegistryName() {
    return "signal_cluster_pedestal";
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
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
      EnumFacing facing) {
    return false;
  }

  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntitySignalClusterPedestal.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitysignalclusterpedestal";
  }

  @Override
  public TileEntity createNewTileEntity(@Nonnull World worldIn, int meta) {
    return new TileEntitySignalClusterPedestal();
  }

  /** Reads the heads round it again: a head placed or broken beside it changes the frame. */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, block, fromPos);
    TileEntity te = world.getTileEntity(pos);
    if (te instanceof TileEntitySignalClusterPedestal) {
      ((TileEntitySignalClusterPedestal) te).refresh();
      // The pole under it sets the post's width, and a client hears of no neighbour change: a
      // sync is what makes its copy read again. Only for the block below, because the heads
      // round the mount notify it every time one changes colour.
      if (!world.isRemote && fromPos.equals(pos.down())) {
        ((TileEntitySignalClusterPedestal) te).syncServerToClient(world);
      }
    }
  }

  /**
   * Sneak with an empty hand, or a click with the signal head config tool in its body colour mode,
   * cycles the hardware colour, as on the span cluster hanger.
   */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    final ItemStack held = player.getHeldItem(hand);
    final boolean emptyHandSneak = player.isSneaking() && held.isEmpty();
    final boolean toolPaints = held.getItem() instanceof ItemSignalHeadConfigTool
        && ItemSignalHeadConfigTool.getMode(held) == ItemSignalHeadConfigToolMode.CYCLE_BODY_COLOR;
    if (!emptyHandSneak && !toolPaints) {
      return false;
    }
    if (emptyHandSneak && hand != EnumHand.MAIN_HAND) {
      return true;
    }
    if (!world.isRemote) {
      final TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntitySignalClusterPedestal) {
        final TrafficSignalBodyColor color = ((TileEntitySignalClusterPedestal) te).cycleColor();
        player.sendStatusMessage(
            new TextComponentString("Mount colour: " + color.getFriendlyName()), true);
      }
    }
    return true;
  }
}

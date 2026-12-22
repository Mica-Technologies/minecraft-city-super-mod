package com.micatechnologies.minecraft.csm.technology.intercom;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.technology.school.BlockSchoolFixture;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * An intercom: the wall paging panel or the desktop paging console. Both do the same: page the
 * linked speakers by voice or with typed text, one zone or all of them, and play broadcast FM or
 * a two-way radio channel over a zone between pages. Right-click opens {@link IntercomGui};
 * speakers are linked with the {@link ItemIntercomLinker}. Models from
 * {@code dev-env-utils/scripts/gen_technology_intercom.py}.
 *
 * @since 2026.12
 */
public class BlockIntercom extends BlockSchoolFixture implements ICsmTileEntityProvider {

  /** The intercom's GUI id; unique across the mod. */
  public static final int GUI_ID = 86;

  /**
   * @param registryName its registry name
   * @param box          its box facing north, in sixteenths
   */
  public BlockIntercom(String registryName, double[] box) {
    super(registryName, box);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || player.isSneaking()) {
      return false;
    }
    TileEntity te = world.getTileEntity(pos);
    if (te instanceof TileEntityIntercom && !world.isRemote
        && !((TileEntityIntercom) te).getData().mayUse(player.getUniqueID(),
        player.canUseCommand(2, ""))) {
      player.sendStatusMessage(new TextComponentTranslation("csm.intercom.locked",
          ((TileEntityIntercom) te).getData().getOwnerName()), true);
      return true;
    }
    player.openGui(Csm.instance, GUI_ID, world, pos.getX(), pos.getY(), pos.getZ());
    return true;
  }

  @Override
  public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
      EntityLivingBase placer, ItemStack stack) {
    super.onBlockPlacedBy(world, pos, state, placer, stack);
    TileEntity te = world.getTileEntity(pos);
    if (!world.isRemote && placer instanceof EntityPlayer && te instanceof TileEntityIntercom) {
      ((TileEntityIntercom) te).getData().setOwner(placer.getUniqueID(), placer.getName());
      ((TileEntityIntercom) te).changed();
    }
  }

  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state) {
    if (!world.isRemote) {
      IntercomNetwork.of(world).remove(pos);
    }
    super.breakBlock(world, pos, state);
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityIntercom.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityintercom";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityIntercom();
  }
}

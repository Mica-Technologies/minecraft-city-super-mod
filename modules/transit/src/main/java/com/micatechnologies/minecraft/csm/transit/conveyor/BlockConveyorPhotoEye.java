package com.micatechnologies.minecraft.csm.transit.conveyor;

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
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A photo-eye on a post beside a belt, looking across the belt cell in front of it (it faces the
 * player who places it, so stand across the belt from where it goes). Its signal: a pulse per
 * item, steady while blocked, or a jam signal ({@link PhotoEyeLogic}), on every side. Click
 * with an empty hand while sneaking to change the mode; click to change the jam time.
 *
 * @since 2026.12
 */
public class BlockConveyorPhotoEye extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider {

  private static final ThreadLocal<String> PENDING = new ThreadLocal<>();
  private static final AxisAlignedBB BOX = new AxisAlignedBB(6 / 16.0, 0, 11 / 16.0, 10 / 16.0,
      13 / 16.0, 15.5 / 16.0);

  private final String registryName;

  public BlockConveyorPhotoEye(String registryName) {
    super(stash(registryName), SoundType.METAL, "pickaxe", 1, 1.0F, 4.0F, 0F, 0);
    this.registryName = registryName;
    PENDING.remove();
  }

  private static Material stash(String registryName) {
    PENDING.set(registryName);
    return Material.IRON;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING.get();
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote && player.capabilities.allowEdit) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityConveyorPhotoEye) {
        PhotoEyeLogic logic = ((TileEntityConveyorPhotoEye) te).getLogic();
        if (player.isSneaking()) {
          logic.setMode(logic.getMode().next());
        } else {
          int s = logic.getJamSeconds() + 1;
          logic.setJamSeconds(s > PhotoEyeLogic.MAX_JAM_SECONDS ? PhotoEyeLogic.MIN_JAM_SECONDS
              : s);
          if (logic.getMode() != PhotoEyeLogic.Mode.JAM) {
            logic.setMode(PhotoEyeLogic.Mode.JAM);
          }
        }
        ((TileEntityConveyorPhotoEye) te).settingsChanged();
        String key = "csm.conveyor.eye." + logic.getMode().name().toLowerCase(
            java.util.Locale.ROOT);
        player.sendStatusMessage(logic.getMode() == PhotoEyeLogic.Mode.JAM
            ? new TextComponentTranslation(key, logic.getJamSeconds())
            : new TextComponentTranslation(key), true);
      }
    }
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public boolean canProvidePower(IBlockState state) {
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
    // Never into the belt cell it watches: a belt in the default STOP mode would stop on the
    // eye's own signal, keep the item in the beam, and so stay stopped for good
    if (side == state.getValue(FACING).getOpposite()) {
      return 0;
    }
    TileEntity te = world.getTileEntity(pos);
    return te instanceof TileEntityConveyorPhotoEye && ((TileEntityConveyorPhotoEye) te).isOutput()
        ? 15 : 0;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BOX;
  }

  @Nullable
  @Override
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return NULL_AABB;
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
    return true;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityConveyorPhotoEye.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityconveyorphotoeye";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityConveyorPhotoEye();
  }
}

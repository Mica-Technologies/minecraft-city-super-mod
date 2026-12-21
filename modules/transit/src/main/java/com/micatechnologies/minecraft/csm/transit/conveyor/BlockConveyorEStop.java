package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.transit.TransitSounds;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A conveyor emergency stop: the red mushroom button in its yellow box, on a wall or post, or
 * the pull-cord strung along a belt's side. Pressing (or pulling) it latches
 * ({@link TileEntityConveyorEStop}): every line within a block of it stops at once and its
 * beacons and buzzers warn until it is pressed again. {@code meta = facing | latched << 2}, so
 * the button is drawn pushed in, the cord pulled down, while latched.
 *
 * @since 2026.12
 */
public class BlockConveyorEStop extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider {

  public static final PropertyBool LATCHED = PropertyBool.create("latched");

  private static final ThreadLocal<String> PENDING = new ThreadLocal<>();

  private final String registryName;
  private final boolean cord;

  public BlockConveyorEStop(String registryName, boolean cord) {
    super(stash(registryName), SoundType.METAL, "pickaxe", 1, 1.0F, 4.0F, 0F, 0, false);
    this.registryName = registryName;
    this.cord = cord;
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(LATCHED, false));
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
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LATCHED);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(LATCHED, (meta & 4) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(LATCHED) ? 4 : 0);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND) {
      return false;
    }
    if (!world.isRemote) {
      TileEntity te = world.getTileEntity(pos);
      if (te instanceof TileEntityConveyorEStop) {
        boolean latched = ((TileEntityConveyorEStop) te).toggle();
        world.setBlockState(pos, state.withProperty(LATCHED, latched), 2);
        world.playSound(null, pos, TransitSounds.VALIDATOR_DENY.getSoundEvent(),
            SoundCategory.BLOCKS, 0.6F, latched ? 0.6F : 1.2F);
      }
    }
    return true;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return cord ? new AxisAlignedBB(0, 9 / 16.0, 12 / 16.0, 1, 14 / 16.0, 1)
        : new AxisAlignedBB(5 / 16.0, 4 / 16.0, 12 / 16.0, 11 / 16.0, 12 / 16.0, 1);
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
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityConveyorEStop.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityconveyorestop";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityConveyorEStop();
  }
}

package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.BlockDirectional;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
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
 * A conveyor warning device: the amber beacon, the buzzer, or the two in one unit. It goes on
 * the face it is placed against (on top of a belt's guard, a carousel's skirt, a wall or a
 * ceiling), standing up on a floor, on a bracket on a wall. It warns for the line it stands by
 * ({@link TileEntityConveyorWarning}); a click with an empty hand opens its settings.
 *
 * <p>{@code meta = facing | lit << 3}. The lit beacon's lens is an animated, emissive texture (a
 * reflector turning behind amber), so flashing costs nothing per frame; {@code lit} changes only
 * when a warning starts or stops.</p>
 *
 * @since 2026.12
 */
public class BlockConveyorWarning extends AbstractBlock implements ICsmTileEntityProvider {

  public static final PropertyDirection FACING = BlockDirectional.FACING;
  public static final PropertyBool LIT = PropertyBool.create("lit");

  /** The settings GUI's id (global across CSM). */
  public static final int GUI_ID = 84;

  /** Which device. */
  public enum Kind {
    BEACON(true, false), BUZZER(false, true), COMBO(true, true);

    public final boolean lights;
    public final boolean sounds;

    Kind(boolean lights, boolean sounds) {
      this.lights = lights;
      this.sounds = sounds;
    }
  }

  private static final ThreadLocal<String> PENDING = new ThreadLocal<>();

  private final String registryName;
  final Kind kind;

  public BlockConveyorWarning(String registryName, Kind kind) {
    super(stash(registryName), SoundType.METAL, "pickaxe", 1, 1.0F, 4.0F, 0F, 0);
    this.registryName = registryName;
    this.kind = kind;
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.UP)
        .withProperty(LIT, false));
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

  public Kind getKind() {
    return kind;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LIT);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byIndex(meta & 7))
        .withProperty(LIT, (meta & 8) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getIndex() | (state.getValue(LIT) ? 8 : 0);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull EnumFacing facing, float hitX, float hitY, float hitZ, int meta,
      @Nonnull EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, facing);
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getLightValue(IBlockState state) {
    return kind.lights && state.getValue(LIT) ? 7 : 0;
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
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    double h = kind == Kind.BUZZER ? 0.375 : 0.5;
    switch (state.getValue(FACING)) {
      case DOWN:
        return new AxisAlignedBB(0.3, 1 - h, 0.3, 0.7, 1, 0.7);
      case NORTH:
        return new AxisAlignedBB(0.3, 0.2, 1 - 0.5, 0.7, 0.2 + h + 0.1, 1);
      case SOUTH:
        return new AxisAlignedBB(0.3, 0.2, 0, 0.7, 0.2 + h + 0.1, 0.5);
      case WEST:
        return new AxisAlignedBB(1 - 0.5, 0.2, 0.3, 1, 0.2 + h + 0.1, 0.7);
      case EAST:
        return new AxisAlignedBB(0, 0.2, 0.3, 0.5, 0.2 + h + 0.1, 0.7);
      default:
        return new AxisAlignedBB(0.3, 0, 0.3, 0.7, h, 0.7);
    }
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
    return TileEntityConveyorWarning.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityconveyorwarning";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityConveyorWarning();
  }
}

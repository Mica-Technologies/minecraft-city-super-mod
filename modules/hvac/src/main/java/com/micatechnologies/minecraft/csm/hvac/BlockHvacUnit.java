package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The cabinet and rooftop heaters and coolers ({@link Kind}), each in three finishes: an outdoor
 * unit that stands upright, its front (the condensing unit's service panel, the rooftop unit's
 * air hood) toward the placer. A heater and a cooler share a model. Models from
 * {@code dev-env-utils/scripts/gen_hvac_units.py}.
 *
 * <p>The blocks keep the six-way facing they were registered with, so worlds load unchanged, but
 * a unit is only ever placed turned to one of the four compass directions now. One placed facing
 * up or down before stands upright facing north, and its box is the north box.</p>
 *
 * @author Mica Technologies
 * @since 2026.11
 */
public class BlockHvacUnit extends AbstractBlockRotatableNSEWUD
    implements ICsmTileEntityProvider {

  /** The rooftop unit's box, facing north: 2 1/8 blocks wide, 2 tall, 3 long. */
  private static final AxisAlignedBB RTU_BOX =
      new AxisAlignedBB(-0.5625, 0.0, -1.0, 1.5625, 2.0, 2.0);

  /** What a unit is, whatever its finish: its box, facing north, and its tile entity. */
  public enum Kind {
    /** The cabinet heater: an outdoor condensing unit (heat pump) one block square. */
    HEATER(FULL_BLOCK_AABB, "tileentityhvacheater", TileEntityHvacHeater.class,
        TileEntityHvacHeater::new),
    /** The cabinet cooler. */
    COOLER(FULL_BLOCK_AABB, "tileentityhvaccooler", TileEntityHvacCooler.class,
        TileEntityHvacCooler::new),
    /**
     * The rooftop heater: a packaged unit drawn and collided over 2 1/8 x 2 x 3 blocks from one,
     * vents only, up to 100 blocks away.
     */
    RTU_HEATER(RTU_BOX, "tileentityhvacrtuheater", TileEntityHvacRtuHeater.class,
        TileEntityHvacRtuHeater::new),
    /** The rooftop cooler. */
    RTU_COOLER(RTU_BOX, "tileentityhvacrtucooler", TileEntityHvacRtuCooler.class,
        TileEntityHvacRtuCooler::new);

    private final AxisAlignedBB box;
    private final String tileEntityName;
    private final Class<? extends TileEntity> tileEntityClass;
    private final Supplier<TileEntity> tileEntity;

    Kind(AxisAlignedBB box, String tileEntityName, Class<? extends TileEntity> tileEntityClass,
        Supplier<TileEntity> tileEntity) {
      this.box = box;
      this.tileEntityName = tileEntityName;
      this.tileEntityClass = tileEntityClass;
      this.tileEntity = tileEntity;
    }
  }

  private final Kind kind;

  /**
   * Constructs a unit.
   *
   * @param registryName its registry name
   * @param kind         what it is
   */
  public BlockHvacUnit(String registryName, Kind kind) {
    super(registryName, Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 15F, 0F, 0);
    this.kind = kind;
  }

  /** The unit's facing on the compass: up and down (placed before 2026.11) read as north. */
  static EnumFacing compass(IBlockState state) {
    if (!state.getPropertyKeys().contains(FACING)) {
      return EnumFacing.NORTH;
    }
    EnumFacing f = state.getValue(FACING);
    return f.getAxis() == EnumFacing.Axis.Y ? EnumFacing.NORTH : f;
  }

  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState here = source.getBlockState(pos);
    IBlockState s = here.getBlock() == this ? here : state;
    return RotationUtils.rotateBoundingBoxByFacing(getBlockBoundingBox(s, source, pos),
        compass(s));
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return kind.box;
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

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return kind.tileEntityClass;
  }

  @Override
  public String getTileEntityName() {
    return kind.tileEntityName;
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return kind.tileEntity.get();
  }
}

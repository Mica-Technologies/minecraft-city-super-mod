package com.micatechnologies.minecraft.csm.hvac;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnitShape;
import com.micatechnologies.minecraft.csm.codeutils.CsmUnits;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.codeutils.ICsmUnitMaster;
import com.micatechnologies.minecraft.csm.codeutils.ItemMultiCellUnit;
import com.micatechnologies.minecraft.csm.codeutils.RotationUtils;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A large packaged rooftop unit: the cooling section, the gas heat section and the supply fan in
 * one cabinet on a roof curb, several blocks across, so it both heats and cools
 * ({@link TileEntityHvacPackagedRtu}, a combination unit), through vents only.
 *
 * <p>This block is the <em>master</em>, at the middle of the unit's front edge: it carries the
 * tile entity and draws its own cell of the unit. Every other cell of the footprint is a
 * {@link BlockHvacPackagedRtuPart} that draws its own slice of the same model (cut by
 * {@code dev-env-utils/scripts/gen_hvac_units.py}), so nothing is drawn outside the cell that
 * draws it: one model drawn from the master would vanish whenever the master's chunk section is
 * culled, and nothing could collide with or be mounted on the air under it.</p>
 *
 * <p><b>Footprint</b> ({@link #SHAPE}), in the frame the model is drawn in facing north (+x east,
 * +y up, +z towards the back): the master at (0, 0, 0), the unit reaching back from the placer.
 * <b>Placing:</b> metadata is the facing (S 0, W 1, N 2, E 3); a {@code /setblock} of the master
 * alone fills every free cell of its footprint with parts when it is added. By hand, the item
 * places the unit only where every cell is free. Breaking any cell takes the whole unit; only the
 * master drops an item.</p>
 *
 * @author Mica Technologies
 * @since 2026.11
 */
public class BlockHvacPackagedRtu extends AbstractBlockRotatableNSEW
    implements ICsmTileEntityProvider, ICsmUnitMaster {

  /** Heat per second at full output: about a 30-ton unit, two and a half rooftop units' worth. */
  static final float CAPACITY = 3000.0f;

  /**
   * The unit: 3 x 2 x 5 blocks. Its boxes follow {@code rtu(-16, 32, 0, 80, ...)} in the
   * generator: the cabinet on its base rail and curb, and the outside air hood on the front.
   */
  static final CsmUnitShape SHAPE = new CsmUnitShape(footprint(), new AxisAlignedBB[]{
      RotationUtils.box16(-15, 0, 2.5, 31, 27, 80),
      RotationUtils.box16(-12.5, 11, 0.25, 28.5, 24, 2.5)}, 1);

  /** The cells after the master, y then z then x: the order of the parts' {@code cell} values. */
  private static int[] footprint() {
    int[] cells = new int[(3 * 2 * 5 - 1) * 3];
    int n = 0;
    for (int y = 0; y <= 1; y++) {
      for (int z = 0; z <= 4; z++) {
        for (int x = -1; x <= 1; x++) {
          if (x != 0 || y != 0 || z != 0) {
            cells[n++] = x;
            cells[n++] = y;
            cells[n++] = z;
          }
        }
      }
    }
    return cells;
  }

  /** The finish a registry name builds: 0 sandstone, 1 silver, 2 black. */
  static int finishOf(String registryName) {
    if (registryName.endsWith("_black")) {
      return 2;
    }
    return registryName.endsWith("_silver") ? 1 : 0;
  }

  public BlockHvacPackagedRtu(String registryName) {
    super(registryName, Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 15F, 0F, 0);
  }

  public int getFinish() {
    return finishOf(getBlockRegistryName());
  }

  // --- shape ---------------------------------------------------------------------------------

  /** The master cell's share of the boxes, model frame (the base class turns it). */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return SHAPE.masterBox();
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getSelectedBoundingBox(IBlockState state, World world, BlockPos pos) {
    return SHAPE.outline(pos, state.getValue(FACING));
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

  // --- the unit's cells -----------------------------------------------------------------------

  @Override
  public List<BlockPos> unitCells(BlockPos master, IBlockState state) {
    return SHAPE.cells(master, state.getValue(FACING));
  }

  @Nullable
  @Override
  public IBlockState unitPart(IBlockState state, int cell) {
    Block part = CsmRegistry.getBlock(BlockHvacPackagedRtuPart.REGISTRY_NAME);
    return part == null ? null : part.getDefaultState()
        .withProperty(BlockHvacPackagedRtuPart.FACING, state.getValue(FACING))
        .withProperty(BlockHvacPackagedRtuPart.FINISH,
            BlockHvacPackagedRtuPart.Finish.values()[getFinish()]);
  }

  @Override
  public AxisAlignedBB unitCellBox(IBlockAccess world, BlockPos master, IBlockState state,
      BlockPos cell) {
    return SHAPE.cellBox(master, state.getValue(FACING), cell);
  }

  @Override
  public AxisAlignedBB unitOutline(IBlockAccess world, BlockPos master, IBlockState state) {
    return SHAPE.outline(master, state.getValue(FACING));
  }

  /** A part facing another way belongs to another unit. */
  @Override
  public boolean isUnitPart(IBlockState state, IBlockState there) {
    return ICsmUnitMaster.super.isUnitPart(state, there)
        && there.getValue(BlockHvacPackagedRtuPart.FACING) == state.getValue(FACING);
  }

  // --- placing and breaking ------------------------------------------------------------------

  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote) {
      CsmUnits.fillParts(world, pos, state);
    }
  }

  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
    CsmUnits.removeParts(world, pos, state);
    super.breakBlock(world, pos, state);
  }

  /** The item places the unit only where every one of its cells is free. */
  @Override
  protected ItemBlock createItemBlock() {
    return new ItemMultiCellUnit(this, false);
  }

  // --- the unit ------------------------------------------------------------------------------

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityHvacPackagedRtu.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityhvacpackagedrtu";
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityHvacPackagedRtu();
  }
}

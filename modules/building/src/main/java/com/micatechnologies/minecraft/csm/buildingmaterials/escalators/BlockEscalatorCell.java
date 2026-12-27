package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import com.micatechnologies.minecraft.csm.codeutils.CsmExtendedBlockState;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.List;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;

/**
 * One block of an escalator or moving walkway, built by the Escalator Planner
 * ({@link ItemEscalatorPlanner}), never placed by hand: it lives in the module's hidden tab.
 *
 * <p>The block state holds the run's {@link #FACING} (the way it climbs) and each cell's
 * {@link #MOTION}, both in metadata, so the ride handler and the model read no tile entity for
 * them. The tile entity holds the rest ({@link TileEntityEscalatorCell}), which reaches the model
 * through {@link #LOOK}. Every part is drawn by {@code EscalatorCellModel}; the blockstate's model
 * carries only the particle texture.</p>
 *
 * <p>Breaking any cell takes the whole run down, puts back the floor blocks it replaced and drops
 * the Escalator Modules it cost ({@link EscalatorRuns#tearDown}). Redstone on any cell stops the
 * run or reverses it, as its options say; the first landing does the work for the whole run, on a
 * scheduled tick, so a burst of neighbour changes costs one pass ({@link EscalatorRuns}). A random
 * tick checks the run is still whole, so a run left half-standing by a chunk that was not loaded
 * when it came down finishes coming down when it loads.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockEscalatorCell extends AbstractBlock implements ICsmTileEntityProvider {

  public static final String REGISTRY_NAME = "escalator_cell";

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyEnum<RunMotion> MOTION = PropertyEnum.create("motion",
      RunMotion.class);

  /** The cell's look ({@link TileEntityEscalatorCell#look}), for the model. */
  public static final IUnlistedProperty<Integer> LOOK = new IUnlistedProperty<Integer>() {
    @Override
    public String getName() {
      return "look";
    }

    @Override
    public boolean isValid(Integer value) {
      return value != null;
    }

    @Override
    public Class<Integer> getType() {
      return Integer.class;
    }

    @Override
    public String valueToString(Integer value) {
      return String.valueOf(value);
    }
  };

  private static BlockEscalatorCell instance;

  public BlockEscalatorCell() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3.0F, 10.0F, 0F, 0);
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(MOTION, RunMotion.STATIC));
    setTickRandomly(true);
    instance = this;
  }

  @Nullable
  public static BlockEscalatorCell instance() {
    return instance;
  }

  @Override
  public String getBlockRegistryName() {
    return "escalator_cell";
  }

  // --- state ----------------------------------------------------------------------------------

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmExtendedBlockState(this, new IProperty[]{FACING, MOTION},
        new IUnlistedProperty[]{LOOK});
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(MOTION, RunMotion.byIndex(meta >> 2 & 3));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | state.getValue(MOTION).ordinal() << 2;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState().withProperty(FACING, placer.getHorizontalFacing());
  }

  @Override
  @Nonnull
  public IBlockState getExtendedState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    if (!(state instanceof IExtendedBlockState)) {
      return state;
    }
    TileEntity te = BlockUtils.getTileEntitySafe(world, pos);
    if (!(te instanceof TileEntityEscalatorCell)) {
      return state;
    }
    return ((IExtendedBlockState) state).withProperty(LOOK,
        ((TileEntityEscalatorCell) te).look());
  }

  // --- tile entity ----------------------------------------------------------------------------

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World worldIn, int meta) {
    return new TileEntityEscalatorCell();
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityEscalatorCell.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityescalatorcell";
  }

  @Nullable
  private static TileEntityEscalatorCell cell(IBlockAccess world, BlockPos pos) {
    TileEntity te = BlockUtils.getTileEntitySafe(world, pos);
    return te instanceof TileEntityEscalatorCell ? (TileEntityEscalatorCell) te : null;
  }

  // --- shape ----------------------------------------------------------------------------------

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source,
      BlockPos pos) {
    return FULL_BLOCK_AABB;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(IBlockState state, World worldIn, BlockPos pos,
      AxisAlignedBB entityBox, List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn,
      boolean isActualState) {
    TileEntityEscalatorCell te = cell(worldIn, pos);
    if (te == null) {
      addCollisionBoxToList(pos, entityBox, collidingBoxes, FULL_BLOCK_AABB);
      return;
    }
    for (AxisAlignedBB box : CellGeometry.boxesNear(te.shape(), te.sides(),
        state.getValue(FACING), entityBox.offset(-pos.getX(), -pos.getY(), -pos.getZ()))) {
      addCollisionBoxToList(pos, entityBox, collidingBoxes, box);
    }
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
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
    // so redstone dust points into a cell and powers it: the run's stop (or reverse) input
    return true;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }

  /** The solid parts in the solid pass, a glass balustrade in the translucent one. */
  @Override
  public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
    return layer == BlockRenderLayer.SOLID || layer == BlockRenderLayer.TRANSLUCENT;
  }

  // --- the run --------------------------------------------------------------------------------

  /** An empty hand says how to change the run; the planner itself opens its settings. */
  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    if (hand != EnumHand.MAIN_HAND || !playerIn.getHeldItemMainhand().isEmpty()
        || !playerIn.getHeldItemOffhand().isEmpty()) {
      return false;
    }
    if (!worldIn.isRemote) {
      playerIn.sendStatusMessage(new TextComponentTranslation("csm.escalator.change_hint"), true);
    }
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (!worldIn.isRemote && blockIn != this) {
      TileEntityEscalatorCell te = cell(worldIn, pos);
      if (te != null && te.low() != null) {
        // one pass for the whole run, however many of its cells were told; from here if the first
        // landing of a long run is not loaded
        worldIn.scheduleUpdate(worldIn.isBlockLoaded(te.low()) ? te.low() : pos, this,
            EscalatorRuns.POWER_DELAY);
      }
    }
  }

  @Override
  public void updateTick(World worldIn, BlockPos pos, IBlockState state, Random rand) {
    if (!worldIn.isRemote) {
      EscalatorRuns.refreshMotion(worldIn, pos);
    }
  }

  @Override
  public void randomTick(@Nonnull World worldIn, @Nonnull BlockPos pos,
      @Nonnull IBlockState state, @Nonnull Random random) {
    // Not super's, which runs updateTick: every cell's random tick would then look at the whole
    // run's redstone. verify looks again when it needs to.
    if (!worldIn.isRemote) {
      EscalatorRuns.verify(worldIn, pos);
    }
  }

  @Override
  public boolean removedByPlayer(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos,
      @Nonnull EntityPlayer player, boolean willHarvest) {
    if (world.isRemote) {
      return super.removedByPlayer(state, world, pos, player, willHarvest);
    }
    onBlockHarvested(world, pos, state, player);
    TileEntityEscalatorCell te = cell(world, pos);
    if (te == null) {
      return world.setBlockToAir(pos);
    }
    EscalatorRuns.tearDown(world, pos, te, true);
    return true;
  }

  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    if (!worldIn.isRemote && !EscalatorRuns.tearingDown()) {
      TileEntityEscalatorCell te = cell(worldIn, pos);
      if (te != null) {
        // broken some other way than by a player (an explosion, a command): the rest goes too
        EscalatorRuns.tearDown(worldIn, pos, te, false);
      }
    }
    super.breakBlock(worldIn, pos, state);
  }

  /** What a run drops is the modules it cost, handed out by the teardown, never the cell. */
  @Override
  public void getDrops(@Nonnull NonNullList<ItemStack> drops, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos, @Nonnull IBlockState state, int fortune) {
  }

  @Override
  @Nonnull
  public Item getItemDropped(@Nonnull IBlockState state, @Nonnull Random rand, int fortune) {
    return net.minecraft.init.Items.AIR;
  }

  @Override
  @Nonnull
  public ItemStack getPickBlock(@Nonnull IBlockState state, RayTraceResult target,
      @Nonnull World world, @Nonnull BlockPos pos, EntityPlayer player) {
    Item planner = CsmRegistry.getItem(ItemEscalatorPlanner.REGISTRY_NAME);
    return planner != null ? new ItemStack(planner) : ItemStack.EMPTY;
  }
}

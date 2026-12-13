package com.micatechnologies.minecraft.csm.parks.planters;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmExtendedBlockState;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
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
 * A linear trough planter, for a median or a plaza: troughs placed side by side are one trough,
 * walled only round the outside, planted one plant a cell like every planter. A trough joins
 * another on each of its four sides ({@link #joinsTo}), so a run turns an L, branches into a T or
 * a cross, and troughs laid two or more wide make one wide bed.
 *
 * <p>Nothing is stored: every state is worked out from the neighbours ({@link #NORTH} to
 * {@link #WEST}: a trough on that side; {@link #NE} to {@link #SW}: both sides beside that corner
 * join and the cell diagonally past it is a trough too). The multipart blockstate draws a wall
 * along each side that does not join and soil carried to the block line along each that does, and
 * fills each corner from its two sides and its diagonal: an outside corner of the bed (the two
 * walls meeting), a wall carried straight on to the block line, the post in the inside corner of
 * an L or T (the diagonal is no trough), or soil (the diagonal is a trough: the middle of a wide
 * bed). {@code gen_park_plantings.py} draws them. 256 states.</p>
 *
 * <p>Until 2026.12 a trough stored the axis it ran along (metadata 0 east-west, 1 north-south)
 * and joined only along it. That metadata is now ignored: an old trough loads as the one state
 * and takes its shape from its neighbours, so a run looks as it did, its end caps standing 1 px in
 * from the block line as its side walls always have, and old troughs laid side by side now join
 * into one bed.</p>
 *
 * @since 2026.10
 */
public class BlockPlanterTrough extends AbstractBlock implements ICsmPlanter,
    ICsmTileEntityProvider, ICsmTrafficPoleBystander {

  /**
   * Whether a trough joins troughs of the other material too (concrete to corten), each still
   * drawing its own. False joins only the same block. The one place that decides it.
   */
  public static final boolean JOINS_ANY_MATERIAL = true;

  /** The bed goes on into a trough to the north. */
  public static final PropertyBool NORTH = PropertyBool.create("north");
  public static final PropertyBool EAST = PropertyBool.create("east");
  public static final PropertyBool SOUTH = PropertyBool.create("south");
  public static final PropertyBool WEST = PropertyBool.create("west");
  /**
   * The north-east corner is inside the bed: north and east join and the cell diagonally to the
   * north-east is a trough too, so the corner is soil rather than an inside corner's post.
   */
  public static final PropertyBool NE = PropertyBool.create("ne");
  public static final PropertyBool SE = PropertyBool.create("se");
  public static final PropertyBool SW = PropertyBool.create("sw");
  public static final PropertyBool NW = PropertyBool.create("nw");

  private static final ThreadLocal<Object[]> PENDING = new ThreadLocal<>();

  private final String registryName;
  private final PlanterSoil soil;
  private final double height;

  /**
   * @param registryName its registry name
   * @param metal        corten steel (a metal sound) rather than concrete
   * @param height       its wall height in sixteenths
   * @param soil         the soil surface, in sixteenths
   * @param scale        the scale a plant is drawn at
   */
  public BlockPlanterTrough(String registryName, boolean metal, int height, float soil,
      float scale) {
    super(stash(registryName), metal ? SoundType.METAL : SoundType.STONE, "pickaxe", 0, 1.5F,
        3.0F, 0.0F, 0);
    this.registryName = registryName;
    this.soil = new PlanterSoil(soil, scale, null);
    this.height = height / 16.0;
    PENDING.remove();
    setDefaultState(blockState.getBaseState().withProperty(NORTH, false)
        .withProperty(EAST, false).withProperty(SOUTH, false).withProperty(WEST, false)
        .withProperty(NE, false).withProperty(SE, false).withProperty(SW, false)
        .withProperty(NW, false));
  }

  private static Material stash(String registryName) {
    PENDING.set(new Object[]{registryName});
    return Material.ROCK;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : (String) PENDING.get()[0];
  }

  // --- state ---

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmExtendedBlockState(this,
        new IProperty[]{NORTH, EAST, SOUTH, WEST, NE, SE, SW, NW}, Planters.UNLISTED);
  }

  /** Nothing is stored; the axis an old trough stored (0 or 1) is read as this one state. */
  @Override
  public int getMetaFromState(IBlockState state) {
    return 0;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState();
  }

  /**
   * Whether a trough joins the block {@code other}: any planter trough, or only this same block if
   * {@link #JOINS_ANY_MATERIAL} is false.
   */
  public boolean joinsTo(IBlockState other) {
    return JOINS_ANY_MATERIAL ? other.getBlock() instanceof BlockPlanterTrough
        : other.getBlock() == this;
  }

  private boolean joins(IBlockAccess world, BlockPos pos) {
    return joinsTo(world.getBlockState(pos));
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world, BlockPos pos) {
    boolean n = joins(world, pos.north());
    boolean e = joins(world, pos.east());
    boolean s = joins(world, pos.south());
    boolean w = joins(world, pos.west());
    // A corner's diagonal only counts where both sides beside it join: elsewhere it is drawn the
    // same either way, and leaving it false keeps the states a world reaches few.
    return state.withProperty(NORTH, n).withProperty(EAST, e).withProperty(SOUTH, s)
        .withProperty(WEST, w)
        .withProperty(NE, n && e && joins(world, pos.north().east()))
        .withProperty(SE, s && e && joins(world, pos.south().east()))
        .withProperty(SW, s && w && joins(world, pos.south().west()))
        .withProperty(NW, n && w && joins(world, pos.north().west()));
  }

  @Override
  @Nonnull
  public IBlockState getExtendedState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return Planters.extendedState(this, state, world, pos);
  }

  @Override
  public PlanterSoil getSoil(IBlockState state) {
    return soil;
  }

  // --- shape ---

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    // The walls stand 1 px in from the block line; on a side that joins, the bed runs to it.
    double in = 1 / 16.0;
    return new AxisAlignedBB(joins(source, pos.west()) ? 0 : in, 0,
        joins(source, pos.north()) ? 0 : in, joins(source, pos.east()) ? 1 : 1 - in, height,
        joins(source, pos.south()) ? 1 : 1 - in);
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
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return face == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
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
  public boolean canRenderInLayer(IBlockState state, BlockRenderLayer layer) {
    return Planters.drawsIn(layer);
  }

  // --- planting ---

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    return Planters.activate(world, pos, state, player, hand);
  }

  @Override
  public void onBlockHarvested(World world, BlockPos pos, IBlockState state,
      EntityPlayer player) {
    Planters.harvested(world, pos, player);
    super.onBlockHarvested(world, pos, state, player);
  }

  @Override
  public void breakBlock(World world, BlockPos pos, IBlockState state) {
    Planters.dropPlant(world, pos);
    super.breakBlock(world, pos, state);
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityPlanter.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityparkplanter";
  }

  @Override
  public TileEntity createNewTileEntity(World world, int meta) {
    return new TileEntityPlanter();
  }
}

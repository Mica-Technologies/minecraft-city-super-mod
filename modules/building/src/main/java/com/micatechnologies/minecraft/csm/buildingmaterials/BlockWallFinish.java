package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A wall finish hung on the face of any wall, as a blind hangs against a window: painted drywall,
 * ceramic wall tile, a fabric acoustic panel, beadboard or a wood slat wall. One class, constructed
 * by registry name ({@code wall_<kind>_<colour>}).
 *
 * <p>Its facing is the way to the wall, taken from the face it was placed against. Finishes of one
 * kind on the same wall join into one surface, and trim is drawn only where it belongs -- a tile's
 * bullnose cap and a beadboard's chair rail along the top course, an edge trim or an acoustic
 * panel's frame at the ends of the run -- from the joins, which are actual state (left and right
 * as seen from the room, facing the wall). The models come from
 * {@code dev-env-utils/scripts/gen_wall_finishes.py}.</p>
 *
 * <p>An inside corner. The cell in the corner hangs on one wall; when the run of the same finish
 * on the other wall reaches it, that is, the side of the corner cell is a wall and the cell next to
 * it along that wall holds the same finish facing it, the corner cell draws that run's last stretch
 * on its side as well ({@link End#CORNER}). Both runs count the corner as a join, so neither
 * draws an edge trim where it turns. A block draws only its own finish, so where the corner cell
 * holds a different one, it is the other run's last cell that reaches into the corner instead: it
 * carries its panel on into the corner cell, against its own wall, up to the face of the other
 * finish ({@link End#ABUT}, or {@link End#ABUT_THIN} against paint, which stands off the wall
 * less), and draws no edge trim there; the corner's own finish keeps its trim. All of this is
 * actual state: the facing is still the only thing stored.</p>
 *
 * <p>An outside corner. Where a wall ends, the same finish on its end face sits in the cell
 * diagonally round the corner from this one, facing the perpendicular way, and the cell between the
 * two (round the corner from both) is open. The two panels' ends then leave the corner's edge bare:
 * a column of the finish's depth just outside both cells. One of the pair draws it, so the two
 * never draw the same faces: the one with the corner on its left ({@link End#OUTER}, which reaches
 * the column into that open cell, cap and frame included); the other, with the corner on its
 * right, only runs on to the block line with no edge trim ({@link End#JOIN}), which is why
 * {@link #RIGHT} has no {@code outer} value.</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class BlockWallFinish extends AbstractBlock {

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  /** How the run ends, or goes on, past the left of this cell (seen from the room). */
  public static final PropertyEnum<End> LEFT = PropertyEnum.create("left", End.class);
  /**
   * How the run ends, or goes on, past the right of this cell (seen from the room). Never
   * {@link End#OUTER}: the left-hand finish of an outside corner draws it, this side joins.
   */
  public static final PropertyEnum<End> RIGHT = PropertyEnum.create("right", End.class,
      End.END, End.JOIN, End.CORNER, End.ABUT, End.ABUT_THIN);
  public static final PropertyBool UP = PropertyBool.create("up");
  public static final PropertyBool DOWN = PropertyBool.create("down");

  /**
   * What lies past one side of a finish: the end of the run, where the edge trim is drawn, or one
   * of the ways the run goes on.
   *
   * @since 2026.9
   */
  public enum End implements IStringSerializable {
    /** The run ends here; an edge trim is drawn. */
    END("end"),
    /** The next cell holds the same finish on the same wall, or is the corner that draws it. */
    JOIN("join"),
    /** This cell is an inside corner and draws the same finish's run on the wall on this side. */
    CORNER("corner"),
    /** The next cell is an inside corner holding a different finish; the panel reaches in to it. */
    ABUT("abut"),
    /** As {@link #ABUT}, against paint, which stands off its wall less. */
    ABUT_THIN("abut_thin"),
    /**
     * Left only: an outside corner, the same finish round it on the wall's end face; this cell
     * draws the corner column in the open cell between the two.
     */
    OUTER("outer");

    private final String name;

    End(String name) {
      this.name = name;
    }

    @Override
    @Nonnull
    public String getName() {
      return name;
    }
  }

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;
  /** How far it stands off the wall; SHARED with gen_wall_finishes.DEPTH. */
  private final AxisAlignedBB north;

  /**
   * Constructs a {@link BlockWallFinish}.
   *
   * @param registryName {@code wall_<kind>_<colour>}
   *
   * @since 1.0
   */
  public BlockWallFinish(String registryName) {
    super(pendingMaterial(registryName), sound(registryName),
        registryName.contains("tile") ? "pickaxe" : null, 0, 0.6F, 2F, 0F, 0);
    this.registryName = registryName;
    this.north = new AxisAlignedBB(0, 0, 0, 1, 1, depth(registryName) / 16.0);
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    PENDING_REGISTRY_NAME.remove();
  }

  private static Material pendingMaterial(String registryName) {
    PENDING_REGISTRY_NAME.set(registryName);
    if (registryName.contains("acoustic")) {
      return Material.CLOTH;
    }
    if (registryName.contains("tile")) {
      return Material.ROCK;
    }
    // Drywall comes off by hand, as clay does; rock would need a pickaxe to drop anything.
    return thin(registryName) ? Material.CLAY : Material.WOOD;
  }

  private static SoundType sound(String registryName) {
    if (registryName.contains("acoustic")) {
      return SoundType.CLOTH;
    }
    return registryName.contains("beadboard") || registryName.contains("slatwall")
        || registryName.contains("panel") ? SoundType.WOOD : SoundType.STONE;
  }

  /**
   * Paint and wallpaper: a coat on the drywall rather than a panel on it, standing off the wall
   * a quarter pixel, so a different finish meeting one in a corner stops at {@link End#ABUT_THIN}.
   */
  private static boolean thin(String registryName) {
    return registryName.contains("paint") || registryName.contains("wallpaper");
  }

  private static double depth(String registryName) {
    if (thin(registryName)) {
      return 0.25;
    }
    if (registryName.contains("panel")) {
      return 0.75;
    }
    if (registryName.contains("acoustic")) {
      return 1.5;
    }
    return registryName.contains("slatwall") ? 1.5 : 1.0;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, LEFT, RIGHT, UP, DOWN);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex();
  }

  /**
   * Against the wall it was placed on; placed on a floor or ceiling, against the wall the player
   * faces.
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    EnumFacing wall = facing.getAxis().isHorizontal() ? facing.getOpposite()
        : placer.getHorizontalFacing();
    return getDefaultState().withProperty(FACING, wall);
  }

  private boolean same(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    IBlockState other = world.getBlockState(pos);
    return other.getBlock() == this && other.getValue(FACING) == facing;
  }

  /** Whether the face of the block beside {@code pos} on {@code side} is a wall to hang on. */
  private static boolean wall(IBlockAccess world, BlockPos pos, EnumFacing side) {
    BlockPos at = pos.offset(side);
    return world.getBlockState(at).getBlockFaceShape(world, at, side.getOpposite())
        == BlockFaceShape.SOLID;
  }

  /**
   * Whether this finish, at {@code pos} on the wall {@code facing}, is in an inside corner with a
   * wall on {@code side}, and the same finish's run on that wall reaches it: the cell in front of
   * this one along that wall holds the same finish, facing that wall.
   */
  private boolean corner(IBlockAccess world, BlockPos pos, EnumFacing facing, EnumFacing side) {
    return wall(world, pos, side) && same(world, pos.offset(facing.getOpposite()), side);
  }

  /**
   * Whether the run this finish is in goes on past its {@code side}: the next cell holds the same
   * finish on the same wall, or is the inside corner at the end of the run: its finish hangs on
   * the wall that ends this run, and this wall reaches its cell, so it draws this run's last
   * stretch (the corner cell's own {@code corner} test, seen from here).
   */
  private boolean joins(IBlockAccess world, BlockPos pos, EnumFacing facing, EnumFacing side) {
    BlockPos next = pos.offset(side);
    return same(world, next, facing) || (same(world, next, side) && wall(world, next, facing));
  }

  /**
   * The different finish in the next cell past {@code side} when that cell is an inside corner:
   * one hung on the wall that ends this run, with this run's wall going on behind it; otherwise
   * null.
   */
  @Nullable
  private BlockWallFinish abuts(IBlockAccess world, BlockPos pos, EnumFacing facing,
      EnumFacing side) {
    BlockPos next = pos.offset(side);
    IBlockState other = world.getBlockState(next);
    if (other.getBlock() instanceof BlockWallFinish && other.getBlock() != this
        && other.getValue(FACING) == side && wall(world, next, facing)) {
      return (BlockWallFinish) other.getBlock();
    }
    return null;
  }

  /**
   * Whether this finish, at {@code pos} on the wall {@code facing}, turns an outside corner past
   * its {@code side}: the cell past that side is open, and the cell beyond it toward the wall (round
   * the wall's end) holds the same finish, hung on the wall's end face. Both finishes of the pair
   * ask about the same open cell, by its block alone, so they always agree.
   */
  private boolean outer(IBlockAccess world, BlockPos pos, EnumFacing facing, EnumFacing side) {
    BlockPos open = pos.offset(side);
    return !world.getBlockState(open).isFullCube()
        && same(world, open.offset(facing), side.getOpposite());
  }

  private End end(IBlockAccess world, BlockPos pos, EnumFacing facing, EnumFacing side) {
    if (corner(world, pos, facing, side)) {
      return End.CORNER;
    }
    if (joins(world, pos, facing, side)) {
      return End.JOIN;
    }
    BlockWallFinish other = abuts(world, pos, facing, side);
    if (other != null) {
      return thin(other.registryName) ? End.ABUT_THIN : End.ABUT;
    }
    if (outer(world, pos, facing, side)) {
      // The left-hand finish of the pair draws the corner; the right-hand one runs to it.
      return side == facing.rotateYCCW() ? End.OUTER : End.JOIN;
    }
    return End.END;
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess worldIn,
      @Nonnull BlockPos pos) {
    EnumFacing f = state.getValue(FACING);
    return state.withProperty(LEFT, end(worldIn, pos, f, f.rotateYCCW()))
        .withProperty(RIGHT, end(worldIn, pos, f, f.rotateY()))
        .withProperty(UP, same(worldIn, pos.up(), f))
        .withProperty(DOWN, same(worldIn, pos.down(), f));
  }

  // --- shape ------------------------------------------------------------------------------------

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return BlockGarageDoor.turn(north, state.getValue(FACING));
  }

  @Override
  @Nonnull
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
    return false;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }
}

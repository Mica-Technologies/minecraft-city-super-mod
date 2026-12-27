package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.api.CsmDoorControl;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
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
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The stacking pocket a {@link BlockFoldingGrille folding grille} folds away into (#426): a column
 * of these at an end of the grille's run, their mouth facing along it. Click it and its half of
 * the grille folds in or comes out; a redstone signal, or a linked wall control, moves the whole
 * run.
 *
 * <p>Stored: {@link #FACING}, the way the mouth faces (toward the grille), and {@link #MOVING},
 * set on the pocket block on the grille's bottom course while its half moves, which is what gives
 * that block its {@link TileEntityFoldingGrille}: the tile entity comes with the state and goes
 * with it, as a garage door's anchor's does.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockFoldingGrillePocket extends AbstractBlock implements ICsmTileEntityProvider,
    CsmDoorControl.Door {

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyBool MOVING = PropertyBool.create("moving");

  private static final Material POCKET_STEEL = new Material(MapColor.IRON);

  /** The pocket with its mouth to the north. SHARED with gen_folding_grilles.POCKET_HALF. */
  private static final AxisAlignedBB BOX_NORTH =
      new AxisAlignedBB(3.5 / 16.0, 0, 0, 12.5 / 16.0, 1, 1);
  private static final AxisAlignedBB BOX_EAST =
      new AxisAlignedBB(0, 0, 3.5 / 16.0, 1, 1, 12.5 / 16.0);

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  private final String registryName;

  /**
   * Constructs a {@link BlockFoldingGrillePocket}.
   *
   * @param registryName {@code folding_grille_pocket_<finish>}
   *
   * @since 1.0
   */
  public BlockFoldingGrillePocket(String registryName) {
    super(pendingMaterial(registryName), SoundType.METAL, "pickaxe", 0, 2F, 10F, 0F, 0);
    this.registryName = registryName;
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(MOVING, false));
    PENDING_REGISTRY_NAME.remove();
  }

  private static Material pendingMaterial(String registryName) {
    PENDING_REGISTRY_NAME.set(registryName);
    return POCKET_STEEL;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, MOVING);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(MOVING, (meta & 4) != 0);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(MOVING) ? 4 : 0);
  }

  /**
   * The mouth faces: the way the pocket below faces, if it is stacked on one; else a folding
   * grille beside it; else away from the wall it was placed against; else away from the player.
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    IBlockState below = worldIn.getBlockState(pos.down());
    EnumFacing f = null;
    if (below.getBlock() instanceof BlockFoldingGrillePocket) {
      f = below.getValue(FACING);
    }
    if (f == null) {
      for (EnumFacing h : EnumFacing.HORIZONTALS) {
        if (worldIn.getBlockState(pos.offset(h)).getBlock() instanceof BlockFoldingGrille) {
          f = h;
          break;
        }
      }
    }
    if (f == null) {
      f = facing.getAxis().isHorizontal() ? facing : placer.getHorizontalFacing().getOpposite();
    }
    return getDefaultState().withProperty(FACING, f);
  }

  /**
   * The bottom-course block of the grille this pocket's column folds, or null: the first block
   * of grille in front of the column's mouth, from the bottom of the column up.
   */
  @Nullable
  static BlockPos grilleOf(World world, BlockPos pos) {
    IBlockState state = world.getBlockState(pos);
    if (!(state.getBlock() instanceof BlockFoldingGrillePocket)) {
      return null;
    }
    EnumFacing f = state.getValue(FACING);
    BlockPos p = pos;
    for (int i = 0; i < BlockFoldingGrille.MAX_HEIGHT; i++) {
      IBlockState d = world.getBlockState(p.down());
      if (!(d.getBlock() instanceof BlockFoldingGrillePocket) || d.getValue(FACING) != f) {
        break;
      }
      p = p.down();
    }
    for (int i = 0; i < BlockFoldingGrille.MAX_HEIGHT; i++) {
      BlockPos q = p.up(i);
      IBlockState s = world.getBlockState(q);
      if (!(s.getBlock() instanceof BlockFoldingGrillePocket) || s.getValue(FACING) != f) {
        break;
      }
      IBlockState g = world.getBlockState(q.offset(f));
      if (g.getBlock() instanceof BlockFoldingGrille) {
        return ((BlockFoldingGrille) g.getBlock()).bottom(world, q.offset(f));
      }
    }
    return null;
  }

  /**
   * Its own half: the run the grille in front of it belongs to, and this column's pocket block on
   * that run's course.
   *
   * @return whether there was a grille to move
   */
  private boolean commandOwnHalf(World world, BlockPos pos) {
    BlockPos cell = grilleOf(world, pos);
    if (cell == null) {
      return false;
    }
    BlockFoldingGrille grille = (BlockFoldingGrille) world.getBlockState(cell).getBlock();
    BlockFoldingGrille.Run run = grille.run(world, cell);
    EnumFacing f = world.getBlockState(pos).getValue(FACING);
    BlockPos mine = cell.offset(f.getOpposite());
    if (!mine.equals(run.pocketA) && !mine.equals(run.pocketB)) {
      return false;
    }
    return grille.commandHalf(world, run, mine, BlockGarageDoor.Command.TOGGLE);
  }

  private boolean commandRun(World world, BlockPos pos, BlockGarageDoor.Command command) {
    BlockPos cell = grilleOf(world, pos);
    if (cell == null) {
      return false;
    }
    return ((BlockFoldingGrille) world.getBlockState(cell).getBlock())
        .commandRun(world, cell, command);
  }

  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    if (playerIn.isSneaking()) {
      return hand == EnumHand.MAIN_HAND && GarageDoorLinks.finish(playerIn, worldIn, pos);
    }
    if (hand != EnumHand.MAIN_HAND) {
      return true;
    }
    if (!worldIn.isRemote && !commandOwnHalf(worldIn, pos)) {
      playerIn.sendStatusMessage(
          new TextComponentTranslation("gui.csm.folding_grille.no_pocket"), true);
    }
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (!worldIn.isRemote && DoorPower.look(worldIn, pos, () -> device(worldIn, pos))
        == CsmRedstoneEdge.Change.RISING) {
      commandRun(worldIn, pos, BlockGarageDoor.Command.TOGGLE);
    }
  }

  /** Every block that can take the signal of the run this pocket's grille belongs to. */
  private static List<BlockPos> device(World world, BlockPos pos) {
    BlockPos cell = grilleOf(world, pos);
    if (cell != null) {
      return ((BlockFoldingGrille) world.getBlockState(cell).getBlock()).device(world, cell);
    }
    List<BlockPos> out = new ArrayList<>();
    addColumn(world, pos, out);
    return out;
  }

  /** Adds the pocket at {@code pos} and those of its column above and below it to {@code out}. */
  static void addColumn(World world, BlockPos pos, List<BlockPos> out) {
    EnumFacing f = world.getBlockState(pos).getValue(FACING);
    out.add(pos);
    for (EnumFacing way : new EnumFacing[]{EnumFacing.UP, EnumFacing.DOWN}) {
      for (int i = 1; i < BlockFoldingGrille.MAX_HEIGHT; i++) {
        BlockPos p = pos.offset(way, i);
        IBlockState s = world.getBlockState(p);
        if (!(s.getBlock() instanceof BlockFoldingGrillePocket) || s.getValue(FACING) != f) {
          break;
        }
        out.add(p);
      }
    }
  }

  @Override
  public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
    super.onBlockAdded(worldIn, pos, state);
    DoorPower.placed(worldIn, pos);
  }

  /**
   * Breaking a pocket while its half moves ends the move at once, so nothing is left moving with
   * no one to finish it.
   *
   * @since 1.0
   */
  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    DoorPower.forget(worldIn, pos);
    if (state.getValue(MOVING)) {
      TileEntity te = worldIn.getTileEntity(pos);
      if (te instanceof TileEntityFoldingGrille) {
        ((TileEntityFoldingGrille) te).finishNow();
      }
    }
    super.breakBlock(worldIn, pos, state);
  }

  // --- the door controls --------------------------------------------------------------------------

  @Override
  public BlockPos doorKey(World world, BlockPos pos) {
    return pos;
  }

  @Override
  public void doorCommand(World world, BlockPos key, CsmDoorControl.Command command) {
    commandRun(world, key, BlockGarageDoor.Command.valueOf(command.name()));
  }

  @Override
  public boolean isLockable() {
    return false;
  }

  // --- tile entity: only while its half moves -----------------------------------------------------

  @Override
  public boolean hasTileEntity(IBlockState state) {
    return state.getValue(MOVING);
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World worldIn, int meta) {
    return (meta & 4) != 0 ? new TileEntityFoldingGrille() : null;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityFoldingGrille.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityfoldinggrille";
  }

  // --- shape --------------------------------------------------------------------------------------

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return state.getValue(FACING).getAxis() == EnumFacing.Axis.Z ? BOX_NORTH : BOX_EAST;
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
    return BlockRenderLayer.SOLID;
  }
}

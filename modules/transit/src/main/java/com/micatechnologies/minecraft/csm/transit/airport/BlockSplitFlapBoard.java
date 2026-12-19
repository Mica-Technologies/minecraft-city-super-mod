package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.Csm;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.transit.panel.CellPanel;
import com.micatechnologies.minecraft.csm.transit.platform.BlockPlatformFixture;
import java.util.function.BiConsumer;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A split-flap (Solari) board for a period airport or station (issue #436): a black housing of
 * flaps, a character to a flap, that turn when what the board says changes. Built to size from
 * cells placed side by side and stacked, all facing the same way, from one cell up to
 * {@value #MAX_WIDTH} wide and {@value #MAX_HEIGHT} tall, as the large flight board is
 * ({@link CellPanel}): the bottom-left cell as read is the controller, its renderer
 * ({@link TileEntitySplitFlapBoardRenderer}) draws the letters across the whole board, and a
 * board with nothing behind it hangs on rods from the ceiling.
 *
 * <p>The flaps are one size, so a wider and taller board has more of them (6 by 4 on one block,
 * 57 by 22 on the largest; {@link SplitFlapText#cols}). The three boards are this class and do not join
 * each other: departures and arrivals list {@link FlightSchedule}, and the gate board is a strip
 * of one row along the top of its block, joining only sideways, that shows the next flight
 * from one gate. Any of them shows rows of its own instead once it is given some
 * (the editor, an empty-handed click; or {@code /blockdata}, see
 * {@link TileEntitySplitFlapBoard}).</p>
 *
 * <p>The model comes from {@code dev-env-utils/scripts/gen_transit_airport.py}'s
 * {@code split_flap()}: a black slab with a frame on the board's outer edges only
 * ({@code edge_*}, actual state). The flaps and their letters are the renderer's.</p>
 *
 * @since 2026.12
 */
public class BlockSplitFlapBoard extends BlockPlatformFixture implements ICsmTileEntityProvider {

  /** The widest board, in blocks. */
  public static final int MAX_WIDTH = 8;
  /** The tallest board, in blocks. */
  public static final int MAX_HEIGHT = 5;

  /**
   * A gate board's height, in sixteenths: a strip of one row of flaps along the top of its
   * block, so it meets rods from a ceiling and sits under a soffit.
   */
  public static final float STRIP_HEIGHT = 5.4f;

  /** The editor's GUI id; ids are global across the mod. */
  public static final int GUI_ID = 81;

  /** No cell of the board to the reader's left: the frame runs down this side. */
  public static final PropertyBool EDGE_LEFT = BlockFlightBoardLarge.EDGE_LEFT;
  public static final PropertyBool EDGE_RIGHT = BlockFlightBoardLarge.EDGE_RIGHT;
  public static final PropertyBool EDGE_TOP = BlockFlightBoardLarge.EDGE_TOP;
  public static final PropertyBool EDGE_BOTTOM = BlockFlightBoardLarge.EDGE_BOTTOM;

  private final int kind;

  /**
   * Constructs a board.
   *
   * @param registryName its registry name
   * @param kind         {@link SplitFlapText#DEPARTURES}, {@link SplitFlapText#ARRIVALS} or
   *                     {@link SplitFlapText#GATE}
   */
  public BlockSplitFlapBoard(String registryName, int kind) {
    super(registryName, kind == SplitFlapText.GATE
        ? new double[]{0, 16 - STRIP_HEIGHT, 12.4, 16, 16, 16}
        : new double[]{0, 0, 12.4, 16, 16, 16});
    this.kind = kind;
    setDefaultState(getDefaultState().withProperty(EDGE_LEFT, true)
        .withProperty(EDGE_RIGHT, true).withProperty(EDGE_TOP, true)
        .withProperty(EDGE_BOTTOM, true));
  }

  /** Which board this is, as {@link SplitFlapText}'s kinds. */
  public int getKind() {
    return kind;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, EDGE_LEFT, EDGE_RIGHT, EDGE_TOP,
        EDGE_BOTTOM);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    CellPanel.noteActualState(world);
    EnumFacing facing = state.getValue(FACING);
    EnumFacing left = CellPanel.leftOf(facing);
    boolean strip = kind == SplitFlapText.GATE;
    return state
        .withProperty(EDGE_LEFT, !CellPanel.joins(world, pos.offset(left), this, facing))
        .withProperty(EDGE_RIGHT,
            !CellPanel.joins(world, pos.offset(left.getOpposite()), this, facing))
        .withProperty(EDGE_TOP, strip || !CellPanel.joins(world, pos.up(), this, facing))
        .withProperty(EDGE_BOTTOM,
            strip || !CellPanel.joins(world, pos.down(), this, facing));
  }

  /**
   * The controller of the board a cell is in: its bottom-left cell as read, or a gate strip's
   * leftmost.
   *
   * @param world the world
   * @param pos   any cell of the board
   * @param state its state
   *
   * @return the controller's position
   */
  public static BlockPos controllerOf(IBlockAccess world, BlockPos pos, IBlockState state) {
    if (((BlockSplitFlapBoard) state.getBlock()).kind != SplitFlapText.GATE) {
      return CellPanel.controllerOf(world, pos, state, MAX_WIDTH, MAX_HEIGHT);
    }
    EnumFacing facing = state.getValue(FACING);
    EnumFacing left = CellPanel.leftOf(facing);
    BlockPos at = pos;
    for (int i = 0; i < MAX_WIDTH * 4
        && CellPanel.joins(world, at.offset(left), state.getBlock(), facing); i++) {
      at = at.offset(left);
    }
    return at;
  }

  /**
   * Visits the tile entity of every cell of the board a cell is in.
   *
   * @param world   the world
   * @param pos     any cell of the board
   * @param visitor given each cell's position and tile entity (which may be null)
   */
  public static void forEachCell(World world, BlockPos pos,
      BiConsumer<BlockPos, TileEntity> visitor) {
    IBlockState state = world.getBlockState(pos);
    if (!(state.getBlock() instanceof BlockSplitFlapBoard)) {
      return;
    }
    if (((BlockSplitFlapBoard) state.getBlock()).kind != SplitFlapText.GATE) {
      CellPanel.forEachCell(world, pos, MAX_WIDTH, MAX_HEIGHT, visitor);
      return;
    }
    EnumFacing facing = state.getValue(FACING);
    EnumFacing right = CellPanel.leftOf(facing).getOpposite();
    BlockPos controller = controllerOf(world, pos, state);
    int width = CellPanel.widthFrom(world, controller, state.getBlock(), facing, MAX_WIDTH);
    for (int col = 0; col < width; col++) {
      BlockPos at = controller.offset(right, col);
      visitor.accept(at, world.getTileEntity(at));
    }
  }

  /**
   * A cell added to a board takes the board's settings, wherever it lands in it and whether a
   * player or a command put it there (a command never reaches {@code onBlockPlacedBy}).
   */
  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (world.isRemote) {
      return;
    }
    EnumFacing facing = state.getValue(FACING);
    EnumFacing left = CellPanel.leftOf(facing);
    BlockPos[] beside = kind == SplitFlapText.GATE
        ? new BlockPos[]{pos.offset(left), pos.offset(left.getOpposite())}
        : new BlockPos[]{pos.offset(left), pos.offset(left.getOpposite()), pos.down(),
            pos.up()};
    for (BlockPos at : beside) {
      if (CellPanel.joins(world, at, this, facing)) {
        TileEntity own = world.getTileEntity(pos);
        if (!(own instanceof TileEntitySplitFlapBoard)) {
          return;
        }
        TileEntity te = world.getTileEntity(at);
        if (te instanceof TileEntitySplitFlapBoard) {
          ((TileEntitySplitFlapBoard) own).copyFrom((TileEntitySplitFlapBoard) te);
          return;
        }
      }
    }
  }

  /** An empty-handed click on any cell opens the board's editor, on its controller. */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (world.isRemote) {
      BlockPos controller = controllerOf(world, pos, state);
      player.openGui(Csm.instance, GUI_ID, world, controller.getX(), controller.getY(),
          controller.getZ());
    }
    return true;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntitySplitFlapBoard.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitysplitflapboard";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntitySplitFlapBoard();
  }
}

package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import com.micatechnologies.minecraft.csm.venues.BlockVenueUnit;
import com.micatechnologies.minecraft.csm.venues.IVenueUnitListener;
import com.micatechnologies.minecraft.csm.venues.VenuesGuiProvider;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * A scoreboard unit with a game clock: a sneaking empty-handed click starts or stops it, as does
 * redstone at any of its cells, and any other click opens its editor.
 *
 * @since 2026.12
 */
public abstract class AbstractBlockClockBoard extends BlockVenueUnit
    implements ICsmTileEntityProvider, IVenueUnitListener {

  private final int guiId;

  /**
   * Constructs a board.
   *
   * @param registryName its registry name
   * @param hung         whether its item hangs it from the block above its top layer
   * @param cells        its footprint after the master
   * @param boxes        its boxes
   * @param guiId        its editor's id in {@link VenuesGuiProvider}
   */
  protected AbstractBlockClockBoard(String registryName, boolean hung, int[] cells,
      int[] boxes, int guiId) {
    super(registryName, hung, cells, boxes);
    this.guiId = guiId;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND) {
      return true;
    }
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof AbstractClockBoardTile)) {
      return false;
    }
    if (player.isSneaking() && player.getHeldItem(hand).isEmpty()) {
      if (!world.isRemote) {
        AbstractClockBoardTile board = (AbstractClockBoardTile) te;
        boolean running = board.toggleClock();
        player.sendStatusMessage(running
            ? new TextComponentTranslation("csm.venues.scoreboard.running")
            : new TextComponentTranslation("csm.venues.scoreboard.stopped",
                board.clockText(world.getTotalWorldTime(), 0)), true);
      }
      return true;
    }
    if (world.isRemote) {
      VenuesGuiProvider.open(player, world, pos, guiId);
    }
    return true;
  }

  @Override
  public void onUnitNeighborChanged(World world, BlockPos master, IBlockState state,
      BlockPos cell) {
    TileEntity te = world.getTileEntity(master);
    if (te instanceof AbstractClockBoardTile) {
      AbstractClockBoardTile board = (AbstractClockBoardTile) te;
      board.redstone(isUnitPowered(world, master, state, cell, board.isPowered()));
    }
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, blockIn, fromPos);
    if (!world.isRemote) {
      onUnitNeighborChanged(world, pos, state, pos);
    }
  }
}

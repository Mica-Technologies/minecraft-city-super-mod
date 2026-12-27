package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.transit.AbstractTileEntityBankBoard;
import net.minecraft.block.Block;

/**
 * A flight information board's tile entity. It saves nothing: what a board lists follows from
 * the world's clock, and which page of the list it shows from where it stands in its bank
 * ({@link AbstractTileEntityBankBoard}); each page is {@link TileEntityFlightBoardRenderer#ROWS}
 * flights.
 *
 * @since 2026.9
 */
public class TileEntityFlightBoard extends AbstractTileEntityBankBoard {

  private boolean arrivals;

  /**
   * Client only, never saved: the rows last drawn, and the version of them the board's text list
   * was compiled for ({@link TileEntityFlightBoardRenderer}).
   */
  final transient FlightBoardPage clientPage = new FlightBoardPage();
  transient int clientCompiledVersion;

  @Override
  protected boolean isBoard(Block block) {
    return block instanceof BlockFlightBoard;
  }

  @Override
  protected void onBankLookedUp(Block block, int width, int above) {
    arrivals = ((BlockFlightBoard) block).isArrivals();
  }

  /** Whether the board lists arrivals, as last looked up. */
  public boolean isArrivals() {
    return arrivals;
  }

  @Override
  protected void releaseLists() {
    TileEntityFlightBoardRenderer.release(pos);
  }
}

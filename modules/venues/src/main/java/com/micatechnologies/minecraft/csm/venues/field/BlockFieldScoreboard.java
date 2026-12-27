package com.micatechnologies.minecraft.csm.venues.field;

import com.micatechnologies.minecraft.csm.venues.BlockVenueUnit;
import com.micatechnologies.minecraft.csm.venues.VenuesGuiProvider;
import com.micatechnologies.minecraft.csm.venues.av.AbstractBlockClockBoard;
import com.micatechnologies.minecraft.csm.venues.av.TileEntityScoreboard;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.world.World;

/**
 * A football or soccer scoreboard ({@code football_scoreboard}, {@code soccer_scoreboard}): a
 * board 12 blocks wide and 5 tall on two legs 3 tall, the ballpark line score's casing. A
 * {@link BlockVenueUnit}: the master is the left leg's foot, looking at the board (it reaches a
 * block to the master's left and ten to its right). The casing is baked; what the board shows is
 * {@link TileEntityFieldScoreboardRenderer}'s.
 *
 * <p>A click opens the venue text editor; a sneak-click with an empty hand starts or stops the
 * clock, and so does a rising redstone edge at any of its cells. Metadata is the facing, towards
 * the reader.</p>
 *
 * @since 2026.10
 */
public class BlockFieldScoreboard extends AbstractBlockClockBoard {

  private final boolean soccer;

  /**
   * Constructs a board.
   *
   * @param registryName its registry name
   * @param soccer       the soccer board rather than the football one
   * @param cells        its footprint after the master
   * @param boxes        its boxes
   */
  public BlockFieldScoreboard(String registryName, boolean soccer, int[] cells, int[] boxes) {
    super(registryName, false, cells, boxes, VenuesGuiProvider.TEXT_GUI_ID);
    this.soccer = soccer;
  }

  /** The soccer board rather than the football one. */
  public boolean isSoccer() {
    return soccer;
  }

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.SOLID;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityFieldScoreboard.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityfieldscoreboard";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityFieldScoreboard();
  }

  /** The clock as the board shows it, for a message. */
  static String clock(int tenths, boolean soccer) {
    if (soccer) {
      int s = Math.max(0, tenths) / 10;
      return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }
    return TileEntityScoreboard.clockText(tenths);
  }
}

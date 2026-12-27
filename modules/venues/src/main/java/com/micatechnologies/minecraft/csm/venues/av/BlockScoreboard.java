package com.micatechnologies.minecraft.csm.venues.av;

import com.micatechnologies.minecraft.csm.venues.BlockVenueUnit;
import com.micatechnologies.minecraft.csm.venues.VenuesGuiProvider;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * The centre-hung scoreboard ({@code centre_hung_scoreboard}, {@code _small}): four screens, two
 * long and two short, between an LED ring above and one below, hung from the truss or ceiling
 * over the middle of the floor. A hung {@link BlockVenueUnit}: its master is the middle cell of
 * the bottom layer, its parts the shell's cells ({@link ScoreboardSize}), and its baked OBJ
 * draws the casing, the rings and the dark screens. What the screens show is
 * {@link TileEntityScoreboardRenderer}'s.
 *
 * <p>A click anywhere on the board opens its screen editor; a sneak-click with an empty hand
 * starts or stops the clock, as does a redstone pulse at any of its cells. Metadata is the
 * facing: the long faces look north and south at facing north or south.</p>
 *
 * @since 2026.10
 */
public class BlockScoreboard extends AbstractBlockClockBoard {

  private final ScoreboardSize size;

  /**
   * Constructs a scoreboard.
   *
   * @param registryName its registry name
   * @param size         its size
   */
  public BlockScoreboard(String registryName, ScoreboardSize size) {
    super(registryName, true, BlockVenueUnit.cellsOf(size.boxes), size.boxes,
        VenuesGuiProvider.SCOREBOARD_GUI_ID);
    this.size = size;
  }

  /** The board's size. */
  public ScoreboardSize getSize() {
    return size;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityScoreboard.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityvenuescoreboard";
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World world, int meta) {
    return new TileEntityScoreboard();
  }
}

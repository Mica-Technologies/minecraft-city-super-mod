package com.micatechnologies.minecraft.csm.roadpaint;

/**
 * The run of a road paint line across the block grid: straight, or slanted at 1:N.
 *
 * <p>A slant of 1:N is laid in <em>units</em> of N cells. A unit crosses one column of the grid
 * from one side to the other over its N cells, and the next unit carries on one column over.
 * Every cell of a unit is its own model, picked by the cell index in the block's metadata (see
 * {@link RoadPaintShape} for the bit layout, which is a contract with world generators and must
 * not change).</p>
 *
 * <p>1:8 has eight cells, which with the drift and axis flags is one bit more than metadata
 * holds, so it is two blocks: one running along X and one along Z.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public enum RoadPaintSlope {

  /** A straight line along one axis, centred in its cell. */
  STRAIGHT("straight", 1, 0, null),

  /** A 45 degree line, corner to corner of one cell. */
  SLANT_1X1("1x1", 1, 0, null),

  /** A 1:2 slant (26.6 degrees off the grid), two cells per unit. */
  SLANT_1X2("1x2", 2, 1, null),

  /** A 1:3 slant (18.4 degrees), three cells per unit. */
  SLANT_1X3("1x3", 3, 2, null),

  /** A 1:4 slant (14.0 degrees), four cells per unit. */
  SLANT_1X4("1x4", 4, 2, null),

  /** A 1:8 slant (7.1 degrees) running along X, eight cells per unit. */
  SLANT_1X8_X("1x8_x", 8, 3, Boolean.TRUE),

  /** A 1:8 slant (7.1 degrees) running along Z, eight cells per unit. */
  SLANT_1X8_Z("1x8_z", 8, 3, Boolean.FALSE);

  private final String token;
  private final int cells;
  private final int cellBits;
  private final Boolean fixedAlongX;

  RoadPaintSlope(String token, int cells, int cellBits, Boolean fixedAlongX) {
    this.token = token;
    this.cells = cells;
    this.cellBits = cellBits;
    this.fixedAlongX = fixedAlongX;
  }

  /**
   * Gets the slope's token in registry names, e.g. {@code 1x2}.
   *
   * @return the token
   */
  public String getToken() {
    return token;
  }

  /**
   * Gets how many cells one unit of the line covers.
   *
   * @return the cell count, 1 for straight and 1:1
   */
  public int getCells() {
    return cells;
  }

  /**
   * Gets how many low bits of the metadata hold the cell index.
   *
   * @return the bit count
   */
  public int getCellBits() {
    return cellBits;
  }

  /**
   * Gets whether this slope's blocks always run along X (or always along Z), in which case the
   * metadata carries no axis flag; {@code null} when the metadata carries one.
   *
   * @return the fixed axis, or {@code null}
   */
  public Boolean getFixedAlongX() {
    return fixedAlongX;
  }

  /**
   * Gets whether a straight line continues this slant without a jog: a straight centred in its
   * cell meets the slant where the slant crosses the middle of the column, which is a cell
   * boundary only when the unit has an even number of cells.
   *
   * @return the cell the slant continues a straight from, or {@code -1} if there is none
   */
  public int getMiddleCell() {
    return this != STRAIGHT && cells % 2 == 0 ? cells / 2 : -1;
  }
}

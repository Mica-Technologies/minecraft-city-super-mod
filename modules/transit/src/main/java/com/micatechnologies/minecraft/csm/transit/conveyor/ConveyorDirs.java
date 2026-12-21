package com.micatechnologies.minecraft.csm.transit.conveyor;

/**
 * The four horizontal directions as the conveyor logic counts them, which is how
 * {@code EnumFacing.getHorizontalIndex} counts them: south 0, west 1, north 2, east 3. Kept as
 * plain ints so the transport and routing code runs (and is tested) without a world.
 *
 * @since 2026.12
 */
public final class ConveyorDirs {

  public static final int SOUTH = 0;
  public static final int WEST = 1;
  public static final int NORTH = 2;
  public static final int EAST = 3;

  /** No direction: an item a cell holds where it is. */
  public static final int NONE = -1;

  private static final int[] DX = {0, -1, 0, 1};
  private static final int[] DZ = {1, 0, -1, 0};

  private ConveyorDirs() {
  }

  public static int dx(int dir) {
    return DX[dir];
  }

  public static int dz(int dir) {
    return DZ[dir];
  }

  public static int opposite(int dir) {
    return (dir + 2) & 3;
  }

  /** The direction on the left of someone looking {@code dir} (north's left is west). */
  public static int left(int dir) {
    return (dir + 3) & 3;
  }

  /** The direction on the right of someone looking {@code dir} (north's right is east). */
  public static int right(int dir) {
    return (dir + 1) & 3;
  }

  public static boolean valid(int dir) {
    return dir >= 0 && dir < 4;
  }
}

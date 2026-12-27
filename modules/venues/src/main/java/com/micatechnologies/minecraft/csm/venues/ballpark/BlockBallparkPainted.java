package com.micatechnologies.minecraft.csm.venues.ballpark;

import com.micatechnologies.minecraft.csm.venues.arena.BlockPaintedFloor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;

/**
 * A ballpark field cell that shows its piece of a picture laid out round an anchor
 * ({@code ballpark_painted}): the arena's painted floor for a diamond. It looks round itself,
 * nearest ring first, for an {@link IBallparkAnchor} of its family on the same level, works out
 * where it sits in that anchor's frame (cells to its right, cells forward) and shows the picture
 * there, turned with the anchor and, for a third base side twin, mirrored. Where two anchors
 * could reach, the nearest that draws something at that cell wins; every picture is cut from one
 * drawing of the field, so any of them shows the same thing. With nothing drawn it is plain
 * infield clay.
 *
 * <p>Nothing is stored: metadata is always 0. Both properties are actual state: {@code cell}
 * (the picture, a mirrored one being a cell of its own) and {@code rot} (0 to 3, the anchor's
 * facing as quarter turns from north).</p>
 *
 * <p>The search reads at most {@code (2r + 1)^2} blocks (r is 7 on the field, 3 on the mound)
 * and only when the block's chunk section is drawn: lay these only where a marking is.</p>
 *
 * @since 2026.10
 */
public class BlockBallparkPainted extends BlockPaintedFloor {

  private final BallparkFamily family;

  /**
   * Constructs a painted field block.
   *
   * @param registryName its registry name
   * @param family       the pictures it shows
   */
  public BlockBallparkPainted(String registryName, BallparkFamily family) {
    this(registryName, family, Surface.CLAY);
  }

  /**
   * Constructs a painted field block of a surface.
   *
   * @param registryName its registry name
   * @param family       the pictures it shows
   * @param surface      what it is made of
   */
  protected BlockBallparkPainted(String registryName, BallparkFamily family, Surface surface) {
    super(registryName, surface, family.cells, family.radius);
    this.family = family;
  }

  @Override
  protected EnumFacing anchorFacing(IBlockState state) {
    if (!(state.getBlock() instanceof IBallparkAnchor)) {
      return null;
    }
    IBallparkAnchor anchor = (IBallparkAnchor) state.getBlock();
    return anchor.family() == family ? anchor.pictureFacing(state) : null;
  }

  @Override
  protected int pictureAt(IBlockState state, int i, int j) {
    IBallparkAnchor anchor = (IBallparkAnchor) state.getBlock();
    return family.cellAt(anchor.kindIndex(state), i, j, anchor.third());
  }
}

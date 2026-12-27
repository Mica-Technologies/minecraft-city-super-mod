package com.micatechnologies.minecraft.csm.venues.arena;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;

/**
 * A floor block that shows its piece of a marking laid out round an anchor
 * ({@code rink_ice_painted}, {@code court_painted}): it looks round itself, nearest ring first,
 * for the family's {@link BlockArenaFloorAnchor} on the same level, works out where it sits in
 * that anchor's frame (cells to its right, cells forward) and shows the picture there, turned
 * with the anchor. Where two anchors' pictures could reach, the nearest anchor with something
 * drawn at that cell wins; with nothing drawn it is plain ice or maple (turned with the nearest
 * anchor, so the maple's boards keep running the court's length).
 *
 * <p>Nothing is stored: metadata is always 0. A builder fills an area round an anchor with
 * these, by hand or by {@code /fill}, and the circle, crease or key appears; the anchor's own
 * cell is the anchor. Both properties are actual state: {@code cell} (the picture, 0 plain) and
 * {@code rot} (0 to 3, the anchor's facing as quarter turns from north).</p>
 *
 * <p>The search reads at most {@code (2r + 1)^2} blocks (r is 6 on the rink and 9 on the
 * court) and only when the block's section is drawn, so fill only where a marking is: a whole
 * rink of these would cost a chunk rebuild far more than plain ice.</p>
 *
 * @since 2026.10
 */
public class BlockArenaFloorPainted extends BlockPaintedFloor {

  private final ArenaFloorFamily family;

  /**
   * Constructs a painted floor block.
   *
   * @param registryName its registry name
   * @param family       the markings it shows
   */
  public BlockArenaFloorPainted(String registryName, ArenaFloorFamily family) {
    super(registryName, "ice".equals(family.key) ? Surface.ICE : Surface.WOOD, family.cells,
        family.radius);
    this.family = family;
  }

  @Override
  protected EnumFacing anchorFacing(IBlockState state) {
    return state.getBlock() instanceof BlockArenaFloorAnchor
        && ((BlockArenaFloorAnchor) state.getBlock()).family() == family
        ? state.getValue(BlockArenaFloorAnchor.FACING) : null;
  }

  @Override
  protected int pictureAt(IBlockState anchor, int i, int j) {
    int c = family.cellAt(anchor.getValue(BlockArenaFloorAnchor.KIND), i, j);
    return c == 0 ? -1 : c;
  }
}

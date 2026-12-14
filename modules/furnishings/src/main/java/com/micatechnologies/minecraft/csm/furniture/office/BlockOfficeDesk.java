package com.micatechnologies.minecraft.csm.furniture.office;

import com.micatechnologies.minecraft.csm.codeutils.CsmRunCorners;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenCorner;
import com.micatechnologies.minecraft.csm.furniture.residential.BlockKitchenRun;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenFront;
import com.micatechnologies.minecraft.csm.furniture.residential.KitchenLine;

/**
 * An office desk, plain or with a drawer pedestal ({@code gen_furniture_office.py}). Desks join
 * left and right into one desktop, a T-leg only where the run stops, and turn L and T corners by
 * themselves as stairs do (#428): its one {@link #SHAPE} property (actual state, never stored,
 * worked out by {@link CsmRunCorners}) says whether it is a straight piece, where its run stops,
 * and which corner it turns. A desk with another behind it facing across it is an outside
 * corner, the desktop and the rail under its front wrapping round the outside of the L over a
 * corner leg; one with another in front facing across it is an inside corner, the L-desk
 * corner's blind corner. Two desks back to back, or side by side facing opposite ways, stay two
 * desks.
 *
 * <p>Any desk joins any other, plain or with a pedestal, whatever its laminate (the
 * {@link KitchenLine#DESK} line of {@link BlockKitchenRun}, the cornering kitchen cabinets' class,
 * whose rules it shares); a corner is the plain desk's, the pedestal staying on the straight
 * blocks. The hand-placed L-desk corner ({@code office_desk_corner_*}, a
 * {@link BlockKitchenCorner} of {@link KitchenLine#DESK}) still turns a run of its own laminate: a
 * desk beside one that takes its run counts that side as joined, so draws no T-leg against it,
 * and takes the corner's run in turn. Only the facing is stored, as it was when desks were plain
 * kitchen-line cabinets with left and right joins, so a world saved then loads unchanged.</p>
 *
 * @since 2026.12
 */
public class BlockOfficeDesk extends BlockKitchenRun {

  /** Its box facing north, in sixteenths: the whole block to the desktop. */
  private static final int[] BOX = {0, 0, 0, 16, 12, 16};

  /**
   * Constructs a desk.
   *
   * @param registryName its registry name, ending in its laminate
   * @param slots        how many slots it holds, a multiple of nine, or zero
   * @param front        what it opens with
   */
  public BlockOfficeDesk(String registryName, int slots, KitchenFront front) {
    super(registryName, BOX, KitchenLine.DESK, slots, front);
  }
}

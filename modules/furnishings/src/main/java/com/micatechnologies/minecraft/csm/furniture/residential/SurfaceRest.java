package com.micatechnologies.minecraft.csm.furniture.residential;

import com.micatechnologies.minecraft.csm.furniture.market.BlockMarketRun;
import com.micatechnologies.minecraft.csm.furniture.office.BlockReceptionDesk;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * What a small piece set on top of other furniture stands on, which decides how far below its
 * own block it is drawn: a kitchen countertop's top is at 14.5 sixteenths, a dining table's at
 * 12, so a toaster or a plate on one drops that far to sit on it instead of hovering over it.
 * {@code gen_furniture_appliances.py} draws each countertop piece once per rest, moved down by
 * {@link #getDrop()}; the piece's box moves with it.
 *
 * @since 2026.9
 */
public enum SurfaceRest implements IStringSerializable {
  /** The floor, or anything full height: no drop. */
  FLOOR(0),
  /**
   * A kitchen countertop, an island, the range, the dishwasher, the chest freezer's lid, a
   * bathroom vanity, the washing machine and dryer, the ironing board, a checkout's belt and
   * scanner counters, a store's self-serve coffee bar.
   */
  COUNTER(1.5),
  /** A sideboard, a dresser. */
  SIDEBOARD(2),
  /**
   * A dining table, a cafe table, a desk, an office desk, a conference table, a checkout's
   * bagging end, the AV cart, a cafeteria table, a reception desk's work surface.
   */
  TABLE(4),
  /** A side table, a nightstand. */
  SIDE_TABLE(7),
  /** A TV stand. */
  TV_STAND(8),
  /** A coffee table, a blanket chest. */
  COFFEE_TABLE(9);

  private final double drop;

  SurfaceRest(double drop) {
    this.drop = drop;
  }

  /**
   * How far below its block the piece is drawn, in sixteenths.
   *
   * @return the drop
   */
  public double getDrop() {
    return drop;
  }

  /**
   * What the piece at {@code pos} stands on.
   *
   * @param world the world
   * @param pos   the piece
   *
   * @return its rest
   */
  public static SurfaceRest under(IBlockAccess world, BlockPos pos) {
    IBlockState below = world.getBlockState(pos.down());
    Block block = below.getBlock();
    if (block instanceof BlockKitchenCabinet) {
      switch (((BlockKitchenCabinet) block).getLine()) {
        case WALL:
          return FLOOR;
        case DESK:
          // Office desks, their pedestals and the L-desk corner: a table's height.
          return TABLE;
        case RECEPTION:
          // The reception desk's transaction counter is a block high, but what is set on it
          // goes where a front desk keeps its computer and phone, on the receptionist's work
          // surface behind the counter, at a desk's height; a block is one place, so a piece
          // set over the counter's strip goes there too. The service desk and the pharmacy
          // counters, drawn from the same parts, keep what is set on them on the counter top,
          // where a customer hands it over.
          return block instanceof BlockReceptionDesk ? TABLE : FLOOR;
        default:
          return COUNTER;
      }
    }
    if (block instanceof BlockMarketRun) {
      // The checkout lane: the belt and scanner counters are a countertop's height, the bagging
      // end a table's; so is the coffee bar, where the brewer and the fountain stand. Other
      // store fixtures are not stood on.
      String name = ((BlockMarketRun) block).getBlockRegistryName();
      if (name.startsWith("checkout_bagging_")) {
        return TABLE;
      }
      return name.startsWith("checkout_") || name.startsWith("coffee_bar_") ? COUNTER : FLOOR;
    }
    if (block instanceof BlockBuiltInAppliance) {
      BlockBuiltInAppliance appliance = (BlockBuiltInAppliance) block;
      // The washing machine and dryer stand free, their tops at a countertop's height.
      String name = appliance.getBlockRegistryName();
      return appliance.getLine() == KitchenLine.BASE || name.startsWith("washing_machine_")
          || name.startsWith("dryer_") ? COUNTER : FLOOR;
    }
    if (block instanceof BlockDiningTable) {
      return TABLE;
    }
    if (block instanceof BlockResidentialFurniture) {
      String name = ((BlockResidentialFurniture) block).getBlockRegistryName();
      if (name.startsWith("chest_freezer_")) {
        return COUNTER;
      }
      if (name.startsWith("cafe_table_")) {
        return TABLE;
      }
      if (name.startsWith("side_table_")) {
        return SIDE_TABLE;
      }
      if (name.startsWith("coffee_table_")) {
        return COFFEE_TABLE;
      }
      if (name.startsWith("tv_stand_")) {
        return TV_STAND;
      }
      if (name.startsWith("sideboard_")) {
        return SIDEBOARD;
      }
      // The bedroom's tops are drawn at heights the living room already has.
      if (name.startsWith("nightstand_")) {
        return SIDE_TABLE;
      }
      if (name.startsWith("dresser_") && !name.startsWith("dresser_mirror_")) {
        return SIDEBOARD;
      }
      if (name.startsWith("desk_") && !name.startsWith("desk_chair_")) {
        return TABLE;
      }
      // The teacher's desk, like the office desks, is a table's height; so are the AV cart's
      // top shelf, where the overhead projector stands, and the cafeteria table.
      if (name.startsWith("teacher_desk_") || name.startsWith("av_cart_")
          || name.startsWith("cafeteria_table_")) {
        return TABLE;
      }
      if (name.startsWith("blanket_chest_")) {
        return COFFEE_TABLE;
      }
      // The ironing board's top is at a countertop's height, so an iron stands on it.
      if (name.startsWith("ironing_board_")) {
        return COUNTER;
      }
    }
    return FLOOR;
  }

  /**
   * How far below its block a piece from another module is drawn: onto a reception desk's work
   * surface, or not at all. What Core's {@code CsmSurfaceRest} is given.
   *
   * @param world the world
   * @param pos   the piece
   *
   * @return the drop in sixteenths, zero off a reception desk
   */
  public static double underReceptionDesk(IBlockAccess world, BlockPos pos) {
    return world.getBlockState(pos.down()).getBlock() instanceof BlockReceptionDesk
        ? TABLE.getDrop() : 0.0;
  }

  @Nonnull
  @Override
  public String getName() {
    return name().toLowerCase(java.util.Locale.ROOT);
  }
}

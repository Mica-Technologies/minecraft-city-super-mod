package com.micatechnologies.minecraft.csm.codeutils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;

/**
 * The block each player has picked with a linking tool, with the dimension it is in and an optional
 * mode number whose meaning is the tool's own (a circuit, a zone).
 *
 * <p>There is one instance of an item for the whole game, so a plain field on a linker is shared by
 * every player. A linker keeps one of these in a final field instead, or one for each separate kind
 * of selection it holds.</p>
 *
 * <p>Selections live on the server only: on the client, selecting and clearing do nothing and
 * there is never a selection. They are not saved, and a player's is dropped on logout. The logout
 * hook lasts for the whole game, so create these once per tool, never per use.</p>
 *
 * @since 2026.12
 */
public final class CsmLinkerSelection {

  private final Map<UUID, Selection> selections = new HashMap<>();

  /** Creates an empty set of selections that forgets each player who logs out. */
  public CsmLinkerSelection() {
    CsmLifecycleHooks.onPlayerLoggedOut(selections::remove);
  }

  /**
   * Picks a block in the player's current dimension, with mode 0, replacing any earlier selection.
   *
   * @param player the player
   * @param pos    the block picked
   */
  public void select(EntityPlayer player, BlockPos pos) {
    select(player, pos, 0);
  }

  /**
   * Picks a block in the player's current dimension, replacing any earlier selection.
   *
   * @param player the player
   * @param pos    the block picked
   * @param mode   the tool's own number to keep with it
   */
  public void select(EntityPlayer player, BlockPos pos, int mode) {
    if (!player.world.isRemote) {
      put(player.getUniqueID(), dimension(player), pos, mode);
    }
  }

  /**
   * The block the player has picked. Its chunk may not be loaded and the block may have changed, so
   * check both before using it.
   *
   * @param player the player
   *
   * @return the position, or {@code null} if nothing is picked in the player's current dimension
   */
  @Nullable
  public BlockPos get(EntityPlayer player) {
    Selection selection = current(player);
    return selection == null ? null : selection.pos;
  }

  /**
   * The mode number kept with the player's selection.
   *
   * @param player   the player
   * @param fallback the answer when {@link #get} would give {@code null}
   *
   * @return the mode, or {@code fallback}
   */
  public int getMode(EntityPlayer player, int fallback) {
    Selection selection = current(player);
    return selection == null ? fallback : selection.mode;
  }

  /**
   * Drops the player's selection, whatever dimension it is in.
   *
   * @param player the player
   */
  public void clear(EntityPlayer player) {
    if (!player.world.isRemote) {
      selections.remove(player.getUniqueID());
    }
  }

  @Nullable
  private Selection current(EntityPlayer player) {
    return player.world.isRemote ? null : find(player.getUniqueID(), dimension(player));
  }

  private static int dimension(EntityPlayer player) {
    return player.world.provider.getDimension();
  }

  void put(UUID player, int dimension, BlockPos pos, int mode) {
    selections.put(player, new Selection(dimension, pos.toImmutable(), mode));
  }

  @Nullable
  Selection find(UUID player, int dimension) {
    Selection selection = selections.get(player);
    return selection == null || selection.dimension != dimension ? null : selection;
  }

  /** One player's selection. */
  static final class Selection {

    final int dimension;
    final BlockPos pos;
    final int mode;

    private Selection(int dimension, BlockPos pos, int mode) {
      this.dimension = dimension;
      this.pos = pos;
      this.mode = mode;
    }
  }
}

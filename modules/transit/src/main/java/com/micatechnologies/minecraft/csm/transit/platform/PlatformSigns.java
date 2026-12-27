package com.micatechnologies.minecraft.csm.transit.platform;

import com.micatechnologies.minecraft.csm.codeutils.BlockUtils;
import java.util.function.IntFunction;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * What the stepped station signs share (the platform number sign, the number band column and
 * the station name sign), the aisle sign's pattern: a click steps what the sign shows up one, a
 * sneaking click down one, round from the last to the first; the value lives in a
 * {@link TileEntityPlatformSign} and reaches the model as actual state, where the blockstate
 * swaps the face's texture for it.
 *
 * @since 2026.9
 */
public final class PlatformSigns {

  /** The tile entity name every stepped sign registers its tile entity under. */
  public static final String TILE_ENTITY_NAME = "tileentityplatformsign";

  private PlatformSigns() {
  }

  /**
   * The value of the sign at {@code pos}, 1 if its tile entity is not there. Safe off the main
   * thread: a chunk being rendered is read without creating a tile entity in it.
   *
   * @param world the world
   * @param pos   the sign
   * @param count how many values the sign has
   *
   * @return 1 to {@code count}
   */
  public static int valueAt(IBlockAccess world, BlockPos pos, int count) {
    TileEntity te = BlockUtils.getTileEntitySafe(world, pos);
    return te instanceof TileEntityPlatformSign ? valueOf((TileEntityPlatformSign) te, count)
        : 1;
  }

  /** What {@code sign} shows, as one of its {@code count} values: 1 to {@code count}. */
  public static int valueOf(TileEntityPlatformSign sign, int count) {
    return Math.max(1, Math.min(count, sign.getValue()));
  }

  /**
   * The sign at {@code pos} if {@code player} may change it: null for one who may not change
   * blocks (adventure mode), or if its tile entity is not there. Server side.
   */
  @Nullable
  public static TileEntityPlatformSign signFor(World world, BlockPos pos, EntityPlayer player) {
    TileEntity te = world.getTileEntity(pos);
    return te instanceof TileEntityPlatformSign && player.capabilities.allowEdit
        ? (TileEntityPlatformSign) te : null;
  }

  /**
   * Sets what a sign shows (server side), with a click, and says so on the action bar.
   *
   * @param sign    the sign
   * @param player  the player who clicked
   * @param value   what it is to show
   * @param langKey the action bar message, given {@code label}
   * @param label   what the value reads as: text, or a text component
   */
  public static void show(TileEntityPlatformSign sign, EntityPlayer player, int value,
      String langKey, Object label) {
    sign.setValue(value);
    sign.getWorld().playSound(null, sign.getPos(), SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON,
        SoundCategory.BLOCKS, 0.3F, 0.8F);
    player.sendStatusMessage(new TextComponentTranslation(langKey, label), true);
  }

  /**
   * Steps the sign at {@code pos} (server side) and says on the action bar what it now shows.
   * Does nothing for a player who may not change blocks (adventure mode).
   *
   * @param world   the world
   * @param pos     the sign
   * @param player  the player who clicked
   * @param count   how many values the sign has
   * @param langKey the action bar message, given what the sign shows
   * @param label   what a value reads as: text, or a text component
   */
  public static void step(World world, BlockPos pos, EntityPlayer player, int count,
      String langKey, IntFunction<Object> label) {
    TileEntityPlatformSign sign = signFor(world, pos, player);
    if (sign == null) {
      return;
    }
    int step = player.isSneaking() ? count - 1 : 1;
    int next = (valueOf(sign, count) - 1 + step) % count + 1;
    show(sign, player, next, langKey, label.apply(next));
  }
}

package com.micatechnologies.minecraft.csm.powergrid.telecom;

import com.micatechnologies.minecraft.csm.codeutils.CsmRadioRepeaters;
import com.micatechnologies.minecraft.csm.codeutils.ICsmRadioRepeater;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * What the telecom towers share as two-way radio repeaters (Technology's handheld radios use
 * them through Core's {@link CsmRadioRepeaters}): the range, which grows with height as a real
 * site's does, and the hooks each tower block calls.
 *
 * <p>A tower placed before repeaters existed is not in the list until something puts it there:
 * clicking it with an empty hand does, and says how far it reaches.</p>
 *
 * <p>Sneak-clicking one with empty hands takes it off the air and leaves it as decor only, or
 * puts it back: a pole carrying two or three arrays for the look needs only one of them working.
 * The choice is kept in Core's saved data ({@link CsmRadioRepeaters#setOffAir}), so it outlasts a
 * restart; a plain click on a decor-only block says so and leaves it off. Breaking the block
 * forgets it, and a block newly placed is on the air.</p>
 *
 * @since 2026.12
 */
final class TelecomRepeaters {

  /** Sea level, where a site's height starts to count. */
  private static final int SEA_LEVEL = 64;

  private TelecomRepeaters() {
  }

  /**
   * A site's range: a base reach plus some for every block it stands above sea level, up to a
   * ceiling.
   */
  static int range(BlockPos pos, int base, int perBlock, int max) {
    int height = Math.max(0, pos.getY() - SEA_LEVEL);
    return Math.min(max, base + height * perBlock);
  }

  /** From {@code onBlockAdded}: a block newly placed is on the air. */
  static void added(ICsmRadioRepeater repeater, World world, BlockPos pos) {
    if (!world.isRemote) {
      CsmRadioRepeaters.setOffAir(world, pos, false);
      repeater.registerRepeater(world, pos);
    }
  }

  /** From {@code breakBlock}. */
  static void broken(World world, BlockPos pos) {
    if (!world.isRemote) {
      CsmRadioRepeaters.remove(world, pos);
    }
  }

  /**
   * From {@code onBlockActivated}, with an empty main hand: a plain click puts the repeater on the
   * air and says how far it reaches (or, if it is decor only, says that and leaves it); a sneak
   * click switches it between on the air and decor only. Any click with something in hand
   * passes, so a block can still be placed against the tower.
   *
   * @return whether the click was used
   */
  static boolean activated(ICsmRadioRepeater repeater, World world, BlockPos pos,
      EntityPlayer player, EnumHand hand) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      boolean decor = CsmRadioRepeaters.isOffAir(world, pos);
      if (player.isSneaking()) {
        if (decor) {
          CsmRadioRepeaters.setOffAir(world, pos, false);
          onAir(repeater, world, pos, player);
        } else {
          CsmRadioRepeaters.setOffAir(world, pos, true);
          player.sendStatusMessage(
              new TextComponentTranslation("csm.radio_repeater.off_air"), true);
        }
      } else if (decor) {
        player.sendStatusMessage(
            new TextComponentTranslation("csm.radio_repeater.decor_only"), true);
      } else {
        onAir(repeater, world, pos, player);
      }
    }
    return true;
  }

  private static void onAir(ICsmRadioRepeater repeater, World world, BlockPos pos,
      EntityPlayer player) {
    boolean on = repeater.registerRepeater(world, pos);
    player.sendStatusMessage(on
        ? new TextComponentTranslation("csm.radio_repeater.on_air",
        repeater.getRepeaterRange(world, pos))
        : new TextComponentTranslation("csm.radio_repeater.full"), true);
  }
}

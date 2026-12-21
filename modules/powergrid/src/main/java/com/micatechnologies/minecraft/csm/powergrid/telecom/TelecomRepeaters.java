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

  /** From {@code onBlockAdded}. */
  static void added(ICsmRadioRepeater repeater, World world, BlockPos pos) {
    if (!world.isRemote) {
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
   * From {@code onBlockActivated}: with an empty hand, puts the repeater on the air and says how
   * far it reaches. Any other click passes, so a block can still be placed against the tower.
   *
   * @return whether the click was used
   */
  static boolean activated(ICsmRadioRepeater repeater, World world, BlockPos pos,
      EntityPlayer player, EnumHand hand) {
    if (hand != EnumHand.MAIN_HAND || !player.getHeldItem(hand).isEmpty()
        || player.isSneaking()) {
      return false;
    }
    if (!world.isRemote) {
      boolean on = repeater.registerRepeater(world, pos);
      player.sendStatusMessage(on
          ? new TextComponentTranslation("csm.radio_repeater.on_air",
          repeater.getRepeaterRange(world, pos))
          : new TextComponentTranslation("csm.radio_repeater.full"), true);
    }
    return true;
  }
}

package com.micatechnologies.minecraft.csm.healthcare.systems;

import com.micatechnologies.minecraft.csm.healthcare.AbstractHealthcareWallPiece;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareMaterial;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareSounds;
import java.util.Random;
import javax.annotation.Nonnull;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/**
 * The medical gas master alarm panel ({@code medical_gas_master_alarm}): the wall panel at the
 * nurses' station that shows each gas's pressure as a lamp, NORMAL in green, and goes to alarm
 * on a redstone signal (the oxygen line's LOW lamp flashing red, an animated texture), sounding
 * its buzzer ({@link HealthcareSounds#MEDICAL_GAS_ALARM}) until it is silenced.
 *
 * <p><b>Metadata</b> follows the module's lit pieces, {@code facing * 4 + state}, with the
 * facing's horizontal index (S 0, W 1, N 2, E 3; the way out of the wall) and the state's two
 * bits: bit 0 in alarm (from redstone; a {@code /setblock} with it is put right at once), bit 1
 * the buzzer silenced (the amber lamp by the silence key). A click toggles the buzzer: silenced
 * it stays silenced until clicked again, so a panel can be left quiet. The buzzer sounds as the
 * alarm starts and every {@link #BUZZ_TICKS} ticks while it lasts, from a scheduled block tick:
 * no tile entity, nothing ticking while the gases are normal.</p>
 *
 * @since 2026.10
 */
public class BlockMedicalGasAlarm extends AbstractHealthcareWallPiece {

  // The state's bits: in alarm, and the buzzer silenced
  public static final int ALARM = 1;
  public static final int SILENCED = 2;
  /** From one buzz to the next, in ticks (the buzz is 2 s). */
  public static final int BUZZ_TICKS = 50;

  /**
   * Constructs the panel.
   *
   * @param registryName its registry name
   * @param box          its box facing north (on a wall at +Z), in sixteenths
   */
  public BlockMedicalGasAlarm(String registryName, int[] box) {
    super(registryName, HealthcareMaterial.PLASTIC, box, "pickaxe", 0, 1.5F, 3.0F);
  }

  // --- the alarm -----------------------------------------------------------------------------

  private void follow(World world, BlockPos pos, IBlockState state) {
    int s = state.getValue(STATE);
    boolean alarm = world.isBlockPowered(pos);
    int want = (s & SILENCED) | (alarm ? ALARM : 0);
    if (want == s) {
      return;
    }
    world.setBlockState(pos, state.withProperty(STATE, want), 3);
    if (alarm && (s & ALARM) == 0 && (want & SILENCED) == 0) {
      buzz(world, pos);
      if (!world.isBlockTickPending(pos, this)) {
        world.scheduleBlockUpdate(pos, this, BUZZ_TICKS, 0);
      }
    }
  }

  private static void buzz(World world, BlockPos pos) {
    SoundEvent buzz = HealthcareSounds.MEDICAL_GAS_ALARM.getSoundEvent();
    if (buzz != null) {
      world.playSound(null, pos, buzz, SoundCategory.BLOCKS, 1.0F, 1.0F);
    }
  }

  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    if (world.isRemote || state.getValue(STATE) != ALARM) {
      return;
    }
    buzz(world, pos);
    world.scheduleBlockUpdate(pos, this, BUZZ_TICKS, 0);
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block,
      BlockPos fromPos) {
    if (!world.isRemote) {
      follow(world, pos, state);
    }
  }

  @Override
  public void onBlockAdded(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote) {
      follow(world, pos, state);
    }
  }

  /** A click silences the buzzer, or turns it back on. */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (player.isSneaking() && !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      int s = state.getValue(STATE) ^ SILENCED;
      world.setBlockState(pos, state.withProperty(STATE, s), 3);
      boolean silenced = (s & SILENCED) != 0;
      player.sendStatusMessage(new TextComponentTranslation(silenced
          ? "csm.healthcare.gasalarm.muted" : "csm.healthcare.gasalarm.unmuted"), true);
      if (!silenced && (s & ALARM) != 0 && !world.isBlockTickPending(pos, this)) {
        buzz(world, pos);
        world.scheduleBlockUpdate(pos, this, BUZZ_TICKS, 0);
      }
    }
    return true;
  }
}

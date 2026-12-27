package com.micatechnologies.minecraft.csm.healthcare.codeblue;

import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.healthcare.BlockHealthcare;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareMaterial;
import com.micatechnologies.minecraft.csm.healthcare.HealthcareStateChanges;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * The code blue button ({@code code_blue_button}): the blue wall station a nurse presses to call
 * the resuscitation team. A press activates the code: the station's lamp lights, it gives a
 * redstone signal (15, and strongly into the wall it is on, as a vanilla button does, so a lamp or
 * an annunciator on the other side of the wall answers too), and every annunciator it is linked to
 * strobes and chimes. It stays active until it is reset: a sneak-click on it or on a linked
 * annunciator, or {@code /csmhealthcare codeblue reset}.
 *
 * <p><b>Metadata</b>: the facing out of the wall in bits 0-2 (N 2, S 3, W 4, E 5) and bit 3 set
 * while active; a {@code /setblock} with bit 3 activates the code and one with bit 3 clear stands
 * this button down, whether the cell held air or this same button before (the same button is
 * heard through {@link HealthcareStateChanges}). Links are made with
 * {@code /csmhealthcare codeblue link}.</p>
 *
 * @since 2026.10
 */
public class BlockCodeBlueButton extends BlockHealthcare
    implements HealthcareStateChanges.Listening {

  /** The code is active. */
  public static final PropertyBool ACTIVE = PropertyBool.create("active");

  private static final PropertyBool[] FLAGS = {ACTIVE};

  public BlockCodeBlueButton(String registryName, int[] box) {
    super(registryName, box, HealthcareMaterial.PLASTIC, Mount.WALL, false);
  }

  @Override
  protected PropertyBool[] storedFlags() {
    return FLAGS;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (world.isRemote) {
      return true;
    }
    if (player.isSneaking()) {
      int n = CodeBlueNetwork.get(world).reset(world, pos);
      player.sendStatusMessage(new TextComponentTranslation("csm.healthcare.codeblue.reset", n),
          true);
      return true;
    }
    if (!state.getValue(ACTIVE)) {
      setActive(world, pos, state, true);
      CodeBlueNetwork.get(world).setActive(world, pos, true);
      player.sendStatusMessage(new TextComponentTranslation("csm.healthcare.codeblue.activated",
          CsmText.coordinates(pos)), true);
    }
    return true;
  }

  /**
   * Sets a button's lamp and signal, and tells the redstone around it and behind its wall.
   */
  static void setActive(World world, BlockPos pos, IBlockState state, boolean on) {
    world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS,
        0.5F, on ? 0.9F : 0.6F);
    show(world, pos, state, on);
  }

  /** {@link #setActive} without the click, for a button catching up with the network. */
  static void show(World world, BlockPos pos, IBlockState state, boolean on) {
    world.setBlockState(pos, state.withProperty(ACTIVE, on), 3);
    world.notifyNeighborsOfStateChange(pos.offset(state.getValue(FACING).getOpposite()),
        state.getBlock(), false);
  }

  /** A button that arrives active (a /setblock with bit 3) is recorded as active. */
  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote && state.getValue(ACTIVE)) {
      CodeBlueNetwork.get(world).setActive(world, pos, true);
      world.notifyNeighborsOfStateChange(pos.offset(state.getValue(FACING).getOpposite()), this,
          false);
    }
  }

  /**
   * A button set over itself with the active bit changed (a {@code /setblock}) activates the code
   * or stands this button down, and tells the wall behind it. A press's or a reset's own change
   * arrives here too, and finds the network already agreeing.
   */
  @Override
  public void onStateChangedInPlace(World world, BlockPos pos, IBlockState before,
      IBlockState after) {
    boolean on = after.getValue(ACTIVE);
    if (before.getValue(ACTIVE) != on && CodeBlueNetwork.get(world).isActive(pos) != on) {
      CodeBlueNetwork.get(world).setActive(world, pos, on);
      world.notifyNeighborsOfStateChange(pos.offset(after.getValue(FACING).getOpposite()), this,
          false);
    }
  }

  /** A button taken away ends its code and takes its links with it. */
  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
    if (!world.isRemote && state.getValue(ACTIVE)) {
      CodeBlueNetwork.get(world).setActive(world, pos, false);
      world.notifyNeighborsOfStateChange(pos.offset(state.getValue(FACING).getOpposite()), this,
          false);
    }
    CodeBlueNetwork.onBlockGone(world, pos, BlockCodeBlueButton.class);
    super.breakBlock(world, pos, state);
  }

  @Override
  @SuppressWarnings("deprecation")
  public boolean canProvidePower(IBlockState state) {
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
    return state.getValue(ACTIVE) ? 15 : 0;
  }

  /** Strongly into the wall behind, as a vanilla button powers the block it is on. */
  @Override
  @SuppressWarnings("deprecation")
  public int getStrongPower(IBlockState state, IBlockAccess world, BlockPos pos,
      EnumFacing side) {
    return state.getValue(ACTIVE) && side == state.getValue(FACING) ? 15 : 0;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return true;
  }
}

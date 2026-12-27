package com.micatechnologies.minecraft.csm.novelties;

import com.micatechnologies.minecraft.csm.codeutils.BlockRotatableNSEWFactory;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import com.micatechnologies.minecraft.csm.codeutils.ICsmSound;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A novelty that plays its sound when right-clicked and does nothing else: the attract mode of an
 * arcade cabinet, the alarm of a clock radio.
 *
 * @since 2026.12
 */
public class BlockSoundNovelty extends BlockRotatableNSEWFactory.Bystander {

  private final ICsmSound sound;

  /**
   * Constructs a novelty.
   *
   * @param registryName its registry name
   * @param settings     what it is made of, its box and its light
   * @param sound        what a click plays
   */
  public BlockSoundNovelty(String registryName, CsmBlockSettings settings, ICsmSound sound) {
    super(registryName, settings);
    this.sound = sound;
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    if (!world.isRemote) {
      SoundEvent event = sound.getSoundEvent();
      if (event != null) {
        world.playSound(null, pos, event, SoundCategory.BLOCKS, 1.0F, 1.0F);
      }
    }
    return true;
  }
}

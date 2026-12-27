package com.micatechnologies.minecraft.csm.novelties;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleBystander;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Interactive xylophone block that plays pitched notes when right-clicked. The note played depends
 * on where the player clicks along the block's surface.
 *
 * @author Mica Technologies
 * @since 2026.4
 */
public class BlockXylophone extends AbstractBlockRotatableNSEWUD
    implements ICsmTrafficPoleBystander {

  public BlockXylophone() {
    super(Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0);
  }

  @Override
  public String getBlockRegistryName() {
    return "xylophone";
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    return new AxisAlignedBB(0.017687, 0.000000, 0.027309, 0.989533, 0.146875, 0.812500);
  }

  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  @Override
  public boolean getBlockConnectsRedstone(IBlockState state, IBlockAccess access, BlockPos pos,
      @Nullable EnumFacing facing) {
    return false;
  }

  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  private static final int[] NOTES = {0, 4, 7, 12, 16, 19};

  /**
   * The bar under a click, 0 (the lowest) to 5. The model turns with the block, so the bars run
   * the other way along the axis on the opposite facing.
   */
  static int barAt(EnumFacing facing, float hitX, float hitZ) {
    float position;
    switch (facing) {
      case EAST:
        position = hitZ;
        break;
      case WEST:
        position = 1.0F - hitZ;
        break;
      case SOUTH:
        position = 1.0F - hitX;
        break;
      default:
        position = hitX;
        break;
    }
    return Math.min(5, Math.max(0, (int) (position * 6)));
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    int note = NOTES[barAt(state.getValue(FACING), hitX, hitZ)];
    float pitch = (float) Math.pow(2.0, (note - 12) / 12.0);
    world.playSound(null, pos, SoundEvents.BLOCK_NOTE_XYLOPHONE, SoundCategory.BLOCKS, 3.0F,
        pitch);
    if (world.isRemote) {
      double color = (double) note / 24.0;
      world.spawnParticle(EnumParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 0.5,
          pos.getZ() + 0.5, color, 0.0, 0.0);
    }
    return true;
  }
}

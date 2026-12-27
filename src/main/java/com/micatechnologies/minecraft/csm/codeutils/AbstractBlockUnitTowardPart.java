package com.micatechnologies.minecraft.csm.codeutils;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A unit's part that stores the step towards its master, so it finds the master in a few lookups
 * whatever the unit's size and facing. Its metadata is the {@link EnumFacing} index of the step
 * (D 0, U 1, N 2, S 3, W 4, E 5); {@link CsmUnitShape#stepToMaster} gives the step to place it
 * with.
 *
 * @since 2026.12
 */
public abstract class AbstractBlockUnitTowardPart extends AbstractBlockUnitPart {

  /** The step towards the master. */
  public static final PropertyDirection TOWARD = PropertyDirection.create("toward");

  /** Enough for the largest unit: its farthest cell is some twenty steps from the master. */
  private static final int MAX_STEPS = 64;

  /** Constructs a part, as {@link AbstractBlockUnitPart} takes it. */
  protected AbstractBlockUnitTowardPart(Material material, SoundType soundType,
      String harvestToolClass, int harvestLevel, float hardness, float resistance,
      Class<? extends Block> masterClass) {
    super(material, soundType, harvestToolClass, harvestLevel, hardness, resistance, masterClass);
    setDefaultState(blockState.getBaseState().withProperty(TOWARD, EnumFacing.DOWN));
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, TOWARD);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(TOWARD, EnumFacing.byIndex(meta & 7));
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(TOWARD).getIndex();
  }

  /** Follows the parts' steps to the master, which must cover the part it started from. */
  @Override
  @Nullable
  public BlockPos findMaster(IBlockAccess world, BlockPos part) {
    BlockPos at = part;
    for (int i = 0; i < MAX_STEPS; i++) {
      IBlockState s = world.getBlockState(at);
      if (s.getBlock() == this) {
        at = at.offset(s.getValue(TOWARD));
        continue;
      }
      return isMaster(s) && ((ICsmUnitMaster) s.getBlock()).coversCell(world, at, s, part) ? at
          : null;
    }
    return null;
  }

  /** The part is already gone from the world, so its step is followed from its old state. */
  @Override
  @Nullable
  protected BlockPos findMasterOfRemoved(World world, BlockPos part, IBlockState state) {
    BlockPos next = part.offset(state.getValue(TOWARD));
    return isMaster(world.getBlockState(next)) ? next : findMaster(world, next);
  }
}

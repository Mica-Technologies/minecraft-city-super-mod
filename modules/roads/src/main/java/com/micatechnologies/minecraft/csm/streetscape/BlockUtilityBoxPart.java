package com.micatechnologies.minecraft.csm.streetscape;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockUnitPart;
import com.micatechnologies.minecraft.csm.codeutils.ICsmNoSnowAccumulation;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTrafficPoleIgnored;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * An invisible cell of a utility box more than one block in size.
 *
 * <p>It stores nothing. It finds the root that covers it by looking at the few cells a root could
 * be in ({@link BlockUtilityBox#findRoot}), and takes everything from there, as every unit's
 * parts do ({@link AbstractBlockUnitPart}).</p>
 *
 * @version 1.0
 */
public class BlockUtilityBoxPart extends AbstractBlockUnitPart
    implements ICsmNoSnowAccumulation, ICsmTrafficPoleIgnored {

  /** The one registry name every part shares. */
  public static final String REGISTRY_NAME = "utility_box_part";

  public BlockUtilityBoxPart() {
    super(Material.IRON, SoundType.METAL, "pickaxe", 1, 3F, 12F, BlockUtilityBox.class);
  }

  /**
   * {@link #REGISTRY_NAME}, spelled out: the integrity tool and the other source-reading tools
   * find a block's registry name from a literal returned here.
   */
  @Override
  public String getBlockRegistryName() {
    return "utility_box_part";
  }

  @Override
  @Nullable
  public BlockPos findMaster(IBlockAccess world, BlockPos part) {
    return BlockUtilityBox.findRoot(world, part);
  }

  /** Mined as its unit is: a unit the player may not break does not crack from any cell. */
  @Override
  @SuppressWarnings("deprecation")
  public float getPlayerRelativeBlockHardness(@Nonnull IBlockState state,
      @Nonnull EntityPlayer player, @Nonnull World world, @Nonnull BlockPos pos) {
    BlockPos root = findMaster(world, pos);
    if (root == null) {
      return super.getPlayerRelativeBlockHardness(state, player, world, pos);
    }
    IBlockState rootState = world.getBlockState(root);
    return rootState.getPlayerRelativeBlockHardness(player, world, root);
  }

  /** The Wither and the dragon may take a cell only if they may take its unit. */
  @Override
  public boolean canEntityDestroy(@Nonnull IBlockState state, @Nonnull IBlockAccess world,
      @Nonnull BlockPos pos, @Nonnull Entity entity) {
    BlockPos root = findMaster(world, pos);
    if (root == null) {
      return super.canEntityDestroy(state, world, pos, entity);
    }
    IBlockState rootState = world.getBlockState(root);
    return rootState.getBlock().canEntityDestroy(rootState, world, root, entity);
  }

  /** As the box itself: a piston moves it like any other metal block. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public EnumPushReaction getPushReaction(@Nonnull IBlockState state) {
    return state.getMaterial().getPushReaction();
  }

  /** Solid sides and underside, so what stands beside a box joins to every cell of it. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return face == EnumFacing.UP ? BlockFaceShape.UNDEFINED : BlockFaceShape.SOLID;
  }
}

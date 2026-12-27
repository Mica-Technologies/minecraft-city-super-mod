package com.micatechnologies.minecraft.csm.codeutils;

import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.EnumPushReaction;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A cell of a unit of several blocks other than its master ({@link ICsmUnitMaster}).
 *
 * <p>Everything it is comes from the master: its share of the unit's boxes, the unit's outline,
 * its item when picked, its blast resistance, and a click. Breaking it breaks the unit, whose one
 * item drops for a survival player; removed some other way (a command, an explosion), it takes the
 * unit with it and nothing drops. It draws nothing, since the master draws the unit, unless
 * {@link #getRenderType} is overridden. A part whose master is gone is a thin slab that can still
 * be found and broken.</p>
 *
 * <p>A subclass says how to find the master. {@link AbstractBlockUnitTowardPart} is the usual
 * way.</p>
 *
 * @since 2026.12
 */
public abstract class AbstractBlockUnitPart extends AbstractBlock {

  private final Class<? extends Block> masterClass;

  /**
   * Constructs a part. The arguments before the last are {@link AbstractBlock}'s, in its order,
   * as the tools that read the sources expect them.
   *
   * @param masterClass the class of this part's master, an {@link ICsmUnitMaster}
   */
  protected AbstractBlockUnitPart(Material material, SoundType soundType, String harvestToolClass,
      int harvestLevel, float hardness, float resistance, Class<? extends Block> masterClass) {
    super(material, soundType, harvestToolClass, harvestLevel, hardness, resistance, 0F, 0);
    this.masterClass = masterClass;
  }

  /**
   * The master of the unit the part at {@code part} belongs to. Asked off the main thread too.
   *
   * @return the master's position, or {@code null} for an orphan or for a position that holds no
   *     such part
   */
  @Nullable
  public abstract BlockPos findMaster(IBlockAccess world, BlockPos part);

  /**
   * The master of a part that has just been removed, from its old state: what
   * {@link #findMaster} says, for a subclass that does not need the part itself to look.
   */
  @Nullable
  protected BlockPos findMasterOfRemoved(World world, BlockPos part, IBlockState state) {
    return findMaster(world, part);
  }

  /** Whether a state is one of this part's masters. */
  protected final boolean isMaster(IBlockState state) {
    return masterClass.isInstance(state.getBlock());
  }

  // --- shape ---------------------------------------------------------------------------------

  /** This cell's share of the unit's boxes, or a thin slab for an orphan. */
  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    BlockPos master = findMaster(source, pos);
    if (master == null) {
      return CsmUnitShape.SLAB;
    }
    IBlockState s = source.getBlockState(master);
    if (!isMaster(s)) {
      return CsmUnitShape.SLAB; // gone since: chunks are built on other threads
    }
    AxisAlignedBB box = ((ICsmUnitMaster) s.getBlock()).unitCellBox(source, master, s, pos);
    return box != null ? box : CsmUnitShape.SLAB;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getSelectedBoundingBox(IBlockState state, World world, BlockPos pos) {
    BlockPos master = findMaster(world, pos);
    if (master == null) {
      return CsmUnitShape.SLAB.offset(pos);
    }
    IBlockState s = world.getBlockState(master);
    return ((ICsmUnitMaster) s.getBlock()).unitOutline(world, master, s);
  }

  // --- breaking ------------------------------------------------------------------------------

  /** Breaking a part breaks the unit from its master, so the unit's one item drops. */
  @Override
  public boolean removedByPlayer(@Nonnull IBlockState state, World world, @Nonnull BlockPos pos,
      @Nonnull EntityPlayer player, boolean willHarvest) {
    BlockPos master = findMaster(world, pos);
    if (master != null) {
      ICsmUnitMaster unit = (ICsmUnitMaster) world.getBlockState(master).getBlock();
      if (!unit.mayBreakUnit(world, master, player)) {
        return false;
      }
      if (!world.isRemote) {
        if (!unit.prepareUnitBreak(world, master, player)) {
          // Only the server knows of this refusal, so the client has already cleared the cell.
          world.notifyBlockUpdate(pos, state, state, 2);
          return false;
        }
        world.destroyBlock(master, !player.capabilities.isCreativeMode);
      }
    }
    return super.removedByPlayer(state, world, pos, player, willHarvest);
  }

  /** Removed some other way (a command, an explosion): the unit goes too, with no drop. */
  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos, @Nonnull IBlockState state) {
    if (!world.isRemote && !CsmUnits.GUARD.isActive()) {
      BlockPos master = findMasterOfRemoved(world, pos, state);
      if (master != null) {
        world.setBlockToAir(master);
      }
    }
    super.breakBlock(world, pos, state);
  }

  /** As blast-proof as the unit, which an explosion taking a part would take. */
  @Override
  public float getExplosionResistance(@Nonnull World world, @Nonnull BlockPos pos,
      @Nullable Entity exploder, @Nonnull Explosion explosion) {
    BlockPos master = findMaster(world, pos);
    return master == null ? super.getExplosionResistance(world, pos, exploder, explosion)
        : world.getBlockState(master).getBlock().getExplosionResistance(world, master, exploder,
            explosion);
  }

  @Override
  @Nonnull
  public Item getItemDropped(@Nonnull IBlockState state, @Nonnull Random rand, int fortune) {
    return Items.AIR;
  }

  @Override
  @Nonnull
  public ItemStack getPickBlock(@Nonnull IBlockState state, RayTraceResult target,
      @Nonnull World world, @Nonnull BlockPos pos, EntityPlayer player) {
    BlockPos master = findMaster(world, pos);
    return master == null ? ItemStack.EMPTY
        : new ItemStack(world.getBlockState(master).getBlock());
  }

  /** A click anywhere on the unit is a click on the master. */
  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
    BlockPos master = findMaster(world, pos);
    if (master == null) {
      return false;
    }
    IBlockState s = world.getBlockState(master);
    return s.getBlock().onBlockActivated(world, master, s, player, hand, facing, hitX, hitY,
        hitZ);
  }

  /** Never pushed: a piston would take one cell and leave the rest. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public EnumPushReaction getPushReaction(@Nonnull IBlockState state) {
    return EnumPushReaction.BLOCK;
  }

  // --- look ----------------------------------------------------------------------------------

  /** Nothing is drawn. The chunk builder asks this of the default state, for every state. */
  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public EnumBlockRenderType getRenderType(IBlockState state) {
    return EnumBlockRenderType.INVISIBLE;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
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

  @Override
  @Nonnull
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT;
  }
}

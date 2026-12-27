package com.micatechnologies.minecraft.csm.transit.canopy;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.light.CsmLightupAir;
import com.micatechnologies.minecraft.csm.codeutils.light.ICsmLightupAirSource;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A light hung under a bus station canopy deck ({@link BlockCanopyDownlight},
 * {@link BlockCanopyLightStrip}). It is lit when placed, and gives light 15. A click with an empty
 * hand, or a change of redstone power at the light or at the deck above it, switches every light
 * under the same canopy ({@link CanopyLights#switchCanopy}). Lit, it projects Core's light-up air
 * into the floor below it ({@link CsmLightupAir#projectColumn}).
 *
 * @since 2026.12
 */
public abstract class AbstractBlockCanopyLight extends AbstractBlock
    implements ICsmLightupAirSource {

  public static final PropertyBool LIT = PropertyBool.create("lit");
  public static final PropertyBool POWERED = PropertyBool.create("powered");

  /**
   * Constructs a canopy light. The subclass sets the default state, lit and not powered.
   *
   * @param registryName its registry name
   */
  protected AbstractBlockCanopyLight(String registryName) {
    super(registryName, Material.IRON, SoundType.METAL, "pickaxe", 1, 1.5F, 6.0F, 0.0F, 0);
  }

  /** Whether the light at {@code pos} projects light-up air when lit. */
  protected boolean projectsAir(BlockPos pos) {
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getLightValue(@Nonnull IBlockState state) {
    return state.getValue(LIT) ? 15 : 0;
  }

  @Override
  public int getLightValue(@Nonnull IBlockState state, IBlockAccess world,
      @Nonnull BlockPos pos) {
    return getLightValue(state);
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (hand != EnumHand.MAIN_HAND || player.isSneaking()
        || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      boolean lit = !state.getValue(LIT);
      CanopyLights.switchCanopy(world, pos, lit);
      world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON, SoundCategory.BLOCKS,
          0.3F, lit ? 0.6F : 0.5F);
    }
    return true;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block,
      BlockPos fromPos) {
    super.neighborChanged(state, world, pos, block, fromPos);
    if (world.isRemote) {
      return;
    }
    // power at the light, or at the deck it hangs from: a photocell (an inverted daylight
    // sensor) set on the canopy's roof switches the lights under it
    boolean powered = CanopyLights.powered(world, pos);
    if (powered != state.getValue(POWERED)) {
      world.setBlockState(pos, state.withProperty(POWERED, powered), 2);
      CanopyLights.switchCanopy(world, pos, powered);
    }
  }

  /**
   * Turns this light on or off, if it is not already, with its light-up air.
   *
   * @param world the world
   * @param at    the light's position
   * @param state the light's state there
   * @param lit   whether it is to be lit
   *
   * @return {@code true} if it changed
   */
  boolean setCanopyLight(World world, BlockPos at, IBlockState state, boolean lit) {
    if (state.getBlock() == this && state.getValue(LIT) != lit) {
      world.setBlockState(at, state.withProperty(LIT, lit), 3);
      if (projectsAir(at)) {
        CsmLightupAir.projectColumn(lit, world, at, 0, 0);
      }
      return true;
    }
    return false;
  }

  // --- light-up air ---------------------------------------------------------------------------

  /** A light arriving lit places its light-up air a tick later, once the floor is there. */
  @Override
  public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    super.onBlockAdded(world, pos, state);
    if (!world.isRemote && state.getValue(LIT) && projectsAir(pos)) {
      world.scheduleUpdate(pos, this, 2);
    }
  }

  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    if (!world.isRemote && state.getValue(LIT) && projectsAir(pos)) {
      CsmLightupAir.projectColumn(true, world, pos, 0, 0);
    }
  }

  @Override
  public void breakBlock(@Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull IBlockState state) {
    if (state.getValue(LIT) && projectsAir(pos)) {
      CsmLightupAir.projectColumn(false, world, pos, 0, 0);
    }
    super.breakBlock(world, pos, state);
  }

  @Override
  public boolean claimsLightupAir(World world, BlockPos pos, IBlockState state, BlockPos air) {
    return state.getValue(LIT) && projectsAir(pos) && air.getX() == pos.getX()
        && air.getZ() == pos.getZ()
        && air.equals(CsmLightupAir.firstBelow(world, pos.getX(), pos.getY() - 1, pos.getZ(),
        CsmLightupAir.COLUMN_DEPTH));
  }

  @Override
  @Nullable
  @SuppressWarnings("deprecation")
  public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world,
      BlockPos pos) {
    return NULL_AABB;
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos,
      EnumFacing face) {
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

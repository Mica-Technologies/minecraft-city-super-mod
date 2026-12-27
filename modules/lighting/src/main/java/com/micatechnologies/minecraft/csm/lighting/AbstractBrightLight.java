package com.micatechnologies.minecraft.csm.lighting;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEW;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.light.CsmLightupAir;
import com.micatechnologies.minecraft.csm.codeutils.light.ICsmLightupAirSource;
import java.util.Random;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public abstract class AbstractBrightLight extends AbstractBlockRotatableNSEW implements
    ICsmLightupAirSource {

  public static final PropertyInteger STATE = PropertyInteger.create("state", 0, 3);
  private static final int STATE_RS_OFF = 0;
  private static final int STATE_RS_ON = 1;
  private static final int STATE_MAN_OFF = 2;
  private static final int STATE_MAN_ON = 3;

  /**
   * Constructs a bright light.
   *
   * @param registryName its registry name
   */
  public AbstractBrightLight(String registryName) {
    super(registryName, Material.ROCK, SoundType.STONE, "pickaxe", 1, 2F, 10F, 0F, 0, false);
    this.setDefaultState(this.blockState.getBaseState()
        .withProperty(FACING, EnumFacing.NORTH)
        .withProperty(STATE, STATE_RS_OFF));
    // A light can arrive already lit without passing through neighborChanged or onBlockActivated:
    // a FAWE paste writes chunk sections directly and never calls onBlockAdded. The random tick
    // (which vanilla routes to updateTick) is what notices its missing lightupair.
    setTickRandomly(true);
  }

  /**
   * Whether the state is one of the two lit states.
   */
  public static boolean isLit(IBlockState state) {
    int stateValue = state.getValue(STATE);
    return stateValue == STATE_MAN_ON || stateValue == STATE_RS_ON;
  }

  /**
   * Retrieves whether the block is an opaque cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is an opaque cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsOpaqueCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block is a full cube.
   *
   * @param state The block state.
   *
   * @return {@code true} if the block is a full cube, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockIsFullCube(IBlockState state) {
    return false;
  }

  /**
   * Retrieves whether the block connects to redstone.
   *
   * @param state  the block state
   * @param access the block access
   * @param pos    the block position
   * @param facing the block facing direction
   *
   * @return {@code true} if the block connects to redstone, {@code false} otherwise.
   *
   * @since 1.0
   */
  @Override
  public boolean getBlockConnectsRedstone(IBlockState state,
      IBlockAccess access,
      BlockPos pos,
      @Nullable
      EnumFacing facing) {
    return true;
  }

  /**
   * Retrieves the block's render layer.
   *
   * @return The block's render layer.
   *
   * @since 1.0
   */
  @Nonnull
  @Override
  public BlockRenderLayer getBlockRenderLayer() {
    return BlockRenderLayer.CUTOUT_MIPPED;
  }

  /** Placed beside live redstone a light comes on at once, not when a neighbour next changes. */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return powered(super.getStateForPlacement(worldIn, pos, facing, hitX, hitY, hitZ, meta,
        placer), worldIn, pos);
  }

  /** {@code state} as redstone at {@code pos} has it: automatic, on if powered. */
  protected static IBlockState powered(IBlockState state, World world, BlockPos pos) {
    return state.withProperty(STATE, world.isBlockPowered(pos) ? STATE_RS_ON : STATE_RS_OFF);
  }

  @Override
  public void neighborChanged(IBlockState state, World world, BlockPos pos, Block blockIn,
      BlockPos p_189540_5_) {
    // Check for redstone power and set state appropriately
    int currentState = state.getValue(STATE);
    boolean isPowered = world.isBlockPowered(pos);
    if (currentState == STATE_RS_OFF && isPowered) {
      // Need to turn on light
      world.setBlockState(pos, state.withProperty(STATE, STATE_RS_ON), 3);
      handleAirLightBlock(true, world, pos);
    } else if (currentState == STATE_RS_ON && !isPowered) {
      // Need to turn off light
      world.setBlockState(pos, state.withProperty(STATE, STATE_RS_OFF), 3);
      handleAirLightBlock(false, world, pos);
    }
  }

  /**
   * Places this light's lightupair if it is missing, which is what a light that arrived already
   * lit (setblock, fill, clone, a structure, a WorldEdit or FAWE paste) needs. Does nothing if the
   * column below already holds one, so it is safe to call as often as the ticks come.
   *
   * @return {@code true} if a lightupair was placed
   */
  public boolean ensureAirLightBlock(World world, BlockPos pos) {
    if (world.isRemote) {
      return false;
    }
    return handleAirLightBlock(true, world, pos);
  }

  /**
   * Places or removes this light's light-up air: Core's column projection
   * ({@link CsmLightupAir#projectColumn}), in the column under this light shifted by its offsets.
   *
   * @return {@code true} if a light-up air was placed
   */
  protected boolean handleAirLightBlock(boolean on, World world, BlockPos pos) {
    return handleAirLightBlock(on, world, pos, null);
  }

  /**
   * As {@link #handleAirLightBlock(boolean, World, BlockPos)}, with the light's state given: a
   * light whose offset turns with its facing reads the facing from it, and while the block is being
   * broken the world no longer holds it. {@code null} reads the state from the world when needed.
   */
  protected boolean handleAirLightBlock(boolean on, World world, BlockPos pos,
      @Nullable IBlockState state) {
    int[] offset = lightColumnOffset(world, pos, state);
    return CsmLightupAir.projectColumn(on, world, pos, offset[0], offset[1]);
  }

  /**
   * Whether this light's column offset turns with its {@link #FACING}: its X offset then runs
   * forward, the way the fixture faces, and its Z offset to the right ({@link BrightLightOffset}).
   * Default {@code false}: the offsets are world X and Z, which is what every light placed before
   * this existed relies on.
   */
  public boolean isBrightLightOffsetFacingRelative() {
    return false;
  }

  /** The world (x, z) offset of this light's column, for the light in {@code state}. */
  private int[] lightColumnOffset(IBlockAccess world, BlockPos pos, @Nullable IBlockState state) {
    if (!isBrightLightOffsetFacingRelative()) {
      return new int[]{getBrightLightXOffset(), getBrightLightZOffset()};
    }
    IBlockState s = state != null ? state : world.getBlockState(pos);
    EnumFacing facing = s.getBlock() == this ? s.getValue(FACING) : EnumFacing.NORTH;
    return BrightLightOffset.worldOffset(getBrightLightXOffset(), getBrightLightZOffset(), facing);
  }

  /**
   * Whether this light, lit, relies on the light-up air at {@code air}: the first light-up air in
   * its own column, met before anything solid. Asked by code that removes light-up air another
   * light placed (the stadium light footprints), so a street light under a stadium head keeps its
   * light when the head turns off.
   */
  @Override
  public boolean claimsLightupAir(World world, BlockPos pos, IBlockState state, BlockPos air) {
    int[] offset = lightColumnOffset(world, pos, state);
    if (!isLit(state) || air.getX() != pos.getX() + offset[0]
        || air.getZ() != pos.getZ() + offset[1]) {
      return false;
    }
    return air.equals(CsmLightupAir.firstBelow(world, air.getX(), pos.getY() - 1, air.getZ(),
        CsmLightupAir.COLUMN_DEPTH));
  }

  abstract public int getBrightLightXOffset();

  /**
   * Returns the Z-axis offset for the bright light's lightupair block placement. Subclasses may
   * override this to shift the projected light along the Z axis. The default implementation returns
   * 0, maintaining backward compatibility with existing lights.
   *
   * @return the Z-axis offset for lightupair placement
   *
   * @since 1.0
   */
  public int getBrightLightZOffset() {
    return 0;
  }

  @Override
  public void onBlockAdded(World p_onBlockAdded_1_, BlockPos p_onBlockAdded_2_,
      IBlockState p_onBlockAdded_3_) {
    p_onBlockAdded_1_.scheduleUpdate(p_onBlockAdded_2_, this, this.tickRate(p_onBlockAdded_1_));
    super.onBlockAdded(p_onBlockAdded_1_, p_onBlockAdded_2_, p_onBlockAdded_3_);
  }

  /**
   * Gives a lit light its lightupair if it has none. Runs from the update {@link #onBlockAdded}
   * schedules (setblock, fill, clone, structures, WorldEdit), a tick late so a paste has finished
   * writing the floor below, and from every random tick (FAWE, and worlds that already hold dark
   * lit fixtures).
   */
  @Override
  public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
    super.updateTick(world, pos, state, rand);
    if (!world.isRemote && isLit(state)) {
      ensureAirLightBlock(world, pos);
    }
  }

  @Override
  public boolean onBlockActivated(World world,
      BlockPos pos,
      IBlockState state,
      EntityPlayer player,
      EnumHand hand,
      EnumFacing facing,
      float p_onBlockActivated_7_,
      float p_onBlockActivated_8_,
      float p_onBlockActivated_9_) {
    int currentState = state.getValue(STATE);

    if (currentState == STATE_RS_OFF || currentState == STATE_RS_ON) {
      world.setBlockState(pos, state.withProperty(STATE, STATE_MAN_OFF), 3);
      handleAirLightBlock(false, world, pos);
      if (player instanceof EntityPlayer && !world.isRemote) {
        player.sendStatusMessage(new TextComponentString("§6MANUAL Off"), (true));
      }
    } else if (currentState == STATE_MAN_OFF) {
      world.setBlockState(pos, state.withProperty(STATE, STATE_MAN_ON), 3);
      handleAirLightBlock(true, world, pos);
      if (player instanceof EntityPlayer && !world.isRemote) {
        player.sendStatusMessage(new TextComponentString("§6MANUAL On"), (true));
      }
    } else {
      boolean isPowered = world.isBlockPowered(pos);
      int autoState = isPowered ? STATE_RS_ON : STATE_RS_OFF;

      world.setBlockState(pos, state.withProperty(STATE, autoState), 3);
      handleAirLightBlock(isPowered, world, pos);
      if (player instanceof EntityPlayer && !world.isRemote) {
        String autoLog = "§6AUTOMATIC (Has Power: " + isPowered + ")";
        player.sendStatusMessage(new TextComponentString(autoLog), (true));
      }
    }

    return true;
  }

  @Override
  public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
    boolean shouldLight = false;
    int stateValue = state.getValue(STATE);
    if (stateValue == STATE_MAN_ON || stateValue == STATE_RS_ON) {
      shouldLight = true;
    }
    return shouldLight ? 15 : 0;
  }

  @Override
  public void breakBlock(World p_breakBlock_1_, BlockPos p_breakBlock_2_,
      IBlockState p_breakBlock_3_) {
    // Remove the light-up air it placed; an unlit light has none, and any below is another's
    if (isLit(p_breakBlock_3_)) {
      handleAirLightBlock(false, p_breakBlock_1_, p_breakBlock_2_, p_breakBlock_3_);
    }

    super.breakBlock(p_breakBlock_1_, p_breakBlock_2_, p_breakBlock_3_);
  }

  /**
   * Creates a new {@link BlockStateContainer} for the block with the required properties for
   * rotation and state.
   *
   * @return a new {@link BlockStateContainer} for the block
   *
   * @see Block#createBlockState()
   * @since 1.0
   */
  @Override
  @Nonnull
  protected net.minecraft.block.state.BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, FACING, STATE);
  }

  /**
   * Gets the {@link IBlockState} equivalent for this block using the specified {@code meta} value.
   *
   * @param meta the value to get the equivalent {@link IBlockState} of
   *
   * @return the {@link IBlockState} equivalent for the specified {@code meta} value
   *
   * @see Block#getStateFromMeta(int)
   * @since 1.0
   */
  @Override
  public IBlockState getStateFromMeta(int meta) {
    int stateVal = meta % 4;
    int facingVal = (meta - stateVal) / 4;

    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(facingVal))
        .withProperty(STATE, stateVal);
  }

  /**
   * Gets the equivalent {@link Integer} meta value for the specified {@link IBlockState} of this
   * block.
   *
   * @param state the {@link IBlockState} to get the equivalent {@link Integer} meta value for
   *
   * @return the equivalent {@link Integer} meta value for the specified {@link IBlockState}
   *
   * @see Block#getMetaFromState(IBlockState)
   * @since 1.0
   */
  @Override
  public int getMetaFromState(IBlockState state) {
    int facingVal = state.getValue(FACING).getHorizontalIndex() * 4;
    int stateVal = state.getValue(STATE);
    return facingVal + stateVal;
  }
}

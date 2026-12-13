package com.micatechnologies.minecraft.csm.venues.courts;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmFenceJoins;
import com.micatechnologies.minecraft.csm.codeutils.ICsmFence;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A court's chain-link fence ({@code court_fence}) and an indoor court's divider curtain
 * ({@code court_divider_curtain}): a post in the middle of the block and a panel to every side
 * that meets a fence, by CSM's one fence rule ({@link CsmFenceJoins}: any CSM fence or railing,
 * any fence or wall, a gate's post side, a solid face). They stack: the top course has the top
 * rail. The chain-link fence stacks with Building's chain-link (one stack group,
 * {@link ICsmFence#getFenceStackGroup()}), the curtain with itself. A chain-link fence may wear a windscreen,
 * drawn on the court side of the mesh; the divider is a solid vinyl course at the bottom and mesh
 * above. The chain-link's look is Building's, drawn again here (no dependency).
 *
 * <p><b>Metadata</b>: the windscreen's (or the curtain's) colour: fence 0 none, 1 green, 2 blue,
 * 3 black; curtain 0 green, 1 blue, 2 black, 3 grey. A sneak-click with an empty hand steps it.
 * Actual state: {@code north}, {@code south}, {@code east}, {@code west}, {@code top}.</p>
 *
 * <p><b>Steps (#428)</b>: the chain-link fence steps as Building's does, by the same rule
 * ({@link CsmFenceJoins#stepsUp}), with either fence on either level: where a run steps up a
 * block, the lower run's top course is a step post that rises a block, with a half panel (and its
 * windscreen) up to it, and the upper run carries its panel across to it. So the chain-link
 * fence's sides are a {@link Side} each. The curtain hangs from a pipe and does not step; its
 * sides stay booleans.</p>
 *
 * @since 2026.10
 */
public class BlockCourtFence extends AbstractBlock implements ICsmFence {

  /** The chain-link stack group, the same string as Building's chain-link fence's. */
  private static final String CHAIN_LINK_GROUP = "chainlink";

  /** The registry name, for the base constructor, which asks for it before fields are set. */
  private static final ThreadLocal<String> PENDING = new ThreadLocal<>();
  /** Whether it is the curtain, for the same reason. */
  private static final ThreadLocal<Boolean> PENDING_CURTAIN = new ThreadLocal<>();

  public static final PropertyInteger COLOUR = PropertyInteger.create("colour", 0, 3);
  /** The curtain's sides. */
  public static final PropertyBool NORTH = PropertyBool.create("north");
  public static final PropertyBool SOUTH = PropertyBool.create("south");
  public static final PropertyBool EAST = PropertyBool.create("east");
  public static final PropertyBool WEST = PropertyBool.create("west");
  /** The chain-link fence's sides: a panel, and whether the post steps up there (#428). */
  public static final PropertyEnum<Side> FENCE_NORTH = PropertyEnum.create("north", Side.class);
  public static final PropertyEnum<Side> FENCE_SOUTH = PropertyEnum.create("south", Side.class);
  public static final PropertyEnum<Side> FENCE_EAST = PropertyEnum.create("east", Side.class);
  public static final PropertyEnum<Side> FENCE_WEST = PropertyEnum.create("west", Side.class);
  public static final PropertyBool TOP = PropertyBool.create("top");

  private static final EnumFacing[] SIDES = {EnumFacing.NORTH, EnumFacing.SOUTH,
      EnumFacing.EAST, EnumFacing.WEST};

  private final boolean curtain;
  private final String registryName;

  /**
   * One side of the chain-link court fence: whether a panel runs out there (it joins what is
   * there, or meets a step post one block down), and whether the post steps up a block there.
   *
   * @since 2026.12
   */
  public enum Side implements IStringSerializable {
    NONE("none", false, false),
    PANEL("panel", true, false),
    /** A step with no panel under it: the run steps up from a course hung over an opening. */
    STEP("step", false, true),
    PANEL_STEP("panel_step", true, true);

    private final String name;
    private final boolean panel;
    private final boolean step;

    Side(String name, boolean panel, boolean step) {
      this.name = name;
      this.panel = panel;
      this.step = step;
    }

    /**
     * The side with these parts.
     *
     * @param panel a panel runs out that side
     * @param step  the post steps up there
     *
     * @return the side
     */
    public static Side of(boolean panel, boolean step) {
      return panel ? (step ? PANEL_STEP : PANEL) : (step ? STEP : NONE);
    }

    /** @return whether a panel runs out that side at the fence's own level */
    public boolean panel() {
      return panel;
    }

    /** @return whether the post rises a block there */
    public boolean step() {
      return step;
    }

    @Override
    @Nonnull
    public String getName() {
      return name;
    }
  }

  /**
   * Constructs a fence.
   *
   * @param registryName its registry name
   * @param curtain      the divider curtain rather than the chain-link
   */
  public BlockCourtFence(String registryName, boolean curtain) {
    super(stash(registryName, curtain), curtain ? SoundType.CLOTH : SoundType.METAL, "pickaxe",
        0, 1.5F, 3.0F, 0.0F, 0);
    this.curtain = curtain;
    this.registryName = registryName;
    PENDING.remove();
    PENDING_CURTAIN.remove();
    IBlockState base = blockState.getBaseState().withProperty(COLOUR, 0).withProperty(TOP, true);
    if (curtain) {
      base = base.withProperty(NORTH, false).withProperty(SOUTH, false)
          .withProperty(EAST, false).withProperty(WEST, false);
    } else {
      base = base.withProperty(FENCE_NORTH, Side.NONE).withProperty(FENCE_SOUTH, Side.NONE)
          .withProperty(FENCE_EAST, Side.NONE).withProperty(FENCE_WEST, Side.NONE);
    }
    setDefaultState(base);
  }

  private static Material stash(String registryName, boolean curtain) {
    PENDING.set(registryName);
    PENDING_CURTAIN.set(curtain);
    return curtain ? Material.CLOTH : Material.IRON;
  }

  private boolean curtain() {
    return registryName != null ? curtain : Boolean.TRUE.equals(PENDING_CURTAIN.get());
  }

  private static PropertyBool curtainSide(EnumFacing side) {
    switch (side) {
      case NORTH:
        return NORTH;
      case SOUTH:
        return SOUTH;
      case EAST:
        return EAST;
      default:
        return WEST;
    }
  }

  private static PropertyEnum<Side> fenceSide(EnumFacing side) {
    switch (side) {
      case NORTH:
        return FENCE_NORTH;
      case SOUTH:
        return FENCE_SOUTH;
      case EAST:
        return FENCE_EAST;
      default:
        return FENCE_WEST;
    }
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING.get();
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

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public BlockFaceShape getBlockFaceShape(@Nonnull IBlockAccess world, @Nonnull IBlockState state,
      @Nonnull BlockPos pos, @Nonnull EnumFacing face) {
    return BlockFaceShape.UNDEFINED;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    // Fence: 4 colours x 4^4 sides x top = 2,048 states; curtain: 4 x 2^4 x 2 = 128.
    if (curtain()) {
      return new CsmBlockStateContainer(this, COLOUR, NORTH, SOUTH, EAST, WEST, TOP);
    }
    return new CsmBlockStateContainer(this, COLOUR, FENCE_NORTH, FENCE_SOUTH, FENCE_EAST,
        FENCE_WEST, TOP);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(COLOUR, meta & 3);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(COLOUR);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    return getDefaultState();
  }

  @Override
  public String getFenceStackGroup() {
    return curtain ? getBlockRegistryName() : CHAIN_LINK_GROUP;
  }

  @Override
  public boolean canBeConnectedTo(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    return CsmFenceJoins.canBeConnectedTo(this, world, pos, facing);
  }

  @Override
  @Nonnull
  @SuppressWarnings("deprecation")
  public IBlockState getActualState(@Nonnull IBlockState state, IBlockAccess world,
      BlockPos pos) {
    String group = getFenceStackGroup();
    boolean top = !CsmFenceJoins.stacksWith(world, pos.up(), group);
    IBlockState actual = state.withProperty(TOP, top);
    for (EnumFacing side : SIDES) {
      if (curtain()) {
        actual = actual.withProperty(curtainSide(side), CsmFenceJoins.joins(world, pos, side));
      } else {
        actual = actual.withProperty(fenceSide(side),
            Side.of(CsmFenceJoins.panelOn(world, pos, side, group),
                top && CsmFenceJoins.stepsUp(world, pos, side, group)));
      }
    }
    return actual;
  }

  /** Whether anything runs out {@code side} in this actual state. */
  private boolean joined(IBlockState actual, EnumFacing side) {
    if (curtain()) {
      return actual.getValue(curtainSide(side));
    }
    Side s = actual.getValue(fenceSide(side));
    return s.panel() || s.step();
  }

  private boolean stepped(IBlockState actual, EnumFacing side) {
    return !curtain() && actual.getValue(fenceSide(side)).step();
  }

  /**
   * The boxes of the post and each joined panel, {@code top} tall; a step post and its step
   * panels a block taller (#428). Given the world, a chain-link fence that meets a step post one
   * block down also takes in the rest of the panel and the step post's column at its own height,
   * so nothing gets through the step above the step post's own boxes.
   */
  private List<AxisAlignedBB> boxes(IBlockState actual, double top, @Nullable IBlockAccess world,
      @Nullable BlockPos pos) {
    List<AxisAlignedBB> out = new ArrayList<>();
    boolean stepPost = false;
    for (EnumFacing side : SIDES) {
      stepPost |= stepped(actual, side);
    }
    out.add(new AxisAlignedBB(0.44, 0, 0.44, 0.56, stepPost ? top + 1 : top, 0.56));
    for (EnumFacing side : SIDES) {
      if (!joined(actual, side)) {
        continue;
      }
      double h = stepped(actual, side) ? top + 1 : top;
      int dx = side.getXOffset();
      int dz = side.getZOffset();
      double x0 = dx == 0 ? 0.47 : Math.min(0.5, 0.5 + dx * 0.5);
      double x1 = dx == 0 ? 0.53 : Math.max(0.5, 0.5 + dx * 0.5);
      double z0 = dz == 0 ? 0.47 : Math.min(0.5, 0.5 + dz * 0.5);
      double z1 = dz == 0 ? 0.53 : Math.max(0.5, 0.5 + dz * 0.5);
      out.add(new AxisAlignedBB(x0, 0, z0, x1, h, z1));
      if (!curtain() && world != null && pos != null
          && CsmFenceJoins.stepsDown(world, pos, side, getFenceStackGroup())) {
        out.add(new AxisAlignedBB(x0 + dx * 0.5, 0, z0 + dz * 0.5, x1 + dx * 0.5, top,
            z1 + dz * 0.5));
        out.add(new AxisAlignedBB(0.44 + dx, 0, 0.44 + dz, 0.56 + dx, top, 0.56 + dz));
      }
    }
    return out;
  }

  @Override
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState a = getActualState(state, source, pos);
    AxisAlignedBB u = null;
    for (AxisAlignedBB b : boxes(a, 1.0, null, null)) {
      u = u == null ? b : u.union(b);
    }
    return u;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(IBlockState state, @Nonnull World world, @Nonnull BlockPos pos,
      @Nonnull AxisAlignedBB entityBox, @Nonnull List<AxisAlignedBB> collidingBoxes,
      @Nullable Entity entity, boolean isActualState) {
    IBlockState a = isActualState ? state : getActualState(state, world, pos);
    double top = a.getValue(TOP) ? 1.5 : 1.0;
    for (AxisAlignedBB b : boxes(a, top, world, pos)) {
      addCollisionBoxToList(pos, entityBox, collidingBoxes, b);
    }
  }

  @Override
  public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
      EntityPlayer player, EnumHand hand, EnumFacing side, float hitX, float hitY, float hitZ) {
    if (!player.isSneaking() || !player.getHeldItem(hand).isEmpty()) {
      return false;
    }
    if (!world.isRemote) {
      int c = (state.getValue(COLOUR) + 1) & 3;
      world.setBlockState(pos, state.withProperty(COLOUR, c), 3);
      player.sendStatusMessage(new TextComponentTranslation(
          "csm.venues.courts." + (curtain ? "curtain" : "screen") + "." + c), true);
    }
    return true;
  }
}

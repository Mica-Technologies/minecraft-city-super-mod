package com.micatechnologies.minecraft.csm.constructionsite;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmFenceJoins;
import com.micatechnologies.minecraft.csm.codeutils.ICsmFence;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A fence that joins its neighbours the way a vanilla fence does, with a post at its centre and a
 * panel out to each side it connects on: the temporary site fence (plain, and with a privacy
 * screen), the silt fence, the permanent chain-link fence in two finishes, and the barbed-wire top
 * that goes on a chain-link fence.
 *
 * <p>They differ in their geometry, which lives in {@code dev-env-utils/scripts/gen_fencing.py},
 * in how tall they stand and what they join, so there is one class, constructed by registry name
 * like the other site blocks, and the name picks a {@link Kind}. The kind is handed across on the
 * thread, as {@link BlockSiteProp} does, because {@link AbstractBlock}'s constructor asks for the
 * registry name before this class's fields are set.</p>
 *
 * <h3>State</h3>
 *
 * <p>Nothing is stored. The four sides, whether the same family continues above and below, and
 * whether the post is a terminal -- an end, a corner or a junction, rather than a post in a
 * straight run -- are all actual state. Only a chain-link fence draws anything from the last
 * three: it stacks, so a tall fence is several blocks with one continuous post and mesh, the top
 * rail and post cap only on the top course, the tension wire only on the bottom one, and the
 * heavier terminal post wherever a run ends or turns.</p>
 *
 * <h3>Steps (#428)</h3>
 *
 * <p>A chain-link run that steps up or down a block, over a ledge or up a hill, is built the way a
 * real stepped fence is: the lower run's last post is a <em>step post</em> that rises a block,
 * with a half panel up to it, and the upper run carries its panel across to that post. The rule is
 * {@link CsmFenceJoins#stepsUp}: the lower fence is the top course of its run, the upper fence
 * stands diagonally above it, and the cell between (above the lower fence) is free -- air, or the
 * barbed top on the lower run. The step applies to the top course of a stacked lower run. So a
 * chain-link fence's sides are a {@link ChainSide} each (panel, tension wire, step), not a boolean,
 * and {@link #TERMINAL} and the wires count a step like any other panel.</p>
 *
 * <p>A barbed-wire top whose neighbour on a side is barbed wire one block down (the top on the
 * lower run, sitting on the step post) carries its strands across to the step post and stands a
 * second set of arms on its top ({@link BarbSide#STEP}), so the barbed wire steps with the fence.
 * A barbed top with nothing to join turns its arms along the fence under it.</p>
 *
 * <p>The fences join by CSM's one fence rule ({@link CsmFenceJoins}): any CSM fence or railing,
 * any vanilla fence or wall, a gate's post side and a solid face. The barbed-wire top is the
 * exception: it sits on top of a fence, so it joins only barbed wire (its own, and Furnishings'
 * Barbed Wire), and nothing else joins it. A chain-link fence stacks with any chain-link fence,
 * Venues' court fence included ({@link ICsmFence#getFenceStackGroup()}).</p>
 *
 * @version 1.0
 * @since 2026.9
 */
public class BlockSiteFence extends AbstractBlock implements ICsmFence {

  public static final PropertyBool NORTH = PropertyBool.create("north");
  public static final PropertyBool EAST = PropertyBool.create("east");
  public static final PropertyBool SOUTH = PropertyBool.create("south");
  public static final PropertyBool WEST = PropertyBool.create("west");
  /** The same family continues above or below. */
  public static final PropertyBool UP = PropertyBool.create("up");
  public static final PropertyBool DOWN = PropertyBool.create("down");
  /** The post ends, turns or branches a run, rather than standing in a straight one. */
  public static final PropertyBool TERMINAL = PropertyBool.create("terminal");
  /**
   * A chain-link fence's sides, in place of {@link #NORTH} to {@link #WEST} and {@link #DOWN}:
   * whether a panel runs out that side, whether it needs its tension wire, and whether the post
   * rises there as a step post (#428).
   */
  public static final PropertyEnum<ChainSide> CHAIN_NORTH =
      PropertyEnum.create("north", ChainSide.class);
  public static final PropertyEnum<ChainSide> CHAIN_EAST =
      PropertyEnum.create("east", ChainSide.class);
  public static final PropertyEnum<ChainSide> CHAIN_SOUTH =
      PropertyEnum.create("south", ChainSide.class);
  public static final PropertyEnum<ChainSide> CHAIN_WEST =
      PropertyEnum.create("west", ChainSide.class);
  /** The barbed-wire top's sides, in place of {@link #NORTH} to {@link #WEST}. */
  public static final PropertyEnum<BarbSide> BARB_NORTH =
      PropertyEnum.create("north", BarbSide.class);
  public static final PropertyEnum<BarbSide> BARB_EAST =
      PropertyEnum.create("east", BarbSide.class);
  public static final PropertyEnum<BarbSide> BARB_SOUTH =
      PropertyEnum.create("south", BarbSide.class);
  public static final PropertyEnum<BarbSide> BARB_WEST =
      PropertyEnum.create("west", BarbSide.class);
  /**
   * A barbed-wire top with no barbed wire to join stands its arms along a fence that runs along z
   * under it, rather than always along x.
   */
  public static final PropertyBool ALONG_Z = PropertyBool.create("along_z");

  private static final EnumFacing[] SIDES = {EnumFacing.NORTH, EnumFacing.EAST,
      EnumFacing.SOUTH, EnumFacing.WEST};

  /**
   * Steel that comes down by hand, for the same reason as the scaffold's: {@link Material#IRON}
   * drops nothing without a pickaxe.
   */
  private static final Material FENCE_STEEL = new Material(MapColor.IRON);

  /** Half the width of a panel's collision, and of its post's. */
  private static final double ARM = 1.0 / 16.0;
  private static final double POST = 1.5 / 16.0;

  private static final ThreadLocal<Kind> PENDING_KIND = new ThreadLocal<>();

  /**
   * The stack group of every chain-link fence: Building's two finishes and Venues' court fence,
   * which is drawn to the same look.
   */
  public static final String CHAIN_LINK_GROUP = "chainlink";
  /** The group of barbed wire: the chain-link top here and Furnishings' Barbed Wire. */
  public static final String BARBED_GROUP = "barbed";

  private final Kind kind;

  /**
   * The fences, in creative order.
   *
   * @since 1.0
   */
  public enum Kind {
    /** The panel fence around a building site, on concrete feet. */
    TEMPORARY("temp_fence", "temporary", true, 1.5, 28),
    /** The same, with green privacy screen on the mesh. */
    TEMPORARY_SCREENED("temp_fence_screened", "temporary", true, 1.5, 28),
    /** Black geotextile on wooden stakes, low along a site's edge. */
    SILT("silt_fence", "silt", false, 0.75, 14),
    /** Permanent galvanized chain-link, one block tall, stacking. */
    CHAIN_LINK("chainlink_fence", CHAIN_LINK_GROUP, true, 1.5, 16),
    /** Permanent chain-link, black vinyl-coated. */
    CHAIN_LINK_BLACK("chainlink_fence_black", CHAIN_LINK_GROUP, true, 1.5, 16),
    /** Barbed-wire arms and strands, on top of a chain-link fence. */
    BARBED_TOP("chainlink_barbed_top", BARBED_GROUP, true, 1.0, 10);

    private final String registryName;
    private final String family;
    private final boolean steel;
    private final double collisionHeight;
    private final double selectionHeight;

    Kind(String registryName, String family, boolean steel, double collisionHeight,
        int selectionHeight16) {
      this.registryName = registryName;
      this.family = family;
      this.steel = steel;
      this.collisionHeight = collisionHeight;
      this.selectionHeight = selectionHeight16 / 16.0;
    }

    /**
     * The registry name.
     *
     * @return the registry name
     *
     * @since 1.0
     */
    public String getRegistryName() {
      return registryName;
    }

    /**
     * The kind with {@code registryName}.
     *
     * @param registryName a registry name
     *
     * @return the kind
     *
     * @throws IllegalArgumentException if no fence has that name
     * @since 1.0
     */
    public static Kind byRegistryName(String registryName) {
      for (Kind k : values()) {
        if (k.registryName.equals(registryName)) {
          return k;
        }
      }
      throw new IllegalArgumentException("No site fence named " + registryName);
    }
  }

  /**
   * One side of a chain-link fence (#428).
   *
   * <ul>
   *   <li>a <b>panel</b> runs out that side: it joins what is there, or meets a step post one
   *   block down;</li>
   *   <li>the panel is <b>wired</b>: its tension wire runs along the bottom, because the fence
   *   below does not carry the mesh on under it (#400);</li>
   *   <li>the post <b>steps</b> up there: it is the top course, and the same fence stands one
   *   block up on that side, so the post rises a block with a half panel up to it. The panel
   *   below it then carries its mesh on up rather than wearing the top rail.</li>
   * </ul>
   *
   * @since 2026.12
   */
  public enum ChainSide implements IStringSerializable {
    NONE("none", false, false, false),
    PANEL("panel", true, false, false),
    WIRED("wired", true, true, false),
    /** A step with no panel under it: the run steps up from a course hung over an opening. */
    STEP("step", false, false, true),
    PANEL_STEP("panel_step", true, false, true),
    WIRED_STEP("wired_step", true, true, true);

    private final String name;
    private final boolean panel;
    private final boolean wired;
    private final boolean step;

    ChainSide(String name, boolean panel, boolean wired, boolean step) {
      this.name = name;
      this.panel = panel;
      this.wired = wired;
      this.step = step;
    }

    /**
     * The side with these parts. A wire needs a panel to run along, so one without is dropped.
     *
     * @param panel a panel runs out that side
     * @param wired its tension wire runs along the bottom
     * @param step  the post steps up there
     *
     * @return the side
     *
     * @since 2026.12
     */
    public static ChainSide of(boolean panel, boolean wired, boolean step) {
      if (!panel) {
        return step ? STEP : NONE;
      }
      if (wired) {
        return step ? WIRED_STEP : WIRED;
      }
      return step ? PANEL_STEP : PANEL;
    }

    /** @return whether a panel runs out that side, at the fence's own level */
    public boolean panel() {
      return panel;
    }

    /** @return whether the panel's tension wire is drawn */
    public boolean wired() {
      return wired;
    }

    /** @return whether the post rises a block there as a step post */
    public boolean step() {
      return step;
    }

    /** @return whether anything at all goes out that side */
    public boolean any() {
      return panel || step;
    }

    @Override
    @Nonnull
    public String getName() {
      return name;
    }
  }

  /**
   * One side of a barbed-wire top.
   *
   * @since 2026.12
   */
  public enum BarbSide implements IStringSerializable {
    NONE("none"),
    /** Barbed wire beside it: the strands run out to it. */
    JOIN("join"),
    /**
     * Barbed wire one block down beside it, with that cell free: the top on the lower run of a
     * stepped chain-link fence. The strands run on to the step post's line and a second set of
     * arms stands on the step post's top (#428).
     */
    STEP("step");

    private final String name;

    BarbSide(String name) {
      this.name = name;
    }

    @Override
    @Nonnull
    public String getName() {
      return name;
    }
  }

  /**
   * Constructs a {@link BlockSiteFence}.
   *
   * @param registryName which fence, by the registry name of its {@link Kind}
   *
   * @since 1.0
   */
  public BlockSiteFence(String registryName) {
    this(Kind.byRegistryName(registryName));
  }

  private BlockSiteFence(Kind kind) {
    super(pendingMaterial(kind), kind.steel ? SoundType.METAL : SoundType.WOOD,
        kind.steel ? "pickaxe" : "axe", 0, kind.steel ? 1.5F : 0.8F, 6F, 0F, 0);
    this.kind = kind;
    PENDING_KIND.remove();
  }

  private static Material pendingMaterial(Kind kind) {
    PENDING_KIND.set(kind);
    return kind.steel ? FENCE_STEEL : Material.WOOD;
  }

  private Kind kind() {
    return kind != null ? kind : PENDING_KIND.get();
  }

  @Override
  public String getBlockRegistryName() {
    return kind().registryName;
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    // Chain-link: 6^4 sides x up x terminal = 5,184 states. Barbed top: 3^4 x along_z = 162.
    // The others: 2^7 = 128.
    if (chainLink()) {
      return new CsmBlockStateContainer(this, CHAIN_NORTH, CHAIN_EAST, CHAIN_SOUTH, CHAIN_WEST,
          UP, TERMINAL);
    }
    if (barbed()) {
      return new CsmBlockStateContainer(this, BARB_NORTH, BARB_EAST, BARB_SOUTH, BARB_WEST,
          ALONG_Z);
    }
    return new CsmBlockStateContainer(this, NORTH, EAST, SOUTH, WEST, UP, DOWN, TERMINAL);
  }

  /** A chain-link fence, the one kind with a tension wire and steps. */
  private boolean chainLink() {
    return CHAIN_LINK_GROUP.equals(kind().family);
  }

  private static PropertyEnum<ChainSide> chainSide(EnumFacing side) {
    switch (side) {
      case NORTH:
        return CHAIN_NORTH;
      case EAST:
        return CHAIN_EAST;
      case SOUTH:
        return CHAIN_SOUTH;
      default:
        return CHAIN_WEST;
    }
  }

  private static PropertyEnum<BarbSide> barbSide(EnumFacing side) {
    switch (side) {
      case NORTH:
        return BARB_NORTH;
      case EAST:
        return BARB_EAST;
      case SOUTH:
        return BARB_SOUTH;
      default:
        return BARB_WEST;
    }
  }

  private static PropertyBool plainSide(EnumFacing side) {
    switch (side) {
      case NORTH:
        return NORTH;
      case EAST:
        return EAST;
      case SOUTH:
        return SOUTH;
      default:
        return WEST;
    }
  }

  /** Whether anything at all runs out {@code side} of a fence in this actual state. */
  private boolean sideJoined(IBlockState actual, EnumFacing side) {
    if (chainLink()) {
      return actual.getValue(chainSide(side)).any();
    }
    if (barbed()) {
      return actual.getValue(barbSide(side)) != BarbSide.NONE;
    }
    return actual.getValue(plainSide(side));
  }

  /** Whether a chain-link fence in this actual state is a step post on any side. */
  private static boolean stepPost(IBlockState actual) {
    for (EnumFacing side : SIDES) {
      if (actual.getValue(chainSide(side)).step()) {
        return true;
      }
    }
    return false;
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState();
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return 0;
  }

  @Override
  public String getFenceStackGroup() {
    return kind().family;
  }

  private boolean barbed() {
    return BARBED_GROUP.equals(kind().family);
  }

  /** The barbed-wire top takes only barbed wire; every other site fence takes any fence. */
  @Override
  public boolean acceptsFenceJoin(IBlockAccess world, BlockPos pos, IBlockState state,
      EnumFacing side) {
    return !barbed() || CsmFenceJoins.stacksWith(world, pos.offset(side), BARBED_GROUP);
  }

  @Override
  public boolean canBeConnectedTo(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    return CsmFenceJoins.canBeConnectedTo(this, world, pos, facing);
  }

  /**
   * A barbed-wire top's side: barbed wire beside it joins; barbed wire one block down beside it,
   * with the cell between free, is the top on the lower run of a step (#428).
   */
  private static BarbSide barbSide(IBlockAccess world, BlockPos pos, EnumFacing side) {
    BlockPos beside = pos.offset(side);
    if (CsmFenceJoins.stacksWith(world, beside, BARBED_GROUP)) {
      return BarbSide.JOIN;
    }
    if (CsmFenceJoins.stacksWith(world, beside.down(), BARBED_GROUP)
        && !world.getBlockState(beside).isNormalCube()) {
      return BarbSide.STEP;
    }
    return BarbSide.NONE;
  }

  /**
   * Whether a post with these sides joined stands in a straight run, rather than ending, turning
   * or branching one (a terminal post).
   *
   * @return true for exactly two opposite sides
   */
  static boolean straight(boolean n, boolean e, boolean s, boolean w) {
    return (n && s && !e && !w) || (e && w && !n && !s);
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess worldIn,
      @Nonnull BlockPos pos) {
    if (chainLink()) {
      return chainLinkState(state, worldIn, pos);
    }
    if (barbed()) {
      return barbedState(state, worldIn, pos);
    }
    boolean n = CsmFenceJoins.joins(worldIn, pos, EnumFacing.NORTH);
    boolean e = CsmFenceJoins.joins(worldIn, pos, EnumFacing.EAST);
    boolean s = CsmFenceJoins.joins(worldIn, pos, EnumFacing.SOUTH);
    boolean w = CsmFenceJoins.joins(worldIn, pos, EnumFacing.WEST);
    String group = kind().family;
    return state.withProperty(NORTH, n).withProperty(EAST, e)
        .withProperty(SOUTH, s).withProperty(WEST, w)
        .withProperty(UP, CsmFenceJoins.stacksWith(worldIn, pos.up(), group))
        .withProperty(DOWN, CsmFenceJoins.stacksWith(worldIn, pos.down(), group))
        .withProperty(TERMINAL, !straight(n, e, s, w));
  }

  /**
   * A chain-link fence's sides. A panel runs out a side the fence joins, or where a step post
   * stands one block down; the post steps up where the same fence stands one block up (#428); a
   * panel is wired unless the fence below carries its own panel on that side under it (#400).
   * {@link #TERMINAL} counts a step side like any other, so a step post at the end of a run, or
   * where it turns, is a terminal post.
   */
  private IBlockState chainLinkState(IBlockState state, IBlockAccess world, BlockPos pos) {
    String group = kind().family;
    boolean up = CsmFenceJoins.stacksWith(world, pos.up(), group);
    boolean below = CsmFenceJoins.stacksWith(world, pos.down(), group);
    IBlockState actual = state.withProperty(UP, up);
    boolean[] any = new boolean[4];
    for (int i = 0; i < SIDES.length; i++) {
      EnumFacing side = SIDES[i];
      boolean panel = CsmFenceJoins.panelOn(world, pos, side, group);
      boolean wired = panel
          && !(below && CsmFenceJoins.panelOn(world, pos.down(), side, group));
      boolean step = !up && CsmFenceJoins.stepsUp(world, pos, side, group);
      ChainSide value = ChainSide.of(panel, wired, step);
      any[i] = value.any();
      actual = actual.withProperty(chainSide(side), value);
    }
    return actual.withProperty(TERMINAL, !straight(any[0], any[1], any[2], any[3]));
  }

  /**
   * A barbed-wire top's sides, and with nothing to join, which way its arms stand: along the fence
   * under it.
   */
  private IBlockState barbedState(IBlockState state, IBlockAccess world, BlockPos pos) {
    IBlockState actual = state;
    boolean lone = true;
    for (EnumFacing side : SIDES) {
      BarbSide value = barbSide(world, pos, side);
      lone &= value == BarbSide.NONE;
      actual = actual.withProperty(barbSide(side), value);
    }
    boolean alongZ = false;
    if (lone) {
      BlockPos under = pos.down();
      alongZ = (CsmFenceJoins.joins(world, under, EnumFacing.NORTH)
          || CsmFenceJoins.joins(world, under, EnumFacing.SOUTH))
          && !CsmFenceJoins.joins(world, under, EnumFacing.EAST)
          && !CsmFenceJoins.joins(world, under, EnumFacing.WEST);
    }
    return actual.withProperty(ALONG_Z, alongZ);
  }

  /**
   * The post and a panel out to each joined side, {@code height} tall. A chain-link step post, and
   * its panel on each step side, stand {@code stepHeight} tall, a block more. Given the world, a
   * chain-link fence that meets a step post one block down also takes in the rest of the panel and
   * the step post's column at its own height, so nothing gets through the step above the step
   * post's own boxes, which an entity standing a block or more above it no longer asks for.
   */
  private List<AxisAlignedBB> boxes(IBlockState actual, double height, double arm,
      @Nullable IBlockAccess world, @Nullable BlockPos pos) {
    double lo = 0.5 - arm;
    double hi = 0.5 + arm;
    boolean chain = chainLink();
    boolean stepPost = chain && stepPost(actual);
    double stepHeight = height + 1.0;
    List<AxisAlignedBB> out = new ArrayList<>();
    out.add(new AxisAlignedBB(0.5 - POST, 0, 0.5 - POST, 0.5 + POST,
        stepPost ? stepHeight : height, 0.5 + POST));
    for (EnumFacing side : SIDES) {
      if (!sideJoined(actual, side)) {
        continue;
      }
      double top = chain && actual.getValue(chainSide(side)).step() ? stepHeight : height;
      int dx = side.getXOffset();
      int dz = side.getZOffset();
      // From the post's centre out to the cell's edge on that side.
      double x0 = dx == 0 ? lo : Math.min(0.5, 0.5 + dx * 0.5);
      double x1 = dx == 0 ? hi : Math.max(0.5, 0.5 + dx * 0.5);
      double z0 = dz == 0 ? lo : Math.min(0.5, 0.5 + dz * 0.5);
      double z1 = dz == 0 ? hi : Math.max(0.5, 0.5 + dz * 0.5);
      out.add(new AxisAlignedBB(x0, 0, z0, x1, top, z1));
      if (chain && world != null && pos != null
          && CsmFenceJoins.stepsDown(world, pos, side, kind().family)) {
        // On across the edge to the step post's centre, and the step post itself.
        out.add(new AxisAlignedBB(x0 + dx * 0.5, 0, z0 + dz * 0.5, x1 + dx * 0.5, height,
            z1 + dz * 0.5));
        double cx = 0.5 + dx;
        double cz = 0.5 + dz;
        out.add(new AxisAlignedBB(cx - POST, 0, cz - POST, cx + POST, height, cz + POST));
      }
    }
    return out;
  }

  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(IBlockState state, @Nonnull World worldIn,
      @Nonnull BlockPos pos, @Nonnull AxisAlignedBB entityBox,
      @Nonnull List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn,
      boolean isActualState) {
    IBlockState actual = isActualState ? state : state.getActualState(worldIn, pos);
    for (AxisAlignedBB box : boxes(actual, kind().collisionHeight, ARM, worldIn, pos)) {
      addCollisionBoxToList(pos, entityBox, collidingBoxes, box);
    }
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState actual = state.getActualState(source, pos);
    AxisAlignedBB union = null;
    for (AxisAlignedBB box : boxes(actual, kind().selectionHeight, POST, null, null)) {
      union = union == null ? box : union.union(box);
    }
    return union;
  }

  @Override
  @Nonnull
  public BlockFaceShape getBlockFaceShape(IBlockAccess worldIn, IBlockState state, BlockPos pos,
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

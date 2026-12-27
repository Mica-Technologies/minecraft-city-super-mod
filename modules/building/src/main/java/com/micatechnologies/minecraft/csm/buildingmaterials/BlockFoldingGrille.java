package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.api.CsmDoorControl;
import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A folding security grille, the side-folding kind a mall shop closes with (#426): placed a block
 * at a time along its track like a fence -- straight, or round a corner as a quarter circle -- and
 * stacked to the opening's height, with a {@link BlockFoldingGrillePocket pocket} at one end of the
 * run, which it folds away into, or at both, where it parts in the middle and each half folds into
 * its own pocket.
 *
 * <p>Click a pocket, or a block of its half, and that half folds away or comes out; a redstone
 * signal on any block of the run, or a linked wall control, moves both halves together. Like the
 * garage doors it costs nothing at rest: a closed or open grille is baked models alone. While a
 * half moves, its pocket holds a {@link TileEntityFoldingGrille} and draws it, and every block of
 * the half is {@link Motion#MOVING}, which draws only the track.</p>
 *
 * <p>Stored: {@link #MOTION} and {@link #AXIS} (which way a block with no neighbours runs, from
 * where it was placed). Everything else is actual state: the {@link Shape} from the blocks beside
 * it, the free ends that carry the lead post, and whether it is the top course, which carries the
 * track. The models come from {@code dev-env-utils/scripts/gen_folding_grilles.py}.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class BlockFoldingGrille extends AbstractBlock implements CsmDoorControl.Door {

  /**
   * Where a block of grille is: closed, open (folded into its pocket), or part of a half that is
   * moving, which its pocket draws.
   *
   * @since 1.0
   */
  public enum Motion implements IStringSerializable {
    CLOSED, OPEN, MOVING;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  /**
   * Which way the grille runs through a block: straight east-west or north-south, or round a
   * corner between the two sides named.
   *
   * @since 1.0
   */
  public enum Shape implements IStringSerializable {
    X, Z, NE, ES, SW, WN;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }
  }

  public static final PropertyEnum<Motion> MOTION = PropertyEnum.create("motion", Motion.class);
  public static final PropertyEnum<EnumFacing.Axis> AXIS = PropertyEnum.create("axis",
      EnumFacing.Axis.class, EnumFacing.Axis.X, EnumFacing.Axis.Z);
  public static final PropertyEnum<Shape> SHAPE = PropertyEnum.create("shape", Shape.class);
  /** A free end on the west (x) or north (z) side: a closed grille's lead post. */
  public static final PropertyBool END_LO = PropertyBool.create("end_lo");
  /** A free end on the east (x) or south (z) side. */
  public static final PropertyBool END_HI = PropertyBool.create("end_hi");
  public static final PropertyBool UP = PropertyBool.create("up");

  /** The longest run, in blocks, a click follows. */
  static final int MAX_RUN = 64;
  /** The tallest grille, in blocks. */
  static final int MAX_HEIGHT = 16;

  private static final Material GRILLE_STEEL = new Material(MapColor.IRON);

  /**
   * Where each moving block asked about this tick has its base and its run's pockets, per world.
   * Collision asks for every entity near a moving grille, several times a tick, and following a
   * long run each time is hundreds of block reads.
   */
  private static final Map<World, TickRuns> TICK_RUNS =
      Collections.synchronizedMap(new WeakHashMap<>());

  /** One world's answers for one tick. */
  private static final class TickRuns {

    private long tick = Long.MIN_VALUE;
    private final Map<BlockPos, BlockPos[]> runs = new HashMap<>();
  }

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  // Shapes, drawn for x and ne and turned for the rest. SHARED with gen_folding_grilles.
  private static final AxisAlignedBB SELECT_X = new AxisAlignedBB(0, 0, 6 / 16.0, 1, 1, 10 / 16.0);
  private static final AxisAlignedBB HEAD_X =
      new AxisAlignedBB(0, 14 / 16.0, 6 / 16.0, 1, 1, 10 / 16.0);
  private static final AxisAlignedBB PLANE_X =
      new AxisAlignedBB(0, 0, 7.5 / 16.0, 1, 1, 8.5 / 16.0);
  private static final AxisAlignedBB SELECT_NE = new AxisAlignedBB(6 / 16.0, 0, 0, 1, 1, 10 / 16.0);
  private static final AxisAlignedBB HEAD_NE =
      new AxisAlignedBB(6 / 16.0, 14 / 16.0, 0, 1, 1, 10 / 16.0);
  /** The quarter circle round the north-east corner, as three boxes. */
  private static final AxisAlignedBB[] PLANE_NE = {
      new AxisAlignedBB(7.5 / 16.0, 0, 0, 9 / 16.0, 1, 3.5 / 16.0),
      new AxisAlignedBB(8.5 / 16.0, 0, 3 / 16.0, 13 / 16.0, 1, 7.5 / 16.0),
      new AxisAlignedBB(12.5 / 16.0, 0, 7.5 / 16.0, 1, 1, 9 / 16.0)};

  private final String registryName;

  /**
   * Constructs a {@link BlockFoldingGrille}.
   *
   * @param registryName {@code folding_grille_<finish>}
   *
   * @since 1.0
   */
  public BlockFoldingGrille(String registryName) {
    super(pendingMaterial(registryName), SoundType.METAL, "pickaxe", 0, 2F, 10F, 0F, 0);
    this.registryName = registryName;
    setDefaultState(blockState.getBaseState().withProperty(MOTION, Motion.CLOSED)
        .withProperty(AXIS, EnumFacing.Axis.X));
    PENDING_REGISTRY_NAME.remove();
  }

  private static Material pendingMaterial(String registryName) {
    PENDING_REGISTRY_NAME.set(registryName);
    return GRILLE_STEEL;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  /**
   * The finish, which names the textures: {@code aluminium}, {@code bronze} or {@code white}.
   *
   * @return the finish
   *
   * @since 1.0
   */
  public String finish() {
    return getBlockRegistryName().substring("folding_grille_".length());
  }

  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    return new CsmBlockStateContainer(this, MOTION, AXIS, SHAPE, END_LO, END_HI, UP);
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(MOTION, Motion.values()[Math.min(2, meta & 3)])
        .withProperty(AXIS, (meta & 4) != 0 ? EnumFacing.Axis.Z : EnumFacing.Axis.X);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(MOTION).ordinal()
        | (state.getValue(AXIS) == EnumFacing.Axis.Z ? 4 : 0);
  }

  /**
   * Runs across the player's view, as a grille drawn across a shop front does, and joins the
   * motion of a grille it is added to, so a block added to an open grille is open too.
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    IBlockState state = getDefaultState()
        .withProperty(AXIS, placer.getHorizontalFacing().rotateY().getAxis());
    for (EnumFacing side : EnumFacing.values()) {
      IBlockState other = worldIn.getBlockState(pos.offset(side));
      if (other.getBlock() == this && other.getValue(MOTION) != Motion.MOVING) {
        return state.withProperty(MOTION, other.getValue(MOTION));
      }
    }
    return state;
  }

  // --- the run ------------------------------------------------------------------------------------

  /**
   * Whether the grille at {@code cell} carries on through its side {@code d}: into more of the
   * same grille, or into a pocket whose mouth faces it.
   */
  boolean joins(IBlockAccess world, BlockPos cell, EnumFacing d) {
    IBlockState other = world.getBlockState(cell.offset(d));
    if (other.getBlock() == this) {
      return true;
    }
    return other.getBlock() instanceof BlockFoldingGrillePocket
        && other.getValue(BlockFoldingGrillePocket.FACING) == d.getOpposite();
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess worldIn,
      @Nonnull BlockPos pos) {
    boolean n = joins(worldIn, pos, EnumFacing.NORTH);
    boolean e = joins(worldIn, pos, EnumFacing.EAST);
    boolean s = joins(worldIn, pos, EnumFacing.SOUTH);
    boolean w = joins(worldIn, pos, EnumFacing.WEST);
    Shape shape = null;
    if (n && e && !s && !w) {
      shape = Shape.NE;
    } else if (e && s && !n && !w) {
      shape = Shape.ES;
    } else if (s && w && !n && !e) {
      shape = Shape.SW;
    } else if (w && n && !e && !s) {
      shape = Shape.WN;
    }
    boolean lo = false;
    boolean hi = false;
    if (shape == null) {
      EnumFacing.Axis axis;
      if ((e || w) && !(n || s)) {
        axis = EnumFacing.Axis.X;
      } else if ((n || s) && !(e || w)) {
        axis = EnumFacing.Axis.Z;
      } else {
        axis = state.getValue(AXIS);
      }
      shape = axis == EnumFacing.Axis.X ? Shape.X : Shape.Z;
      lo = axis == EnumFacing.Axis.X ? !w : !n;
      hi = axis == EnumFacing.Axis.X ? !e : !s;
    }
    return state.withProperty(SHAPE, shape).withProperty(END_LO, lo).withProperty(END_HI, hi)
        .withProperty(UP, worldIn.getBlockState(pos.up()).getBlock() == this);
  }

  /** A run of grille along its bottom course, in order, and the pocket at each end, if any. */
  static final class Run {

    final List<BlockPos> cells;
    @Nullable
    final BlockPos pocketA;
    @Nullable
    final BlockPos pocketB;

    Run(List<BlockPos> cells, @Nullable BlockPos pocketA, @Nullable BlockPos pocketB) {
      this.cells = cells;
      this.pocketA = pocketA;
      this.pocketB = pocketB;
    }
  }

  /**
   * Whether the grille still stands across this block of a moving or stopped half: asked of the
   * half's own tile entity, in the pocket at either end of the run. True when no half claims it.
   */
  private boolean covered(World world, BlockPos pos) {
    TickRuns seen = TICK_RUNS.computeIfAbsent(world, w -> new TickRuns());
    if (seen.tick != world.getTotalWorldTime()) {
      seen.tick = world.getTotalWorldTime();
      seen.runs.clear();
    }
    // The base, then the run's two pockets.
    BlockPos[] found = seen.runs.computeIfAbsent(pos.toImmutable(), p -> {
      BlockPos b = bottom(world, p);
      Run run = run(world, b);
      return new BlockPos[]{b, run.pocketA, run.pocketB};
    });
    BlockPos base = found[0];
    for (int i = 1; i < found.length; i++) {
      BlockPos pocket = found[i];
      if (pocket == null) {
        continue;
      }
      TileEntity te = world.getTileEntity(pocket);
      if (te instanceof TileEntityFoldingGrille) {
        Boolean covers = ((TileEntityFoldingGrille) te).covers(base);
        if (covers != null) {
          return covers;
        }
      }
    }
    return true;
  }

  /** The bottom block of the column of this grille at {@code pos}. */
  BlockPos bottom(World world, BlockPos pos) {
    BlockPos p = pos;
    for (int i = 0; i < MAX_HEIGHT && world.getBlockState(p.down()).getBlock() == this; i++) {
      p = p.down();
    }
    return p.toImmutable();
  }

  /** How many blocks of this grille stand in the column from {@code bottom} up. */
  int height(World world, BlockPos bottom) {
    int h = 1;
    while (h < MAX_HEIGHT && world.getBlockState(bottom.up(h)).getBlock() == this) {
      h++;
    }
    return h;
  }

  /**
   * The run the bottom-course block {@code start} is part of: followed both ways along the
   * grille, straight on where it can, until it ends or goes into a pocket.
   */
  Run run(World world, BlockPos start) {
    List<EnumFacing> ways = new ArrayList<>(2);
    for (EnumFacing h : EnumFacing.HORIZONTALS) {
      if (ways.size() < 2 && joins(world, start, h)) {
        ways.add(h);
      }
    }
    Set<BlockPos> seen = new HashSet<>();
    seen.add(start);
    List<BlockPos> a = new ArrayList<>();
    List<BlockPos> b = new ArrayList<>();
    BlockPos endA = ways.size() > 0 ? walk(world, start, ways.get(0), a, seen) : null;
    BlockPos endB = ways.size() > 1 ? walk(world, start, ways.get(1), b, seen) : null;
    Collections.reverse(a);
    List<BlockPos> cells = new ArrayList<>(a.size() + b.size() + 1);
    cells.addAll(a);
    cells.add(start);
    cells.addAll(b);
    return new Run(cells, endA, endB);
  }

  /** Walks from {@code from} through its side {@code d}; returns the pocket it ends in, or null. */
  @Nullable
  private BlockPos walk(World world, BlockPos from, EnumFacing d, List<BlockPos> out,
      Set<BlockPos> seen) {
    BlockPos cur = from;
    EnumFacing way = d;
    while (way != null && out.size() < MAX_RUN) {
      BlockPos next = cur.offset(way);
      IBlockState s = world.getBlockState(next);
      if (s.getBlock() instanceof BlockFoldingGrillePocket) {
        return next.toImmutable();
      }
      if (s.getBlock() != this || !seen.add(next.toImmutable())) {
        return null;
      }
      out.add(next.toImmutable());
      EnumFacing back = way.getOpposite();
      EnumFacing nextWay = null;
      if (joins(world, next, way)) {
        nextWay = way;
      } else {
        for (EnumFacing h : EnumFacing.HORIZONTALS) {
          if (h != back && joins(world, next, h)) {
            nextWay = h;
            break;
          }
        }
      }
      cur = next;
      way = nextWay;
    }
    return null;
  }

  /**
   * How many blocks of the run, from the pocket's end, are the pocket's half: all of them if it
   * is the only pocket, else half, the odd block going to the pocket at the lower position so both
   * ends agree.
   */
  static int share(Run run, BlockPos pocket) {
    int n = run.cells.size();
    BlockPos other = pocket.equals(run.pocketA) ? run.pocketB : run.pocketA;
    if (other == null) {
      return n;
    }
    return pocket.compareTo(other) < 0 ? (n + 1) / 2 : n / 2;
  }

  /**
   * The pocket's half of the run, from the pocket out, followed by the block beyond it -- the
   * other half's first block, the other pocket, or nothing -- which the renderer turns the last
   * block of the half toward.
   */
  static List<BlockPos> halfPath(Run run, BlockPos pocket) {
    List<BlockPos> ordered = new ArrayList<>(run.cells);
    BlockPos other = run.pocketB;
    if (!pocket.equals(run.pocketA)) {
      Collections.reverse(ordered);
      other = run.pocketA;
    }
    int mine = share(run, pocket);
    List<BlockPos> path = new ArrayList<>(mine + 2);
    path.add(pocket);
    path.addAll(ordered.subList(0, mine));
    if (mine < ordered.size()) {
      path.add(ordered.get(mine));
    } else if (other != null) {
      path.add(other);
    }
    return path;
  }

  // --- commands -----------------------------------------------------------------------------------

  /**
   * Obeys a command for one half: the half that folds into {@code pocket}, the pocket block on
   * the run's bottom course.
   *
   * @return whether there was a half there
   */
  boolean commandHalf(World world, Run run, BlockPos pocket, BlockGarageDoor.Command command) {
    IBlockState ps = world.getBlockState(pocket);
    if (!(ps.getBlock() instanceof BlockFoldingGrillePocket)) {
      return false;
    }
    if (ps.getValue(BlockFoldingGrillePocket.MOVING)) {
      TileEntity te = world.getTileEntity(pocket);
      if (te instanceof TileEntityFoldingGrille) {
        ((TileEntityFoldingGrille) te).command(command, world.getTotalWorldTime());
      }
      return true;
    }
    List<BlockPos> path = halfPath(run, pocket);
    int mine = share(run, pocket);
    if (mine == 0) {
      return false;
    }
    IBlockState first = world.getBlockState(path.get(1));
    if (first.getBlock() != this || first.getValue(MOTION) == Motion.MOVING) {
      return false;
    }
    boolean open = first.getValue(MOTION) == Motion.OPEN;
    int dir;
    switch (command) {
      case OPEN:
        dir = open ? 0 : 1;
        break;
      case CLOSE:
        dir = open ? -1 : 0;
        break;
      case STOP:
        dir = 0;
        break;
      default:
        dir = open ? -1 : 1;
        break;
    }
    if (dir == 0) {
      return true;
    }
    int height = height(world, path.get(1));
    for (int i = 1; i <= mine; i++) {
      setColumn(world, path.get(i), height, Motion.MOVING);
    }
    world.setBlockState(pocket, ps.withProperty(BlockFoldingGrillePocket.MOVING, true), 3);
    TileEntity te = world.getTileEntity(pocket);
    if (te instanceof TileEntityFoldingGrille) {
      ((TileEntityFoldingGrille) te).begin(path, mine, height, open ? 1.0 : 0.0, dir,
          world.getTotalWorldTime());
    }
    world.playSound(null, pocket, SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS,
        0.6F, 0.8F);
    return true;
  }

  /** Sets a column of this grille, from {@code bottom} up {@code height} blocks, to {@code to}. */
  void setColumn(World world, BlockPos bottom, int height, Motion to) {
    for (int j = 0; j < height; j++) {
      BlockPos p = bottom.up(j);
      IBlockState s = world.getBlockState(p);
      if (s.getBlock() == this && s.getValue(MOTION) != to) {
        world.setBlockState(p, s.withProperty(MOTION, to), 2);
      }
    }
  }

  /**
   * Ends a half's move: every block of it set to rest open or closed, and its pocket to rest.
   * Called by the pocket's tile entity when the time is up, and when the pocket is broken
   * mid-move.
   *
   * @since 1.0
   */
  void finish(World world, List<BlockPos> path, int mine, int height, boolean opened) {
    Motion to = opened ? Motion.OPEN : Motion.CLOSED;
    for (int i = 1; i <= mine && i < path.size(); i++) {
      BlockPos p = path.get(i);
      for (int j = 0; j < height; j++) {
        IBlockState s = world.getBlockState(p.up(j));
        if (s.getBlock() == this && s.getValue(MOTION) == Motion.MOVING) {
          world.setBlockState(p.up(j), s.withProperty(MOTION, to), 3);
        }
      }
    }
    world.playSound(null, path.get(0), SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS,
        0.5F, 0.8F);
  }

  /**
   * Obeys a command given to the whole run of grille the block at {@code pos} belongs to: both
   * halves, moved together. A toggle opens both if the first half is closed and closes both if it
   * is open, so two halves never end up going opposite ways.
   *
   * @return whether the run had a pocket to fold into
   */
  boolean commandRun(World world, BlockPos pos, BlockGarageDoor.Command command) {
    Run run = run(world, bottom(world, pos));
    if (run.pocketA == null && run.pocketB == null) {
      return false;
    }
    BlockGarageDoor.Command c = command;
    if (c == BlockGarageDoor.Command.TOGGLE) {
      IBlockState first = world.getBlockState(run.cells.get(0));
      if (first.getBlock() == this && first.getValue(MOTION) != Motion.MOVING) {
        c = first.getValue(MOTION) == Motion.OPEN ? BlockGarageDoor.Command.CLOSE
            : BlockGarageDoor.Command.OPEN;
      }
    }
    if (run.pocketA != null) {
      commandHalf(world, run, run.pocketA, c);
    }
    if (run.pocketB != null) {
      commandHalf(world, run, run.pocketB, c);
    }
    return true;
  }

  /**
   * A click toggles the half the clicked block belongs to.
   *
   * @return whether the run had a pocket to fold into
   */
  boolean commandOwnHalf(World world, BlockPos pos) {
    BlockPos bottom = bottom(world, pos);
    Run run = run(world, bottom);
    int i = run.cells.indexOf(bottom);
    BlockPos pocket;
    if (run.pocketA != null && (run.pocketB == null || i < share(run, run.pocketA))) {
      pocket = run.pocketA;
    } else {
      pocket = run.pocketB;
    }
    return pocket != null && commandHalf(world, run, pocket, BlockGarageDoor.Command.TOGGLE);
  }

  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    if (playerIn.isSneaking()) {
      // The second half of linking a wall control to this grille; see GarageDoorLinks.
      return hand == EnumHand.MAIN_HAND && GarageDoorLinks.finish(playerIn, worldIn, pos);
    }
    if (hand != EnumHand.MAIN_HAND) {
      return true;
    }
    if (!worldIn.isRemote && !commandOwnHalf(worldIn, pos)) {
      playerIn.sendStatusMessage(
          new TextComponentTranslation("gui.csm.folding_grille.no_pocket"), true);
    }
    return true;
  }

  /**
   * A redstone signal arriving -- the rising edge only -- moves the whole run. The run and its
   * pockets have one signal however many of their blocks are powered ({@link DoorPower}).
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  public void neighborChanged(IBlockState state, World worldIn, BlockPos pos, Block blockIn,
      BlockPos fromPos) {
    if (worldIn.isRemote) {
      return;
    }
    if (DoorPower.look(worldIn, pos, () -> device(worldIn, bottom(worldIn, pos)))
        == CsmRedstoneEdge.Change.RISING) {
      commandRun(worldIn, pos, BlockGarageDoor.Command.TOGGLE);
    }
  }

  /**
   * Every block that can take the signal of the run the bottom-course block {@code base} is in:
   * the grille's, and those of the pocket column at either end.
   */
  List<BlockPos> device(World world, BlockPos base) {
    Run run = run(world, base);
    List<BlockPos> out = new ArrayList<>();
    for (BlockPos cell : run.cells) {
      int h = height(world, cell);
      for (int j = 0; j < h; j++) {
        out.add(cell.up(j));
      }
    }
    for (BlockPos pocket : new BlockPos[]{run.pocketA, run.pocketB}) {
      if (pocket != null) {
        BlockFoldingGrillePocket.addColumn(world, pocket, out);
      }
    }
    return out;
  }

  @Override
  public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
    super.onBlockAdded(worldIn, pos, state);
    DoorPower.placed(worldIn, pos);
  }

  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    DoorPower.forget(worldIn, pos);
    super.breakBlock(worldIn, pos, state);
  }

  // --- the door controls --------------------------------------------------------------------------

  @Override
  public BlockPos doorKey(World world, BlockPos pos) {
    return pos;
  }

  @Override
  public void doorCommand(World world, BlockPos key, CsmDoorControl.Command command) {
    commandRun(world, key, BlockGarageDoor.Command.valueOf(command.name()));
  }

  /** A keypad works a grille but does not lock it: there is no handle to stop. */
  @Override
  public boolean isLockable() {
    return false;
  }

  // --- shape --------------------------------------------------------------------------------------

  /** A box drawn for shape x or ne, turned to {@code shape}. */
  static AxisAlignedBB turn(AxisAlignedBB box, Shape shape) {
    int quarters;
    switch (shape) {
      case Z:
      case ES:
        quarters = 1;
        break;
      case SW:
        quarters = 2;
        break;
      case WN:
        quarters = 3;
        break;
      default:
        quarters = 0;
        break;
    }
    AxisAlignedBB b = box;
    for (int q = 0; q < quarters; q++) {
      // A quarter turn clockwise seen from above: (x, z) to (1 - z, x).
      b = new AxisAlignedBB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
    }
    return b;
  }

  private static boolean straight(Shape shape) {
    return shape == Shape.X || shape == Shape.Z;
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    IBlockState actual = getActualState(state, source, pos);
    Shape shape = actual.getValue(SHAPE);
    boolean head = state.getValue(MOTION) == Motion.OPEN;
    AxisAlignedBB box = straight(shape) ? (head ? HEAD_X : SELECT_X) : (head ? HEAD_NE : SELECT_NE);
    return turn(box, shape);
  }

  /**
   * An open grille can be clicked only along its track on the top course: the opening is clear,
   * and a player must be able to walk and reach through it.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  @Nullable
  public RayTraceResult collisionRayTrace(IBlockState blockState, @Nonnull World worldIn,
      @Nonnull BlockPos pos, @Nonnull Vec3d start, @Nonnull Vec3d end) {
    if (blockState.getValue(MOTION) == Motion.OPEN
        && worldIn.getBlockState(pos.up()).getBlock() == this) {
      return null;
    }
    return super.collisionRayTrace(blockState, worldIn, pos, start, end);
  }

  /**
   * Solid where the grille stands: not when it is open, nor where a moving or part-open half has
   * folded back off the block, so a grille stopped part-way lets people through the part it has
   * cleared.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(IBlockState state, @Nonnull World worldIn,
      @Nonnull BlockPos pos, @Nonnull AxisAlignedBB entityBox,
      @Nonnull List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn,
      boolean isActualState) {
    if (state.getValue(MOTION) == Motion.OPEN) {
      return;
    }
    if (state.getValue(MOTION) == Motion.MOVING && !covered(worldIn, pos)) {
      return;
    }
    Shape shape = getActualState(state, worldIn, pos).getValue(SHAPE);
    if (straight(shape)) {
      addCollisionBoxToList(pos, entityBox, collidingBoxes, turn(PLANE_X, shape));
    } else {
      for (AxisAlignedBB b : PLANE_NE) {
        addCollisionBoxToList(pos, entityBox, collidingBoxes, turn(b, shape));
      }
    }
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

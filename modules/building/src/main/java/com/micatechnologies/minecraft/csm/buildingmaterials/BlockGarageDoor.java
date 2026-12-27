package com.micatechnologies.minecraft.csm.buildingmaterials;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlock;
import com.micatechnologies.minecraft.csm.codeutils.CsmBlockStateContainer;
import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge;
import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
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
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * A garage door built to the size of its opening: a sectional overhead door, a coiling roll-up
 * door, a security grille or a roll shutter over a window, one class constructed by registry
 * name.
 *
 * <p>Fill an opening with door blocks of one kind, hung the same way, and they are one door: side
 * tracks or guides along its two sides, the roll-up's hood or the sectional door's overhead track
 * along the top, each drawn only on the block at that edge of the whole door. Right-click any block
 * of it, or give it a redstone signal, and the whole door opens or closes.</p>
 *
 * <h3>Why it costs nothing at rest</h3>
 *
 * <p>An open or closed door is nothing but baked block models -- no tile entity at all -- so a
 * street of garage doors draws like a street of walls. Only while a door is moving does one block
 * of it, the {@link Motion#ANCHOR anchor}, carry a {@link TileEntityGarageDoor}, whose renderer
 * draws the travelling curtain or panels for the few seconds the move takes; every other block of
 * the door is {@link Motion#MOVING}, which draws only what does not move (the tracks and the
 * hood). When the move is over the anchor sets the whole door to its new state, and its tile entity
 * goes with the state that asked for it ({@link #hasTileEntity(IBlockState)}).</p>
 *
 * <p>Stored: facing (the way to the inside, where the tracks and hood are) and {@link #MOTION}:
 * the four metadata bits. Which neighbours are the same door is actual state, in the model's frame
 * ({@link #CCW} and {@link #CW} are the sides a quarter turn anticlockwise and clockwise from the
 * facing). A sectional door also has {@link #DEPTH}, actual state on its top course: the door's
 * height, which is how far back along the ceiling its track runs and an open door's panels lie. The
 * models come from {@code dev-env-utils/scripts/gen_garage_doors.py}.</p>
 *
 * @version 1.1
 * @since 2026.9
 */
public class BlockGarageDoor extends AbstractBlock implements ICsmTileEntityProvider {

  /**
   * Where a door is: at rest closed or open, or moving -- the anchor being the one block of a
   * moving door that animates it.
   *
   * @since 1.0
   */
  public enum Motion implements IStringSerializable {
    CLOSED, OPEN, MOVING, ANCHOR;

    @Override
    @Nonnull
    public String getName() {
      return name().toLowerCase(Locale.ROOT);
    }

    boolean moving() {
      return this == MOVING || this == ANCHOR;
    }
  }

  public static final PropertyDirection FACING = BlockHorizontal.FACING;
  public static final PropertyEnum<Motion> MOTION = PropertyEnum.create("motion", Motion.class);
  public static final PropertyBool CCW = PropertyBool.create("ccw");
  public static final PropertyBool CW = PropertyBool.create("cw");
  public static final PropertyBool UP = PropertyBool.create("up");
  public static final PropertyBool DOWN = PropertyBool.create("down");

  /** The tallest sectional door whose track and open panels reach its full height back. */
  public static final int MAX_DEPTH = 8;
  public static final PropertyInteger DEPTH = PropertyInteger.create("depth", 1, MAX_DEPTH);

  /** The most blocks one door has, whatever its shape: 16 by 16, or 64 by 4. */
  static final int MAX_BLOCKS = 256;

  /** Steel that comes down by hand, as the scaffold's does. */
  private static final Material DOOR_STEEL = new Material(MapColor.IRON);

  /**
   * What the door collides with, with the inside to the north: its panels, just behind the wall,
   * past the opening's inside face and so outside the block's own cell. That is fine for
   * collision -- entities gather boxes from the blocks around them.
   */
  private static final AxisAlignedBB PLANE_NORTH =
      new AxisAlignedBB(0, 0, -2.5 / 16.0, 1, 1, -0.5 / 16.0);
  /**
   * What is clicked, which must stay INSIDE the cell: a ray is tested against a block only from
   * where it enters that block's cell, so from inside the garage a box out where the panels are
   * is already behind the ray by then, and the door could only be clicked from the street. This
   * sits on the cell's inside face, right behind the panels.
   */
  private static final AxisAlignedBB SELECT_NORTH =
      new AxisAlignedBB(0, 0, 0, 1, 1, 2 / 16.0);
  /** What can be clicked on an open door: a strip along the top of its top course. */
  private static final AxisAlignedBB HEAD_NORTH =
      new AxisAlignedBB(0, 13 / 16.0, 0, 1, 1, 2 / 16.0);
  /**
   * A roll shutter's curtain, with the wall to the north: inside its own cell, just off the wall,
   * since the shutter's blocks stand in front of the opening. SHARED with gen_garage_doors.
   */
  private static final AxisAlignedBB SHUTTER_NORTH =
      new AxisAlignedBB(0, 0, 0.25 / 16.0, 1, 1, 1.75 / 16.0);

  private static final ThreadLocal<String> PENDING_REGISTRY_NAME = new ThreadLocal<>();

  /**
   * The kinds of door, by registry-name prefix.
   *
   * @since 1.0
   */
  public enum Kind {
    SECTIONAL("garage_door_sectional"),
    ROLLUP("garage_door_rollup"),
    GRILLE("garage_door_grille"),
    /**
     * A roll shutter over a window or a door, from outside (#427): the roll-up's mechanism, but
     * its blocks stand in front of the opening, against the wall, rather than in it -- so the
     * window behind keeps its glass -- with its box on the wall above and its guides beside.
     */
    SHUTTER("roll_shutter");

    private final String prefix;

    Kind(String prefix) {
      this.prefix = prefix;
    }

    static Kind of(String registryName) {
      for (Kind k : values()) {
        if (registryName.startsWith(k.prefix)) {
          return k;
        }
      }
      throw new IllegalArgumentException("No garage door kind for " + registryName);
    }
  }

  private final String registryName;
  private final Kind kind;

  /**
   * Constructs a {@link BlockGarageDoor}.
   *
   * @param registryName {@code garage_door_sectional_*}, {@code garage_door_rollup_*},
   *                     {@code garage_door_grille} or {@code roll_shutter_*}
   *
   * @since 1.0
   */
  public BlockGarageDoor(String registryName) {
    super(pendingMaterial(registryName), SoundType.METAL, "pickaxe", 0, 2F, 10F, 0F, 0);
    this.registryName = registryName;
    this.kind = Kind.of(registryName);
    setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
        .withProperty(MOTION, Motion.CLOSED));
    PENDING_REGISTRY_NAME.remove();
  }

  private static Material pendingMaterial(String registryName) {
    PENDING_REGISTRY_NAME.set(registryName);
    return DOOR_STEEL;
  }

  @Override
  public String getBlockRegistryName() {
    return registryName != null ? registryName : PENDING_REGISTRY_NAME.get();
  }

  /**
   * The kind of door.
   *
   * @return the kind
   *
   * @since 1.0
   */
  public Kind kind() {
    return kind != null ? kind : Kind.of(getBlockRegistryName());
  }

  /**
   * Only a sectional door has a depth: a coiling door's curtain goes up into its hood.
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  protected BlockStateContainer createBlockState() {
    // Runs inside the super constructor, before the fields are set: kind() reads the pending name.
    if (kind() == Kind.SECTIONAL) {
      return new CsmBlockStateContainer(this, FACING, MOTION, CCW, CW, UP, DOWN, DEPTH);
    }
    return new CsmBlockStateContainer(this, FACING, MOTION, CCW, CW, UP, DOWN);
  }

  private boolean hasDepth() {
    return kind() == Kind.SECTIONAL;
  }

  @Override
  @Nonnull
  public IBlockState getStateFromMeta(int meta) {
    return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
        .withProperty(MOTION, Motion.values()[(meta >> 2) & 3]);
  }

  @Override
  public int getMetaFromState(IBlockState state) {
    return state.getValue(FACING).getHorizontalIndex() | (state.getValue(MOTION).ordinal() << 2);
  }

  /**
   * Which way a door faces, where its tracks and hood go. A sectional or roll-up door is placed
   * from outside, looking at the building, and they go on the inside, away from the player. A
   * grille is fitted and worked from inside the shop, so its hood and guides go on the player's
   * side. A roll shutter is placed in front of the window, looking at the wall, and stands against
   * it, as a sectional door's facing does. Sneaking puts them on the other side, for any kind.
   *
   * <p>A block added to a door takes that door's state -- its facing whichever side it is placed
   * from, and its motion, so an open door stays one door -- preferring a door facing the way this
   * block would.</p>
   *
   * @since 1.0
   */
  @Override
  @Nonnull
  public IBlockState getStateForPlacement(World worldIn, BlockPos pos, EnumFacing facing,
      float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
    EnumFacing f = placer.getHorizontalFacing();
    if (kind() == Kind.GRILLE) {
      f = f.getOpposite();
    }
    if (placer.isSneaking()) {
      f = f.getOpposite();
    }
    IBlockState join = null;
    for (EnumFacing side : EnumFacing.values()) {
      // Only the blocks beside it in the door's own plane: not the ones in front or behind.
      if (side.getAxis() == f.getAxis()) {
        continue;
      }
      IBlockState other = worldIn.getBlockState(pos.offset(side));
      if (other.getBlock() == this && other.getValue(FACING).getAxis() == f.getAxis()
          && !other.getValue(MOTION).moving()) {
        if (other.getValue(FACING) == f) {
          join = other;
          break;
        }
        if (join == null) {
          join = other;
        }
      }
    }
    if (join != null) {
      return getDefaultState().withProperty(FACING, join.getValue(FACING))
          .withProperty(MOTION, join.getValue(MOTION));
    }
    return getDefaultState().withProperty(FACING, f);
  }

  /** Whether {@code pos} holds a block of this same door hung the same way. */
  boolean same(IBlockAccess world, BlockPos pos, EnumFacing facing) {
    IBlockState other = world.getBlockState(pos);
    return other.getBlock() == this && other.getValue(FACING) == facing;
  }

  @Override
  @SuppressWarnings("deprecation")
  @Nonnull
  public IBlockState getActualState(@Nonnull IBlockState state, @Nonnull IBlockAccess worldIn,
      @Nonnull BlockPos pos) {
    EnumFacing f = state.getValue(FACING);
    boolean up = same(worldIn, pos.up(), f);
    state = state.withProperty(CCW, same(worldIn, pos.offset(f.rotateYCCW()), f))
        .withProperty(CW, same(worldIn, pos.offset(f.rotateY()), f))
        .withProperty(UP, up)
        .withProperty(DOWN, same(worldIn, pos.down(), f));
    if (hasDepth()) {
      int depth = 1;
      if (!up) {
        while (depth < MAX_DEPTH && same(worldIn, pos.down(depth), f)) {
          depth++;
        }
      }
      state = state.withProperty(DEPTH, depth);
    }
    return state;
  }

  /**
   * Every block of the door {@code pos} belongs to, capped at {@link #MAX_BLOCKS}.
   *
   * @param world the world
   * @param pos   a block of the door
   * @param f     its facing
   *
   * @return the door's blocks
   *
   * @since 1.0
   */
  Set<BlockPos> door(World world, BlockPos pos, EnumFacing f) {
    return door(world, pos, f, false);
  }

  /**
   * The blocks joined to {@code pos}, itself included whatever it holds by now, or only those of
   * them that are still moving.
   */
  private Set<BlockPos> door(World world, BlockPos pos, EnumFacing f, boolean movingOnly) {
    Set<BlockPos> seen = new HashSet<>();
    Deque<BlockPos> todo = new ArrayDeque<>();
    todo.add(pos.toImmutable());
    seen.add(pos.toImmutable());
    EnumFacing[] ways = {f.rotateY(), f.rotateYCCW(), EnumFacing.UP, EnumFacing.DOWN};
    // Finishing a move has to reach every block that started it, a few of which can be past the
    // limit when it is counted from another block.
    int most = movingOnly ? 2 * MAX_BLOCKS : MAX_BLOCKS;
    while (!todo.isEmpty() && seen.size() < most) {
      BlockPos p = todo.poll();
      for (EnumFacing way : ways) {
        BlockPos q = p.offset(way);
        if (!seen.contains(q) && same(world, q, f)
            && (!movingOnly || world.getBlockState(q).getValue(MOTION).moving())) {
          seen.add(q);
          todo.add(q);
        }
      }
    }
    return seen;
  }

  /**
   * What a door can be told to do: toggle (one button: start it, stop it while it moves, reverse
   * it once stopped), open, close, or stop.
   *
   * @since 1.1
   */
  public enum Command {
    TOGGLE, OPEN, CLOSE, STOP
  }

  /**
   * Obeys a command given to any block of the door.
   *
   * <p>A door at rest that is told to move goes {@link Motion#MOVING}, all but its anchor -- its
   * lowest block furthest anticlockwise -- which goes {@link Motion#ANCHOR} and so takes the tile
   * entity that animates the door and finishes the move. A door already moving or stopped
   * part-way hands the command to that tile entity.</p>
   *
   * @param world   the world
   * @param pos     a block of the door
   * @param command what to do
   *
   * @since 1.1
   */
  public void command(World world, BlockPos pos, Command command) {
    IBlockState state = world.getBlockState(pos);
    if (state.getBlock() != this) {
      return;
    }
    EnumFacing f = state.getValue(FACING);
    if (state.getValue(MOTION).moving()) {
      Set<BlockPos> moving = door(world, pos, f, true);
      // Looked for rather than worked out: blocks added or broken since the move began may have
      // changed which block would be the anchor of the door as it is now.
      for (BlockPos p : moving) {
        TileEntity te = world.getTileEntity(p);
        if (te instanceof TileEntityGarageDoor) {
          ((TileEntityGarageDoor) te).command(command, world.getTotalWorldTime());
          return;
        }
      }
      // Nothing will ever finish this move, so shut what was left of it and the door works again.
      for (BlockPos p : moving) {
        IBlockState s = world.getBlockState(p);
        if (s.getBlock() == this && s.getValue(MOTION).moving()) {
          world.setBlockState(p, s.withProperty(MOTION, Motion.CLOSED), 3);
        }
      }
      return;
    }
    Set<BlockPos> blocks = door(world, pos, f);
    // The anchor: lowest, then furthest anticlockwise. The extent is measured from it.
    EnumFacing ccw = f.rotateYCCW();
    BlockPos anchor = null;
    int anchorSide = 0;
    int minY = Integer.MAX_VALUE;
    int maxY = Integer.MIN_VALUE;
    int minSide = Integer.MAX_VALUE;
    int maxSide = Integer.MIN_VALUE;
    for (BlockPos p : blocks) {
      int side = p.getX() * ccw.getXOffset() + p.getZ() * ccw.getZOffset();
      minY = Math.min(minY, p.getY());
      maxY = Math.max(maxY, p.getY());
      minSide = Math.min(minSide, side);
      maxSide = Math.max(maxSide, side);
      if (anchor == null || p.getY() < anchor.getY()
          || (p.getY() == anchor.getY() && side > anchorSide)) {
        anchor = p;
        anchorSide = side;
      }
    }
    boolean open = state.getValue(MOTION) == Motion.OPEN;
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
      return;
    }
    int width = maxSide - minSide + 1;
    int height = maxY - minY + 1;
    for (BlockPos p : blocks) {
      if (!p.equals(anchor)) {
        world.setBlockState(p, world.getBlockState(p).withProperty(MOTION, Motion.MOVING), 2);
      }
    }
    world.setBlockState(anchor, world.getBlockState(anchor).withProperty(MOTION, Motion.ANCHOR),
        3);
    TileEntity te = world.getTileEntity(anchor);
    if (te instanceof TileEntityGarageDoor) {
      ((TileEntityGarageDoor) te).begin(width, height, maxSide - anchorSide, open ? 1.0 : 0.0,
          dir, world.getTotalWorldTime());
    }
    world.playSound(null, anchor, kind() == Kind.SECTIONAL ? SoundEvents.BLOCK_PISTON_EXTEND
        : SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, SoundCategory.BLOCKS, 0.6F, 0.5F);
  }

  /**
   * Ends a move: every block still moving that is joined to the anchor is set to its new state,
   * whatever the shape of the door. Called by the anchor's tile entity when the time is up, and
   * when the anchor is broken mid-move.
   *
   * @param world   the world
   * @param anchor  the anchor
   * @param f       the door's facing
   * @param opening whether it was opening
   *
   * @since 1.0
   */
  void finish(World world, BlockPos anchor, EnumFacing f, boolean opening) {
    Motion to = opening ? Motion.OPEN : Motion.CLOSED;
    for (BlockPos p : door(world, anchor, f, true)) {
      IBlockState s = world.getBlockState(p);
      if (s.getBlock() == this && s.getValue(FACING) == f && s.getValue(MOTION).moving()) {
        world.setBlockState(p, s.withProperty(MOTION, to), 3);
      }
    }
    world.playSound(null, anchor, SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 0.5F,
        0.5F);
  }

  /**
   * Breaking the anchor mid-move ends the move for the rest of the door at once, and breaking
   * another block ends it for any part that cuts off from the anchor, so nothing is left stuck
   * moving with no one to finish it.
   *
   * @since 1.0
   */
  @Override
  public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
    DoorPower.forget(worldIn, pos);
    if (state.getValue(MOTION) == Motion.ANCHOR) {
      TileEntity te = worldIn.getTileEntity(pos);
      if (te instanceof TileEntityGarageDoor) {
        TileEntityGarageDoor door = (TileEntityGarageDoor) te;
        super.breakBlock(worldIn, pos, state);
        finish(worldIn, pos, state.getValue(FACING), door.endsOpen());
        return;
      }
    }
    super.breakBlock(worldIn, pos, state);
    if (state.getValue(MOTION).moving() && !worldIn.isRemote) {
      finishCutOff(worldIn, pos, state.getValue(FACING));
    }
  }

  /**
   * Ends the move of every part of a moving door that a broken block has cut off from the anchor.
   *
   * @param world  the world
   * @param broken where the block was
   * @param f      the door's facing
   */
  private void finishCutOff(World world, BlockPos broken, EnumFacing f) {
    List<Set<BlockPos>> cutOff = new ArrayList<>();
    boolean opening = false;
    for (EnumFacing way : new EnumFacing[]{f.rotateY(), f.rotateYCCW(), EnumFacing.UP,
        EnumFacing.DOWN}) {
      BlockPos next = broken.offset(way);
      if (!same(world, next, f) || !world.getBlockState(next).getValue(MOTION).moving()) {
        continue;
      }
      Set<BlockPos> part = door(world, next, f, true);
      TileEntityGarageDoor anchor = null;
      for (BlockPos p : part) {
        TileEntity te = world.getTileEntity(p);
        if (te instanceof TileEntityGarageDoor) {
          anchor = (TileEntityGarageDoor) te;
          break;
        }
      }
      if (anchor == null) {
        cutOff.add(part);
      } else {
        opening = anchor.endsOpen();
      }
    }
    Motion to = opening ? Motion.OPEN : Motion.CLOSED;
    for (Set<BlockPos> part : cutOff) {
      for (BlockPos p : part) {
        IBlockState s = world.getBlockState(p);
        if (s.getBlock() == this && s.getValue(MOTION).moving()) {
          world.setBlockState(p, s.withProperty(MOTION, to), 3);
        }
      }
    }
  }

  @Override
  public boolean onBlockActivated(World worldIn, BlockPos pos, IBlockState state,
      EntityPlayer playerIn, EnumHand hand, EnumFacing facing, float hitX, float hitY,
      float hitZ) {
    if (playerIn.isSneaking()) {
      // The second half of linking a wall control to this door; see GarageDoorLinks.
      return hand == EnumHand.MAIN_HAND && GarageDoorLinks.finish(playerIn, worldIn, pos);
    }
    if (!worldIn.isRemote) {
      command(worldIn, pos, Command.TOGGLE);
    }
    return true;
  }

  /**
   * A redstone signal arriving -- the rising edge only -- moves the door, so a button's pulse
   * opens it rather than opening and at once closing it, and a lever moves it each time it goes on.
   * The door has one signal however many of its blocks are powered ({@link DoorPower}): dust along
   * the lintel reaches every block of a wide door, and one toggle a block would stop it as it
   * starts.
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
    if (DoorPower.look(worldIn, pos, () -> door(worldIn, pos, state.getValue(FACING)))
        == CsmRedstoneEdge.Change.RISING) {
      command(worldIn, pos, Command.TOGGLE);
    }
  }

  @Override
  public void onBlockAdded(World worldIn, BlockPos pos, IBlockState state) {
    super.onBlockAdded(worldIn, pos, state);
    DoorPower.placed(worldIn, pos);
  }

  // --- tile entity: only the anchor, only while moving ------------------------------------------

  @Override
  public boolean hasTileEntity(IBlockState state) {
    return state.getValue(MOTION) == Motion.ANCHOR;
  }

  @Nullable
  @Override
  public TileEntity createNewTileEntity(@Nonnull World worldIn, int meta) {
    return ((meta >> 2) & 3) == Motion.ANCHOR.ordinal() ? new TileEntityGarageDoor() : null;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityGarageDoor.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentitygaragedoor";
  }

  // --- light --------------------------------------------------------------------------------------

  /**
   * A closed or moving door keeps the light out, as a wall would; a grille, and an open door, let
   * it through.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  public int getLightOpacity(IBlockState state) {
    return kind() != Kind.GRILLE && state.getValue(MOTION) != Motion.OPEN ? 15 : 0;
  }

  /**
   * Lit by its neighbours, or a door that keeps the light out would draw itself black.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  public boolean getUseNeighborBrightness(IBlockState state) {
    return true;
  }

  // --- shape ------------------------------------------------------------------------------------

  /** A box drawn with the inside to the north, turned to the facing. */
  static AxisAlignedBB turn(AxisAlignedBB box, EnumFacing facing) {
    switch (facing) {
      case SOUTH:
        return new AxisAlignedBB(1 - box.maxX, box.minY, 1 - box.maxZ, 1 - box.minX, box.maxY,
            1 - box.minZ);
      case EAST:
        return new AxisAlignedBB(1 - box.maxZ, box.minY, box.minX, 1 - box.minZ, box.maxY,
            box.maxX);
      case WEST:
        return new AxisAlignedBB(box.minZ, box.minY, 1 - box.maxX, box.maxZ, box.maxY,
            1 - box.minX);
      default:
        return box;
    }
  }

  @Override
  @Nonnull
  public AxisAlignedBB getBlockBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
    EnumFacing f = state.getValue(FACING);
    return turn(state.getValue(MOTION) == Motion.OPEN ? HEAD_NORTH : SELECT_NORTH, f);
  }

  /**
   * An open door can be clicked only along the top of its top course: the rest of the opening is
   * clear, and a player must be able to reach through it.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  @Nullable
  public RayTraceResult collisionRayTrace(IBlockState blockState, @Nonnull World worldIn,
      @Nonnull BlockPos pos, @Nonnull Vec3d start, @Nonnull Vec3d end) {
    if (blockState.getValue(MOTION) == Motion.OPEN
        && same(worldIn, pos.up(), blockState.getValue(FACING))) {
      return null;
    }
    return super.collisionRayTrace(blockState, worldIn, pos, start, end);
  }

  /**
   * Solid unless it is open; a moving door is solid, and no one walks into a closing door.
   *
   * @since 1.0
   */
  @Override
  @SuppressWarnings("deprecation")
  public void addCollisionBoxToList(IBlockState state, @Nonnull World worldIn,
      @Nonnull BlockPos pos, @Nonnull AxisAlignedBB entityBox,
      @Nonnull List<AxisAlignedBB> collidingBoxes, @Nullable Entity entityIn,
      boolean isActualState) {
    if (state.getValue(MOTION) != Motion.OPEN) {
      addCollisionBoxToList(pos, entityBox, collidingBoxes,
          turn(kind() == Kind.SHUTTER ? SHUTTER_NORTH : PLANE_NORTH, state.getValue(FACING)));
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

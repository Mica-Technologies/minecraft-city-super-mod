package com.micatechnologies.minecraft.csm.signage;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockPlacing;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/**
 * Builds, resizes and takes down advertising boards: everything that changes which blocks a
 * board is made of. Server side only, except {@link #findController}, which the client's screen
 * uses too.
 *
 * <p>A board is a rectangle in one vertical plane: {@code width} columns by {@code height} rows,
 * the controller in the bottom row at the column its {@link AdBoardAlign} gives. Cell
 * {@code (column, row)} is the controller moved {@code column - controllerColumn} to the right
 * (seen from the front) and {@code row} up.</p>
 *
 * <p>In survival every block of a board costs one of the board's item, as if each had been placed
 * by hand: growing a board takes them from the player's inventory, shrinking it gives them back,
 * and breaking it drops them all.</p>
 */
public final class AdBoards {

  /** The longest side a board of any kind can have. */
  static final int MAX_SIDE = 40;

  /** The most blocks a board of any kind can have; a search for a controller stops here. */
  static final int MAX_CELLS = MAX_SIDE * MAX_SIDE;

  /** Set while this class is changing a board, so the blocks it removes do not tear it down. */
  private static final ThreadLocal<Boolean> BUSY = ThreadLocal.withInitial(() -> false);

  private AdBoards() {
  }

  /** The block at {@code (column, row)} of a board whose controller is at {@code controller}. */
  static BlockPos cell(BlockPos controller, EnumFacing facing, int controllerColumn, int column,
      int row) {
    return controller.offset(AbstractBlockAdBoard.right(facing), column - controllerColumn)
        .up(row);
  }

  /**
   * The controller of the board {@code start} is a block of, found by walking the board's blocks
   * outward from {@code start}. Returns {@code null} if {@code start} is not a board block or the
   * walk finds no controller.
   */
  @Nullable
  public static BlockPos findController(IBlockAccess world, BlockPos start) {
    IBlockState state = world.getBlockState(start);
    if (!(state.getBlock() instanceof AbstractBlockAdBoard)) {
      return null;
    }
    return walk(world, start, state).controller;
  }

  /** What a walk over a board's blocks found. */
  private static final class Walk {

    /** The controller, or {@code null}. */
    @Nullable
    BlockPos controller;
    /** The blocks walked over. */
    final Set<BlockPos> blocks = new HashSet<>();
    /** Whether every block joined to the first was seen, none being out of loaded chunks. */
    boolean whole = true;
  }

  private static Walk walk(IBlockAccess world, BlockPos start, IBlockState like) {
    AbstractBlockAdBoard block = (AbstractBlockAdBoard) like.getBlock();
    AdBoardKind kind = block.kind();
    EnumFacing facing = like.getValue(AbstractBlockAdBoard.FACING);
    int tag = like.getValue(AbstractBlockAdBoard.TAG);
    EnumFacing right = AbstractBlockAdBoard.right(facing);
    EnumFacing[] ways = {right, right.getOpposite(), EnumFacing.UP, EnumFacing.DOWN};
    Walk walk = new Walk();
    Set<BlockPos> seen = walk.blocks;
    Deque<BlockPos> todo = new ArrayDeque<>();
    seen.add(start.toImmutable());
    todo.add(start.toImmutable());
    while (!todo.isEmpty() && seen.size() <= MAX_CELLS) {
      BlockPos p = todo.poll();
      IBlockState s = world.getBlockState(p);
      if (s.getBlock() instanceof BlockAdBoard && AbstractBlockAdBoard.sameBoard(s, kind, facing,
          tag)) {
        walk.controller = p;
        return walk;
      }
      for (EnumFacing way : ways) {
        BlockPos q = p.offset(way);
        if (seen.contains(q)) {
          continue;
        }
        if (!loaded(world, q)) {
          walk.whole = false;
        } else if (AbstractBlockAdBoard.sameBoard(world.getBlockState(q), kind, facing, tag)) {
          seen.add(q);
          todo.add(q);
        }
      }
    }
    walk.whole &= todo.isEmpty();
    return walk;
  }

  /**
   * Takes away what is left of a board whose controller has gone: part of a board stays behind when
   * the rest is broken while that part's chunk is not loaded. Does nothing if the board has its
   * controller, or if some of it is still out of loaded chunks and the controller may be there.
   *
   * @param pos a part of the board
   */
  static void clearOrphans(World world, BlockPos pos, IBlockState state) {
    Walk walk = walk(world, pos, state);
    if (walk.controller == null && walk.whole) {
      clear(world, walk.blocks);
    }
  }

  /** Removes board blocks without taking the boards they are in down. */
  private static void clear(World world, Set<BlockPos> blocks) {
    BUSY.set(true);
    try {
      for (BlockPos p : blocks) {
        world.setBlockState(p, Blocks.AIR.getDefaultState(), 3);
      }
    } finally {
      BUSY.set(false);
    }
  }

  private static boolean loaded(IBlockAccess world, BlockPos pos) {
    return !(world instanceof World) || ((World) world).isBlockLoaded(pos);
  }

  /**
   * A tag for a board of {@code width} by {@code height} blocks round {@code controller} that no
   * board of the same kind and facing touching it already has, preferring {@code own}.
   *
   * @param ignore blocks that are not to count as a neighbour: the board's own, while it is being
   *               resized
   * @return the tag, or -1 if all four are taken
   */
  static int freeTag(IBlockAccess world, AdBoardKind kind, EnumFacing facing, BlockPos controller,
      int controllerColumn, int width, int height, int own, Predicate<BlockPos> ignore) {
    boolean[] taken = new boolean[4];
    for (int column = -1; column <= width; column++) {
      for (int row = -1; row <= height; row++) {
        boolean outside = column == -1 || column == width || row == -1 || row == height;
        boolean corner = (column == -1 || column == width) && (row == -1 || row == height);
        if (!outside || corner) {
          continue;
        }
        BlockPos p = cell(controller, facing, controllerColumn, column, row);
        if (ignore.test(p) || !loaded(world, p)) {
          continue;
        }
        IBlockState s = world.getBlockState(p);
        if (s.getBlock() instanceof AbstractBlockAdBoard
            && ((AbstractBlockAdBoard) s.getBlock()).kind() == kind
            && s.getValue(AbstractBlockAdBoard.FACING) == facing) {
          taken[s.getValue(AbstractBlockAdBoard.TAG)] = true;
        }
      }
    }
    if (own >= 0 && own < 4 && !taken[own]) {
      return own;
    }
    for (int tag = 0; tag < 4; tag++) {
      if (!taken[tag]) {
        return tag;
      }
    }
    return -1;
  }

  /** The tag for a controller placed on its own at {@code pos}; 0 if every tag is taken. */
  static int freeTag(IBlockAccess world, AdBoardKind kind, EnumFacing facing, BlockPos pos) {
    return Math.max(0, freeTag(world, kind, facing, pos, 0, 1, 1, -1, p -> false));
  }

  /**
   * Makes the board whose controller is at {@code controller} {@code width} by {@code height},
   * aligned {@code align}: parts are added where the board grows, removed where it shrinks, and
   * every block re-tagged if a neighbour now holds its tag. Nothing changes if anything is in the
   * way, a block of the old or the new board is not loaded, the player may not build there or
   * cannot pay for the blocks, or no tag is free.
   *
   * @return {@code null} on success, otherwise what to tell the player
   */
  @Nullable
  public static ITextComponent resize(World world, BlockPos controller, EntityPlayer player,
      int width, int height, AdBoardAlign align) {
    IBlockState state = world.getBlockState(controller);
    TileEntity te = world.getTileEntity(controller);
    if (!(state.getBlock() instanceof BlockAdBoard) || !(te instanceof TileEntityAdBoard)) {
      return null;
    }
    TileEntityAdBoard board = (TileEntityAdBoard) te;
    AdBoardKind kind = ((BlockAdBoard) state.getBlock()).kind();
    EnumFacing facing = state.getValue(AbstractBlockAdBoard.FACING);
    int tag = state.getValue(AbstractBlockAdBoard.TAG);
    width = Math.max(kind.getMinWidth(), Math.min(kind.getMaxWidth(), width));
    height = Math.max(kind.getMinHeight(), Math.min(kind.getMaxHeight(), height));
    int column = align.controllerColumn(width);

    // The blocks the board really has, not the size it says: a copied or edited tile entity may
    // claim cells that hold nothing, or another board.
    Set<BlockPos> old = new HashSet<>();
    for (BlockPos p : cells(kind, controller, facing, board.getControllerColumn(),
        board.getWidth(), board.getHeight())) {
      if (!world.isBlockLoaded(p)) {
        return new TextComponentTranslation("chat.csm.adboard.unloaded");
      }
      if (AbstractBlockAdBoard.sameBoard(world.getBlockState(p), kind, facing, tag)) {
        old.add(p);
      }
    }
    Set<BlockPos> wanted = cells(kind, controller, facing, column, width, height);
    Set<BlockPos> fresh = new HashSet<>();

    // 1. Everything the new board needs must be free, or this board already.
    for (BlockPos p : wanted) {
      if (p.equals(controller)) {
        continue;
      }
      if (p.getY() < 0 || p.getY() >= world.getHeight()) {
        return new TextComponentTranslation("chat.csm.adboard.outside");
      }
      if (!world.isBlockLoaded(p)) {
        return new TextComponentTranslation("chat.csm.adboard.unloaded");
      }
      if (old.contains(p)) {
        continue;
      }
      if (player != null && !world.isBlockModifiable(player, p)) {
        return new TextComponentTranslation("chat.csm.adboard.protected");
      }
      IBlockState s = world.getBlockState(p);
      if (!s.getBlock().isReplaceable(world, p)) {
        return new TextComponentTranslation("chat.csm.adboard.blocked", p.getX(), p.getY(),
            p.getZ(), s.getBlock().getLocalizedName());
      }
      fresh.add(p);
    }

    // 2. A tag no neighbour has.
    int newTag = freeTag(world, kind, facing, controller, column, width, height, tag,
        old::contains);
    if (newTag < 0) {
      return new TextComponentTranslation("chat.csm.adboard.tags");
    }

    // 3. The blocks it costs, or gives back.
    int change = wanted.size() - old.size();
    Item item = Item.getItemFromBlock(AbstractBlockAdBoard.controller(kind));
    // A fixed-size board is one item, bought whole; only boards built to size pay by the block.
    boolean pays = player != null && !player.capabilities.isCreativeMode && !kind.isFixedSize();
    if (pays && change > 0 && count(player, item) < change) {
      return new TextComponentTranslation("chat.csm.adboard.items", change,
          new ItemStack(item).getDisplayName());
    }

    BUSY.set(true);
    try {
      IBlockState part = AbstractBlockAdBoard.part(kind).getDefaultState()
          .withProperty(AbstractBlockAdBoard.FACING, facing)
          .withProperty(AbstractBlockAdBoard.TAG, newTag);
      IBlockState service = kind.hasServiceRow()
          ? AbstractBlockAdBoard.service(kind).getDefaultState()
          .withProperty(AbstractBlockAdBoard.FACING, facing)
          .withProperty(AbstractBlockAdBoard.TAG, newTag) : part;
      Map<BlockPos, IBlockState> added = new LinkedHashMap<>();
      Map<BlockPos, IBlockState> kept = new LinkedHashMap<>();
      for (int c = 0; c < width; c++) {
        for (int row = 0; row < height; row++) {
          BlockPos p = cell(controller, facing, column, c, row);
          if (p.equals(controller) || !kind.hasCell(c, row, column)) {
            continue;
          }
          (fresh.contains(p) ? added : kept).put(p, row < kind.getServiceRows() ? service : part);
        }
      }
      // The new blocks first: if a claim mod refuses them, the board is still as it was.
      if (!CsmBlockPlacing.place(world, player, added)) {
        return new TextComponentTranslation("chat.csm.adboard.protected");
      }
      for (BlockPos p : old) {
        if (!wanted.contains(p)) {
          world.setBlockState(p, Blocks.AIR.getDefaultState(), 3);
        }
      }
      for (Map.Entry<BlockPos, IBlockState> e : kept.entrySet()) {
        IBlockState want = e.getValue();
        IBlockState s = world.getBlockState(e.getKey());
        if (s.getBlock() != want.getBlock() || s.getValue(AbstractBlockAdBoard.TAG) != newTag) {
          world.setBlockState(e.getKey(), want, 3);
        }
      }
      if (newTag != tag) {
        // Same block, so the controller keeps its tile entity (shouldRefresh compares blocks).
        world.setBlockState(controller, state.withProperty(AbstractBlockAdBoard.TAG, newTag), 3);
      }
    } finally {
      BUSY.set(false);
    }

    if (pays) {
      if (change > 0) {
        take(player, item, change);
      } else if (change < 0) {
        give(player, item, -change);
      }
    }
    board.setSize(width, height, align);
    // Queued behind this tick's block changes: a kiosk is built as it is placed, and a client
    // that hears of the size before the block drops it with an error.
    board.markDirtyQueueSync(world, controller);
    return null;
  }

  /** Every block of a board, as positions: every cell but the empty ones beside a kiosk post. */
  static Set<BlockPos> cells(AdBoardKind kind, BlockPos controller, EnumFacing facing,
      int controllerColumn, int width, int height) {
    Set<BlockPos> out = new HashSet<>();
    for (int column = 0; column < width; column++) {
      for (int row = 0; row < height; row++) {
        if (kind.hasCell(column, row, controllerColumn)) {
          out.add(cell(controller, facing, controllerColumn, column, row));
        }
      }
    }
    return out;
  }

  /**
   * A block of a board has gone -- broken, blown up, replaced -- so the rest of the board goes
   * with it. A survival player who broke it gets every block of the board back as items. Blocks
   * in chunks that are not loaded stay for now; {@link #clearOrphans} finds them later.
   *
   * @param state   the block that was at {@code pos}
   * @param breaker the player who broke it, or {@code null}
   */
  static void onBlockGone(World world, BlockPos pos, IBlockState state,
      @Nullable EntityPlayer breaker) {
    if (world.isRemote || BUSY.get()) {
      return;
    }
    BlockPos controller = null;
    TileEntityAdBoard board = null;
    if (state.getBlock() instanceof BlockAdBoard) {
      controller = pos;
      TileEntity te = world.getTileEntity(pos);
      board = te instanceof TileEntityAdBoard ? (TileEntityAdBoard) te : null;
    } else {
      // A part: the block is already gone, so the walk starts from its neighbours.
      EnumFacing right = AbstractBlockAdBoard.right(state.getValue(AbstractBlockAdBoard.FACING));
      Set<BlockPos> orphans = new HashSet<>();
      boolean whole = true;
      for (EnumFacing way : new EnumFacing[]{right, right.getOpposite(), EnumFacing.UP,
          EnumFacing.DOWN}) {
        BlockPos q = pos.offset(way);
        if (!world.isBlockLoaded(q)) {
          whole = false;
        } else if (!orphans.contains(q) && ((AbstractBlockAdBoard) state.getBlock())
            .sameBoard(world, q, state)) {
          Walk walk = walk(world, q, state);
          controller = walk.controller;
          if (controller != null) {
            break;
          }
          whole &= walk.whole;
          orphans.addAll(walk.blocks);
        }
      }
      if (controller == null && whole) {
        clear(world, orphans);
      }
      if (controller != null) {
        TileEntity te = world.getTileEntity(controller);
        board = te instanceof TileEntityAdBoard ? (TileEntityAdBoard) te : null;
      }
    }
    if (controller == null || board == null) {
      return;
    }
    AdBoardKind kind = ((AbstractBlockAdBoard) state.getBlock()).kind();
    EnumFacing facing = state.getValue(AbstractBlockAdBoard.FACING);
    int tag = state.getValue(AbstractBlockAdBoard.TAG);
    Set<BlockPos> all = cells(kind, controller, facing, board.getControllerColumn(),
        board.getWidth(), board.getHeight());
    // What is given back is counted, not worked out from the size the board says it is.
    int blocks = 1;
    BUSY.set(true);
    try {
      for (BlockPos p : all) {
        if (p.equals(pos)) {
          continue;
        }
        if (!world.isBlockLoaded(p)) {
          blocks++;
        } else if (AbstractBlockAdBoard.sameBoard(world.getBlockState(p), kind, facing, tag)) {
          world.setBlockState(p, Blocks.AIR.getDefaultState(), 3);
          blocks++;
        }
      }
    } finally {
      BUSY.set(false);
    }
    if (breaker != null && !breaker.capabilities.isCreativeMode) {
      Item item = Item.getItemFromBlock(AbstractBlockAdBoard.controller(kind));
      drop(world, pos, item, kind.isFixedSize() ? 1 : blocks);
    }
  }

  // --- items --------------------------------------------------------------------------------

  private static int count(EntityPlayer player, Item item) {
    int n = 0;
    for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
      ItemStack stack = player.inventory.getStackInSlot(i);
      if (stack.getItem() == item) {
        n += stack.getCount();
      }
    }
    return n;
  }

  private static void take(EntityPlayer player, Item item, int n) {
    for (int i = 0; i < player.inventory.getSizeInventory() && n > 0; i++) {
      ItemStack stack = player.inventory.getStackInSlot(i);
      if (stack.getItem() == item) {
        int used = Math.min(n, stack.getCount());
        stack.shrink(used);
        n -= used;
      }
    }
    player.inventory.markDirty();
  }

  private static void give(EntityPlayer player, Item item, int n) {
    while (n > 0) {
      int size = Math.min(n, item.getItemStackLimit());
      ItemStack stack = new ItemStack(item, size);
      if (!player.inventory.addItemStackToInventory(stack) || !stack.isEmpty()) {
        player.dropItem(stack, false);
      }
      n -= size;
    }
  }

  private static void drop(World world, BlockPos pos, Item item, int n) {
    while (n > 0) {
      int size = Math.min(n, item.getItemStackLimit());
      Block.spawnAsEntity(world, pos, new ItemStack(item, size));
      n -= size;
    }
  }
}

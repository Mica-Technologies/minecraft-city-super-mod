package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.CsmRegistry;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorPlanner.Space;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * What happens to a whole run in the world, server side: building it, keeping its motion in step
 * with redstone, and taking it down.
 *
 * <p>Nothing here keeps a list of runs: a cell's tile entity names its run's landings and
 * options, and {@link EscalatorPlanner#plan} gives back every cell from those. A cell in a chunk
 * that is not loaded is left alone, never loaded to be read or changed ({@code isBlockLoaded}
 * first, always); the random tick ({@link #verify}) finishes the job when it loads.</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public final class EscalatorRuns {

  /** Ticks from a neighbour change to the run's redstone pass. */
  public static final int POWER_DELAY = 2;

  /** Set while a run comes down, so the cells being replaced do not each start a teardown. */
  private static boolean tearingDown;

  private EscalatorRuns() {
  }

  public static boolean tearingDown() {
    return tearingDown;
  }

  // --- the world, as the planner sees it ------------------------------------------------------

  /** The server's {@link EscalatorPlanner.Probe} for a player: loaded, editable, floor or not. */
  public static EscalatorPlanner.Probe probe(World world, EntityPlayer player, ItemStack held) {
    return new EscalatorPlanner.Probe() {
      @Override
      public Space space(BlockPos pos) {
        return classify(world, pos);
      }

      @Override
      public boolean mayEdit(BlockPos pos) {
        return world.isBlockModifiable(player, pos)
            && player.canPlayerEdit(pos, EnumFacing.UP, held);
      }
    };
  }

  /**
   * The {@link EscalatorPlanner.Probe} of a command: no item held, and with no player nothing
   * protected.
   */
  static EscalatorPlanner.Probe probe(World world, @Nullable EntityPlayer player) {
    return new EscalatorPlanner.Probe() {
      @Override
      public Space space(BlockPos pos) {
        return classify(world, pos);
      }

      @Override
      public boolean mayEdit(BlockPos pos) {
        return player == null || world.isBlockModifiable(player, pos);
      }
    };
  }

  /** The world as {@code probe} would find it with a run gone: {@link #replacedByRun}'s blocks. */
  static EscalatorPlanner.Probe without(Map<BlockPos, IBlockState> under,
      EscalatorPlanner.Probe probe) {
    return new EscalatorPlanner.Probe() {
      @Override
      public Space space(BlockPos pos) {
        IBlockState state = under.get(pos);
        // A cell keeps only a plain floor block, or nothing.
        return state == null ? probe.space(pos)
            : state.getMaterial() == Material.AIR ? Space.CLEAR : Space.FLOOR;
      }

      @Override
      public boolean mayEdit(BlockPos pos) {
        return probe.mayEdit(pos);
      }
    };
  }

  /** What the planner finds at a block: never loads its chunk. */
  public static Space classify(World world, BlockPos pos) {
    // false: a client otherwise calls every chunk loaded, and one it does not have reads as air
    if (world.isOutsideBuildHeight(pos) || !world.isBlockLoaded(pos, false)) {
      return Space.UNLOADED;
    }
    IBlockState state = world.getBlockState(pos);
    Block block = state.getBlock();
    if (block.isAir(state, world, pos) || block.isReplaceable(world, pos)) {
      return Space.CLEAR;
    }
    if (state.isFullCube() && state.isOpaqueCube() && !block.hasTileEntity(state)
        && state.getBlockHardness(world, pos) >= 0 && !(block instanceof BlockEscalatorCell)) {
      return Space.FLOOR;
    }
    return Space.BLOCKED;
  }

  // --- building -------------------------------------------------------------------------------

  /** The Escalator Module, which a run costs one of a cell in survival. */
  @Nullable
  public static Item moduleItem() {
    return CsmRegistry.getItem(BlockEscalatorModule.REGISTRY_NAME);
  }

  /** How many Escalator Modules the player carries. */
  public static int modulesCarried(EntityPlayer player) {
    Item module = moduleItem();
    if (module == null) {
      return 0;
    }
    int n = 0;
    for (ItemStack s : player.inventory.mainInventory) {
      if (s.getItem() == module) {
        n += s.getCount();
      }
    }
    for (ItemStack s : player.inventory.offHandInventory) {
      if (s.getItem() == module) {
        n += s.getCount();
      }
    }
    return n;
  }

  private static void takeModules(EntityPlayer player, int count) {
    Item module = moduleItem();
    if (module == null) {
      return;
    }
    count = take(player.inventory.mainInventory, module, count);
    take(player.inventory.offHandInventory, module, count);
    player.inventory.markDirty();
  }

  private static int take(NonNullList<ItemStack> stacks, Item module, int count) {
    for (int i = 0; i < stacks.size() && count > 0; i++) {
      ItemStack s = stacks.get(i);
      if (s.getItem() == module) {
        int n = Math.min(count, s.getCount());
        s.shrink(n);
        count -= n;
      }
    }
    return count;
  }

  /**
   * Builds a checked plan for a player: unless they are in creative, an Escalator Module is taken
   * for each cell. The caller has already run {@link EscalatorPlanner#check} and counted them.
   */
  public static void build(World world, EntityPlayer player, RunPlan plan) {
    if (BlockEscalatorCell.instance() == null) {
      return;
    }
    int paid = player.capabilities.isCreativeMode ? 0 : plan.cells().size();
    if (paid > 0) {
      takeModules(player, paid);
    }
    build(world, plan, paid);
  }

  /**
   * Builds a checked plan: each cell placed facing the run's way, the floor block it replaces kept
   * to put back.
   *
   * @param paid how many of its cells an Escalator Module was spent on, and drop one again
   */
  static void build(World world, RunPlan plan, int paid) {
    place(world, plan, Collections.emptyMap(), paid);
    refreshMotion(world, plan.low());
  }

  private static void place(World world, RunPlan plan, Map<BlockPos, IBlockState> under,
      int paid) {
    BlockEscalatorCell block = BlockEscalatorCell.instance();
    if (block == null) {
      return;
    }
    int n = 0;
    for (RunPlan.Cell cell : plan.cells()) {
      IBlockState keep = under.get(cell.pos);
      boolean again = keep != null;
      if (!again) {
        IBlockState old = world.getBlockState(cell.pos);
        keep = classify(world, cell.pos) == Space.FLOOR ? old : null;
      } else if (keep.getMaterial() == Material.AIR) {
        keep = null;
      }
      IBlockState state = block.getDefaultState()
          .withProperty(BlockEscalatorCell.FACING, plan.facing())
          .withProperty(BlockEscalatorCell.MOTION,
              cell.shape.moving() ? RunMotion.STOPPED : RunMotion.STATIC);
      world.setBlockState(cell.pos, state, 2);
      TileEntity te = world.getTileEntity(cell.pos);
      if (te instanceof TileEntityEscalatorCell) {
        ((TileEntityEscalatorCell) te).setup(plan, cell, keep, n++ < paid);
        if (again) {
          // The state may be what it was, and then no block update would carry the new cell.
          ((TileEntityEscalatorCell) te).markDirtySync(world, cell.pos, true);
        }
      }
    }
  }

  /**
   * What the run {@code te} belongs to replaced, cell by cell (air where nothing), or {@code null}
   * if a cell of it is missing or not loaded.
   */
  @Nullable
  static Map<BlockPos, IBlockState> replacedByRun(World world, TileEntityEscalatorCell te) {
    RunPlan plan = te.plan();
    if (!plan.ok() || !te.inOwnRun()) {
      return null;
    }
    Map<BlockPos, IBlockState> under = new LinkedHashMap<>();
    for (RunPlan.Cell cell : plan.cells()) {
      TileEntity other = world.isBlockLoaded(cell.pos) ? world.getTileEntity(cell.pos) : null;
      if (!(other instanceof TileEntityEscalatorCell)
          || !((TileEntityEscalatorCell) other).sameRun(te)) {
        return null;
      }
      under.put(cell.pos, ((TileEntityEscalatorCell) other).replacedState());
    }
    return under;
  }

  /**
   * Turns a run into another between the same landings (its width, slope or second lane), which the
   * caller has checked against the world {@link #without} the old one. A cell both runs have never
   * stops being a cell, so nothing attached to it comes off. The modules spent on the old run count
   * towards the new, and what it has no cells for drop.
   */
  static void rebuild(World world, TileEntityEscalatorCell te, Map<BlockPos, IBlockState> under,
      RunPlan plan) {
    int paid = 0;
    for (BlockPos pos : under.keySet()) {
      TileEntity other = world.getTileEntity(pos);
      paid += other instanceof TileEntityEscalatorCell
          && ((TileEntityEscalatorCell) other).paid() ? 1 : 0;
    }
    BlockPos at = te.getPos();
    tearingDown = true;
    try {
      place(world, plan, under, paid);
      Set<BlockPos> kept = new HashSet<>();
      for (RunPlan.Cell cell : plan.cells()) {
        kept.add(cell.pos);
      }
      for (Map.Entry<BlockPos, IBlockState> old : under.entrySet()) {
        if (!kept.contains(old.getKey())) {
          world.setBlockState(old.getKey(), old.getValue(), 3);
        }
      }
    } finally {
      tearingDown = false;
    }
    refreshMotion(world, plan.low());
    dropModules(world, at, paid - plan.cells().size());
  }

  // --- changing -------------------------------------------------------------------------------

  /**
   * Changes the settings of the run the cell at {@code pos} belongs to: speed, direction, what
   * redstone does and the looks, never where its cells are ({@link EscalatorOptions#sameLayout}).
   * All of the run changes in the one tick or none of it does, since cells whose options differ
   * are not one run ({@link #verify}).
   *
   * @return why it could not, or {@code null} once it has
   */
  @Nullable
  public static RunPlan.Problem change(World world, BlockPos pos, EscalatorOptions options,
      EscalatorPlanner.Probe probe) {
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityEscalatorCell)) {
      return new RunPlan.Problem("csm.escalator.err.gone", null);
    }
    TileEntityEscalatorCell self = (TileEntityEscalatorCell) te;
    RunPlan plan = self.plan();
    if (!plan.ok() || !self.inOwnRun() || !self.options().sameLayout(options)) {
      return new RunPlan.Problem("csm.escalator.err.gone", null);
    }
    List<TileEntityEscalatorCell> cells = new ArrayList<>();
    for (RunPlan.Cell cell : plan.cells()) {
      if (!world.isBlockLoaded(cell.pos)) {
        return new RunPlan.Problem("csm.escalator.err.unloaded", cell.pos,
            EscalatorPlanner.fmt(cell.pos));
      }
      if (!probe.mayEdit(cell.pos)) {
        return new RunPlan.Problem("csm.escalator.err.protected", cell.pos,
            EscalatorPlanner.fmt(cell.pos));
      }
      TileEntity other = world.getTileEntity(cell.pos);
      if (!(other instanceof TileEntityEscalatorCell)
          || !((TileEntityEscalatorCell) other).sameRun(self)) {
        return new RunPlan.Problem("csm.escalator.err.gone", null);
      }
      cells.add((TileEntityEscalatorCell) other);
    }
    for (TileEntityEscalatorCell cell : cells) {
      cell.changeOptions(options);
    }
    refreshMotion(world, plan.low());
    return null;
  }

  // --- redstone -------------------------------------------------------------------------------

  /**
   * Sets every loaded moving cell of the run the cell at {@code pos} belongs to, to the motion its
   * options and redstone ask for: any cell powered stops (or reverses) the whole run.
   *
   * <p>A long run can be partly loaded. Power on a loaded cell counts at once, but no power on the
   * loaded cells says nothing of the rest, so the run is then left as it is: a stopped run must not
   * start because its emergency stop is out of sight. {@link #verify} looks again.</p>
   */
  public static void refreshMotion(World world, BlockPos pos) {
    if (!world.isBlockLoaded(pos)) {
      return;
    }
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityEscalatorCell)) {
      return;
    }
    TileEntityEscalatorCell self = (TileEntityEscalatorCell) te;
    RunPlan plan = self.plan();
    if (!plan.ok() || !self.inOwnRun()) {
      return;
    }
    boolean powered = false;
    boolean whole = true;
    for (RunPlan.Cell cell : plan.cells()) {
      // Asking for power reads up to two blocks away, which would load the chunk next door.
      if (!world.isAreaLoaded(cell.pos, 2)) {
        whole = false;
      } else if (world.isBlockPowered(cell.pos)) {
        powered = true;
        break;
      }
    }
    if (!powered && !whole) {
      return;
    }
    RunMotion want = RunMotion.of(self.options(), powered);
    for (RunPlan.Cell cell : plan.cells()) {
      if (!cell.shape.moving() || !world.isBlockLoaded(cell.pos)) {
        continue;
      }
      IBlockState state = world.getBlockState(cell.pos);
      if (state.getBlock() instanceof BlockEscalatorCell
          && state.getValue(BlockEscalatorCell.MOTION) != want) {
        world.setBlockState(cell.pos, state.withProperty(BlockEscalatorCell.MOTION, want), 2);
      }
    }
  }

  // --- coming down ----------------------------------------------------------------------------

  /**
   * Takes down the run the cell at {@code broken} belongs to: every other loaded cell of it is
   * replaced by the block it replaced (or air), and the modules the run cost drop at
   * {@code broken}. {@code restoreBroken} puts back the broken cell's own block too (a player
   * broke it; anything else breaking it has already replaced it). A cell that is no part of the
   * run it names ({@link TileEntityEscalatorCell#inOwnRun}) goes alone.
   */
  public static void tearDown(World world, BlockPos broken, TileEntityEscalatorCell te,
      boolean restoreBroken) {
    if (tearingDown) {
      return;
    }
    tearingDown = true;
    int modules = 0;
    try {
      RunPlan plan = te.plan();
      if (te.paid()) {
        modules++;
      }
      List<RunPlan.Cell> cells = te.inOwnRun() ? plan.cells() : Collections.emptyList();
      for (RunPlan.Cell cell : cells) {
        if (cell.pos.equals(broken) || !world.isBlockLoaded(cell.pos)) {
          continue;
        }
        TileEntity other = world.getTileEntity(cell.pos);
        if (!(other instanceof TileEntityEscalatorCell)
            || !((TileEntityEscalatorCell) other).sameRun(te)) {
          continue;
        }
        TileEntityEscalatorCell o = (TileEntityEscalatorCell) other;
        if (o.paid()) {
          modules++;
        }
        world.setBlockState(cell.pos, o.replacedState(), 3);
      }
      if (restoreBroken) {
        world.setBlockState(broken, te.replacedState(), 3);
      }
    } finally {
      tearingDown = false;
    }
    dropModules(world, broken, modules);
  }

  private static void dropModules(World world, BlockPos at, int modules) {
    Item module = moduleItem();
    while (module != null && modules > 0) {
      int n = Math.min(modules, 64);
      Block.spawnAsEntity(world, at, new ItemStack(module, n));
      modules -= n;
    }
  }

  /**
   * Checks the cells next to the one at {@code pos} are there, and takes it down with the rest of
   * its run if one is not (a run broken while part of it was not loaded). A cell whose neighbour
   * moves differently, and now and then the first landing, has the run's redstone looked at again,
   * for a change that came while part of it was not loaded.
   */
  public static void verify(World world, BlockPos pos) {
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityEscalatorCell)) {
      return;
    }
    TileEntityEscalatorCell self = (TileEntityEscalatorCell) te;
    if (!self.hasRun()) {
      return;   // a cell placed by hand: nothing to be whole
    }
    boolean refresh = pos.equals(self.low());
    RunMotion motion = world.getBlockState(pos).getValue(BlockEscalatorCell.MOTION);
    for (BlockPos next : EscalatorPlanner.neighbours(self.low(), self.high(), self.options(),
        pos)) {
      if (!world.isBlockLoaded(next)) {
        continue;
      }
      TileEntity other = world.getTileEntity(next);
      if (!(other instanceof TileEntityEscalatorCell)
          || !((TileEntityEscalatorCell) other).sameRun(self)) {
        tearDown(world, pos, self, true);
        return;
      }
      RunMotion theirs = world.getBlockState(next).getValue(BlockEscalatorCell.MOTION);
      refresh |= motion != theirs && motion != RunMotion.STATIC && theirs != RunMotion.STATIC;
    }
    if (refresh) {
      refreshMotion(world, pos);
    }
  }
}

package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;

/**
 * {@code /csmescalator}: planning, building, changing and removing runs from a script, without the
 * Escalator Planner or a player.
 *
 * <pre>
 * /csmescalator check  &lt;landing x y z&gt; &lt;landing x y z&gt; [option=value ...]
 * /csmescalator build  &lt;landing x y z&gt; &lt;landing x y z&gt; [option=value ...]
 * /csmescalator set    &lt;x y z&gt; option=value ...
 * /csmescalator remove &lt;x y z&gt;
 * /csmescalator info   &lt;x y z&gt;
 * </pre>
 *
 * <p>It plans, checks and builds with what the planner item uses ({@link EscalatorPlanner},
 * {@link EscalatorRuns}), but takes no modules and has no reach. The run's chunks are loaded for
 * the length of the command; one never generated is refused. Everything is checked before the first
 * block changes, so a command that fails leaves the world as it was. A player's edits are still
 * asked of spawn protection and claims.</p>
 *
 * <p>The replies are plain English, not translation keys: a dedicated server has no module's lang
 * file, and its console is where a script reads them.</p>
 *
 * @version 1.0
 * @since 2027.1
 */
public class CommandEscalator extends CommandBase {

  private static final String CHECK = "check";
  private static final String BUILD = "build";
  private static final String SET = "set";
  private static final String REMOVE = "remove";
  private static final String INFO = "info";

  /** The longest reply: a chat packet carries 32,767 characters. */
  private static final int MAX_REPLY = 24_000;

  @Override
  public String getName() {
    return "csmescalator";
  }

  @Override
  public String getUsage(ICommandSender sender) {
    return "/csmescalator check|build <x1> <y1> <z1> <x2> <y2> <z2> [option=value ...]"
        + " | /csmescalator set <x> <y> <z> option=value ..."
        + " | /csmescalator remove|info <x> <y> <z>";
  }

  @Override
  public int getRequiredPermissionLevel() {
    return 2;
  }

  @Override
  public void execute(MinecraftServer server, ICommandSender sender, String[] args)
      throws CommandException {
    String what = args.length == 0 ? "" : args[0];
    boolean landings = CHECK.equals(what) || BUILD.equals(what);
    boolean change = SET.equals(what);
    boolean known = landings || change || REMOVE.equals(what) || INFO.equals(what);
    if (!known || args.length < (landings ? 7 : change ? 5 : 4)
        || (!landings && !change && args.length > 4)) {
      throw new WrongUsageException(getUsage(sender));
    }
    World world = sender.getEntityWorld();
    BlockPos pos = parseBlockPos(sender, args, 1, false);
    try (LoadedChunks chunks = new LoadedChunks(world)) {
      if (landings) {
        BlockPos second = parseBlockPos(sender, args, 4, false);
        List<String> words = Arrays.asList(args).subList(7, args.length);
        checkOrBuild(sender, world, chunks, pos, second, words, BUILD.equals(what));
        return;
      }
      TileEntityEscalatorCell cell = cellAt(world, chunks, pos);
      if (change) {
        set(sender, world, chunks, pos, cell, Arrays.asList(args).subList(4, args.length));
      } else if (REMOVE.equals(what)) {
        remove(sender, world, pos, cell);
      } else {
        sender.sendMessage(new TextComponentString(info(world, pos, cell)));
      }
    }
  }

  // --- the subcommands --------------------------------------------------------------------------

  private void checkOrBuild(ICommandSender sender, World world, LoadedChunks chunks, BlockPos first,
      BlockPos second, List<String> words, boolean build) throws CommandException {
    EscalatorOptions options = parse(EscalatorOptions.DEFAULT, words, facing(first, second));
    RunPlan plan = plan(chunks, first, second, options);
    EntityPlayer player = playerOf(sender);
    refuse(build ? "Not built: " : "Does not fit: ",
        EscalatorPlanner.problems(plan, EscalatorRuns.probe(world, player), Integer.MAX_VALUE));
    if (!build) {
      sender.sendMessage(new TextComponentString("Fits: " + size(plan) + ", "
          + landings(plan) + "."));
      return;
    }
    askProtection(world, player, plan);
    EscalatorRuns.build(world, plan, 0);
    announce(sender, String.format("Built: %s, %s.", size(plan), landings(plan)));
  }

  private void set(ICommandSender sender, World world, LoadedChunks chunks, BlockPos pos,
      TileEntityEscalatorCell cell, List<String> words) throws CommandException {
    RunPlan old = cell.plan();
    if (!old.ok() || !cell.inOwnRun()) {
      throw new CommandException("The cell at " + at(pos) + " is not part of a whole run.");
    }
    EscalatorOptions options = parse(cell.options(), words, old.facing());
    EntityPlayer player = playerOf(sender);
    EscalatorPlanner.Probe probe = EscalatorRuns.probe(world, player);
    if (cell.options().sameLayout(options)) {
      RunPlan.Problem problem = EscalatorRuns.change(world, pos, options, probe);
      if (problem != null) {
        refuse("Not changed: ", Collections.singletonList(problem));
      }
    } else {
      Map<BlockPos, IBlockState> under = EscalatorRuns.replacedByRun(world, cell);
      if (under == null) {
        throw new CommandException("Not changed: part of the run is missing.");
      }
      RunPlan plan = plan(chunks, old.low(), old.high(), options);
      List<RunPlan.Problem> problems = new ArrayList<>(EscalatorPlanner.problems(plan,
          EscalatorRuns.without(under, probe), Integer.MAX_VALUE));
      for (BlockPos gone : under.keySet()) {
        if (!probe.mayEdit(gone)) {
          problems.add(new RunPlan.Problem(EscalatorPlanner.PROTECTED, gone,
              EscalatorPlanner.fmt(gone)));
        }
      }
      refuse("Not changed: ", problems);
      askProtection(world, player, plan);
      EscalatorRuns.rebuild(world, cell, under, plan);
    }
    announce(sender, String.format("Changed: %s, %s: %s", size(old.low(), old.high(), options),
        landings(old), EscalatorOptionText.describe(options, old.facing())));
  }

  private void remove(ICommandSender sender, World world, BlockPos pos,
      TileEntityEscalatorCell cell) throws CommandException {
    EntityPlayer player = playerOf(sender);
    RunPlan plan = cell.plan();
    boolean run = plan.ok() && cell.inOwnRun();
    if (player != null) {
      List<BlockPos> cells = new ArrayList<>();
      cells.add(pos);
      if (run) {
        plan.cells().forEach(c -> cells.add(c.pos));
      }
      EscalatorPlanner.Probe probe = EscalatorRuns.probe(world, player);
      for (BlockPos p : cells) {
        if (!probe.mayEdit(p)) {
          throw new CommandException("Not removed: you may not build at " + at(p) + ".");
        }
      }
      if (MinecraftForge.EVENT_BUS.post(
          new BlockEvent.BreakEvent(world, pos, world.getBlockState(pos), player))) {
        throw new CommandException("Not removed: you may not build at " + at(pos) + ".");
      }
    }
    EscalatorRuns.tearDown(world, pos, cell, true);
    if (run) {
      announce(sender, String.format("Removed: %s, %s.", size(plan), landings(plan)));
    } else {
      announce(sender, String.format("Removed the single cell at %s.", at(pos)));
    }
  }

  private static String info(World world, BlockPos pos, TileEntityEscalatorCell cell)
      throws CommandException {
    RunPlan plan = cell.plan();
    if (!plan.ok() || !cell.inOwnRun()) {
      throw new CommandException("The cell at " + at(pos) + " is not part of a run.");
    }
    int there = 0;
    RunMotion motion = RunMotion.STATIC;
    for (RunPlan.Cell c : plan.cells()) {
      TileEntity te = world.isBlockLoaded(c.pos) ? world.getTileEntity(c.pos) : null;
      if (te instanceof TileEntityEscalatorCell && ((TileEntityEscalatorCell) te).sameRun(cell)) {
        there++;
        if (c.shape.moving()) {
          motion = world.getBlockState(c.pos).getValue(BlockEscalatorCell.MOTION);
        }
      }
    }
    int all = plan.cells().size();
    String moving = motion.sign() == 0 ? "stopped"
        : "moving " + (motion.sign() > 0 ? "up" : "down");
    return at(plan.low()) + " " + at(plan.high()) + " "
        + EscalatorOptionText.describe(plan.options(), plan.facing()) + " (" + all + " cells, "
        + (there < all ? all - there + " of them missing, " : "") + moving + ")";
  }

  // --- the parts of them ------------------------------------------------------------------------

  /** The run's cell at a position, with all of its run loaded. */
  private static TileEntityEscalatorCell cellAt(World world, LoadedChunks chunks, BlockPos pos)
      throws CommandException {
    if (world.isOutsideBuildHeight(pos) || !chunks.load(pos)) {
      throw new CommandException("There is no escalator or walkway at " + at(pos) + ".");
    }
    TileEntity te = world.getTileEntity(pos);
    if (!(te instanceof TileEntityEscalatorCell)) {
      throw new CommandException("There is no escalator or walkway at " + at(pos) + ".");
    }
    TileEntityEscalatorCell cell = (TileEntityEscalatorCell) te;
    RunPlan plan = cell.plan();
    if (plan.ok() && cell.inOwnRun()) {
      chunks.load(plan);
    }
    return cell;
  }

  /** A plan with its chunks loaded, or the reason there cannot be one. */
  private static RunPlan plan(LoadedChunks chunks, BlockPos first, BlockPos second,
      EscalatorOptions options) throws CommandException {
    RunPlan plan = EscalatorPlanner.plan(first, second, options);
    if (!plan.ok()) {
      throw new CommandException(message(plan.error()));
    }
    if (plan.low().getY() < 0 || plan.high().getY() + EscalatorPlanner.HEADROOM > 255) {
      throw new CommandException("The run does not fit in the world's height: it needs "
          + EscalatorPlanner.HEADROOM + " clear blocks above " + at(plan.high()) + ".");
    }
    BlockPos missing = chunks.load(plan);
    if (missing != null) {
      throw new CommandException("The world has not been generated at " + at(missing) + ".");
    }
    return plan;
  }

  private static EscalatorOptions parse(EscalatorOptions base, List<String> words,
      @Nullable EnumFacing facing) throws CommandException {
    try {
      return EscalatorOptionText.parse(base, words, facing);
    } catch (IllegalArgumentException e) {
      throw new CommandException(plain(e.getMessage()));
    }
  }

  /** The way a run between two landings goes, or null if they do not line up. */
  @Nullable
  static EnumFacing facing(BlockPos first, BlockPos second) {
    boolean swap = second.getY() < first.getY();
    int dx = (second.getX() - first.getX()) * (swap ? -1 : 1);
    int dz = (second.getZ() - first.getZ()) * (swap ? -1 : 1);
    if ((dx == 0) == (dz == 0)) {
      return null;
    }
    return dx > 0 ? EnumFacing.EAST : dx < 0 ? EnumFacing.WEST
        : dz > 0 ? EnumFacing.SOUTH : EnumFacing.NORTH;
  }

  /** Asks the claims, as placing every cell by hand would. */
  private static void askProtection(World world, @Nullable EntityPlayer player, RunPlan plan)
      throws CommandException {
    if (player == null) {
      return;
    }
    for (RunPlan.Cell cell : plan.cells()) {
      if (ForgeEventFactory.onPlayerBlockPlace(player,
          BlockSnapshot.getBlockSnapshot(world, cell.pos), EnumFacing.UP, EnumHand.MAIN_HAND)
          .isCanceled()) {
        throw new CommandException("Nothing was changed: you may not build at " + at(cell.pos)
            + ".");
      }
    }
  }

  @Nullable
  private static EntityPlayer playerOf(ICommandSender sender) {
    return sender.getCommandSenderEntity() instanceof EntityPlayer
        ? (EntityPlayer) sender.getCommandSenderEntity() : null;
  }

  private static void refuse(String start, List<RunPlan.Problem> problems)
      throws CommandException {
    if (!problems.isEmpty()) {
      throw new CommandException(plain(start + describe(problems)));
    }
  }

  // --- words ------------------------------------------------------------------------------------

  /**
   * Tells the sender, and the operators, what was done. The text is finished here, not left as a
   * pattern for the listener to fill in: whatever reads the reply without translating it (a script's
   * console) would show the pattern.
   */
  private void announce(ICommandSender sender, String done) {
    notifyCommandListener(sender, this, done);
  }

  /** Every problem in one line, the places grouped by what is wrong with them. */
  static String describe(List<RunPlan.Problem> problems) {
    Map<String, Set<String>> places = new LinkedHashMap<>();
    for (RunPlan.Problem p : problems) {
      if (p.pos == null) {
        return message(p);
      }
      places.computeIfAbsent(p.key, k -> new LinkedHashSet<>()).add(at(p.pos));
    }
    StringBuilder out = new StringBuilder();
    for (Map.Entry<String, Set<String>> e : places.entrySet()) {
      out.append(out.length() == 0 ? "" : " ").append(reason(e.getKey())).append(' ');
      int n = 0;
      for (String place : e.getValue()) {
        if (out.length() > MAX_REPLY) {
          out.append(" and ").append(e.getValue().size() - n).append(" more");
          break;
        }
        out.append(n++ == 0 ? "" : ", ").append(place);
      }
      out.append('.');
    }
    return out.toString();
  }

  private static String reason(String key) {
    switch (key.substring(key.lastIndexOf('.') + 1)) {
      case "landing":
        return "a landing must be a plain solid floor block, at";
      case "blocked":
        return "something is in the way at";
      case "headroom":
        return "riders need two clear blocks above the run, at";
      case "protected":
        return "you may not build at";
      default:
        return "not loaded at";
    }
  }

  /** A problem with the landings themselves, as the planner's screen would say it. */
  static String message(RunPlan.Problem p) {
    Object[] a = p.args;
    switch (p.key.substring(p.key.lastIndexOf('.') + 1)) {
      case "same":
        return "The two landings must be different blocks.";
      case "inline":
        return "The landings must line up along X or Z (they are " + a[0]
            + " blocks out sideways).";
      case "level":
        return "A walkway starts and ends at the same height (these are " + a[0] + " apart).";
      case "norise":
        return "An escalator or ramp needs a rise: the landings are at the same height.";
      case "toohigh":
        return "Too high: at most " + a[0] + " blocks of rise (this is " + a[1] + ").";
      case "short":
      case "long":
        return "Too " + p.key.substring(p.key.lastIndexOf('.') + 1) + ": rising " + a[0]
            + ", the landings must be " + a[1] + " to " + a[2] + " blocks apart (these are "
            + a[3] + ").";
      case "gone":
        return "part of the run is missing.";
      default:
        return p.pos == null ? p.key : reason(p.key) + " " + at(p.pos) + ".";
    }
  }

  private static String size(RunPlan plan) {
    return size(plan.low(), plan.high(), plan.options());
  }

  private static String size(BlockPos low, BlockPos high, EscalatorOptions options) {
    int blocks = Math.abs(high.getX() - low.getX()) + Math.abs(high.getZ() - low.getZ()) + 1;
    return options.kind().key() + " " + blocks + " long, rising " + (high.getY() - low.getY())
        + ", " + blocks * (options.twoLanes() ? 2 : 1) + " cells";
  }

  private static String landings(RunPlan plan) {
    return "from " + at(plan.low()) + " to " + at(plan.high());
  }

  /** A position as a command takes it. */
  private static String at(BlockPos pos) {
    return pos.getX() + " " + pos.getY() + " " + pos.getZ();
  }

  /** A command message is a format string; what a player typed may hold a percent sign. */
  private static String plain(String text) {
    return text.replace("%", "%%");
  }

  // --- chunks -----------------------------------------------------------------------------------

  /** The chunks a command loaded, let go again when it is done. */
  private static final class LoadedChunks implements AutoCloseable {

    private final World world;
    private final List<Chunk> loaded = new ArrayList<>();

    LoadedChunks(World world) {
      this.world = world;
    }

    /** Loads the chunk at a position; false if the world has none there yet. */
    boolean load(BlockPos pos) {
      return load(new ChunkPos(pos));
    }

    private boolean load(ChunkPos at) {
      if (world.getChunkProvider().getLoadedChunk(at.x, at.z) != null) {
        return true;
      }
      if (!world.isChunkGeneratedAt(at.x, at.z)) {
        return false;
      }
      loaded.add(world.getChunk(at.x, at.z));
      return true;
    }

    /**
     * Loads a whole plan and what lies two blocks round it, which its redstone is read from.
     *
     * @return a cell the world has not been generated at, or null
     */
    @Nullable
    BlockPos load(RunPlan plan) {
      Collection<ChunkPos> round = new LinkedHashSet<>();
      Set<ChunkPos> own = new LinkedHashSet<>();
      for (RunPlan.Cell cell : plan.cells()) {
        if (own.add(new ChunkPos(cell.pos)) && !load(cell.pos)) {
          return cell.pos;
        }
        for (int dx = -2; dx <= 2; dx += 4) {
          for (int dz = -2; dz <= 2; dz += 4) {
            round.add(new ChunkPos(cell.pos.add(dx, 0, dz)));
          }
        }
      }
      round.forEach(this::load);
      return null;
    }

    @Override
    public void close() {
      if (!(world instanceof WorldServer)) {
        return;
      }
      WorldServer server = (WorldServer) world;
      for (Chunk chunk : loaded) {
        if (!server.getPlayerChunkMap().contains(chunk.x, chunk.z)) {
          server.getChunkProvider().queueUnload(chunk);
        }
      }
    }
  }

  // --- tab completion ---------------------------------------------------------------------------

  @Override
  public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
      String[] args, @Nullable BlockPos targetPos) {
    if (args.length == 1) {
      return getListOfStringsMatchingLastWord(args, CHECK, BUILD, SET, REMOVE, INFO);
    }
    boolean landings = CHECK.equals(args[0]) || BUILD.equals(args[0]);
    int coordinates = landings ? 7 : 4;
    if (args.length <= coordinates) {
      return getTabCompletionCoordinate(args, args.length <= 4 ? 1 : 4, targetPos);
    }
    if (!landings && !SET.equals(args[0])) {
      return Collections.emptyList();
    }
    return getListOfStringsMatchingLastWord(args,
        optionWords(Arrays.asList(args).subList(coordinates, args.length)));
  }

  /** What the last word may become: an option not given yet, or the values of the one begun. */
  static List<String> optionWords(List<String> words) {
    String last = words.get(words.size() - 1);
    int eq = last.indexOf('=');
    List<String> out = new ArrayList<>();
    if (eq >= 0) {
      String name = last.substring(0, eq);
      for (String value : EscalatorOptionText.OPTIONS.getOrDefault(name,
          Collections.emptyList())) {
        out.add(name + "=" + value);
      }
      return out;
    }
    for (String name : EscalatorOptionText.OPTIONS.keySet()) {
      if (words.stream().noneMatch(w -> w.startsWith(name + "="))) {
        out.add(name + "=");
      }
    }
    return out;
  }
}

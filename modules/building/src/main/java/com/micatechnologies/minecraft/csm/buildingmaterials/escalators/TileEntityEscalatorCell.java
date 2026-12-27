package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * One cell of a run: which run it belongs to (its two landings and options, from which
 * {@link EscalatorPlanner#plan} gives back every cell), what shape it is, the block it replaced and
 * whether it was paid for. Data only: never ticked, drawn by the baked model, and the run's motion
 * is in the block state.
 *
 * <p>NBT: {@code lo}, {@code hi} (the plan's landings, packed positions), {@code dl}, {@code dh}
 * (the same from this cell, which win: a run copied elsewhere is then a run of its own, and not
 * more of the one it was copied from), {@code op} (the packed
 * {@link EscalatorOptions}), {@code sh} (the {@link CellShape}), {@code sd} (balustrade sides),
 * {@code rb} and {@code rm} (the replaced block's registry name and metadata, absent for air) and
 * {@code pd} (an Escalator Module was spent on it, so one drops when the run comes down).</p>
 *
 * @version 1.0
 * @since 2026.12
 */
public class TileEntityEscalatorCell extends AbstractTileEntity {

  private static final String KEY_LOW = "lo";
  private static final String KEY_HIGH = "hi";
  private static final String KEY_LOW_OFFSET = "dl";
  private static final String KEY_HIGH_OFFSET = "dh";
  private static final String KEY_OPTIONS = "op";
  private static final String KEY_SHAPE = "sh";
  private static final String KEY_SIDES = "sd";
  private static final String KEY_REPLACED = "rb";
  private static final String KEY_REPLACED_META = "rm";
  private static final String KEY_PAID = "pd";

  private BlockPos low;
  private BlockPos high;
  private EscalatorOptions options = EscalatorOptions.DEFAULT;
  private CellShape shape = CellShape.FLAT;
  private int sides = RunPlan.LEFT | RunPlan.RIGHT;
  @Nullable
  private String replaced;
  private int replacedMeta;
  private boolean paid;

  /** Fills the cell in as it is built. */
  void setup(RunPlan plan, RunPlan.Cell cell, @Nullable IBlockState replacedState,
      boolean paid) {
    this.low = plan.low();
    this.high = plan.high();
    this.options = plan.options();
    this.shape = cell.shape;
    this.sides = cell.sides;
    this.paid = paid;
    this.replaced = null;
    this.replacedMeta = 0;
    if (replacedState != null && replacedState.getBlock().getRegistryName() != null) {
      this.replaced = replacedState.getBlock().getRegistryName().toString();
      this.replacedMeta = replacedState.getBlock().getMetaFromState(replacedState);
    }
    markDirty();
  }

  /** Gives the cell its run's changed settings, and tells the clients. */
  void changeOptions(EscalatorOptions changed) {
    options = changed;
    markDirtySync(world, pos, true);
  }

  /** Whether the cell has been filled in (a cell placed by hand has not). */
  public boolean hasRun() {
    return low != null && high != null;
  }

  /**
   * Whether this cell stands where its run has one. A copy saved before cells kept their landings
   * as offsets, or one turned as it was pasted, names a run it is no part of, and must not act on
   * that run.
   */
  boolean inOwnRun() {
    return hasRun() && EscalatorPlanner.contains(low, high, options, pos);
  }

  /** The cell's run, planned again from its landings; empty for a cell placed by hand. */
  public RunPlan plan() {
    if (!hasRun()) {
      return RunPlan.fail("csm.escalator.err.same");
    }
    return EscalatorPlanner.plan(low, high, options);
  }

  /** Whether another cell belongs to the same run as this one. */
  public boolean sameRun(TileEntityEscalatorCell other) {
    return hasRun() && low.equals(other.low) && high.equals(other.high)
        && options.equals(other.options);
  }

  @Nullable
  public BlockPos low() {
    return low;
  }

  @Nullable
  public BlockPos high() {
    return high;
  }

  public EscalatorOptions options() {
    return options;
  }

  public CellShape shape() {
    return shape;
  }

  public int sides() {
    return sides;
  }

  public boolean paid() {
    return paid;
  }

  /** The block to put back when the run comes down: the floor it replaced, or air. */
  public IBlockState replacedState() {
    if (replaced == null) {
      return Blocks.AIR.getDefaultState();
    }
    Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(replaced));
    if (block == null || block == Blocks.AIR) {
      return Blocks.AIR.getDefaultState();
    }
    @SuppressWarnings("deprecation")
    IBlockState state = block.getStateFromMeta(replacedMeta);
    return state;
  }

  /**
   * What the model draws from: shape (4 bits), sides (2), balustrade (2), finish (2), trim (2),
   * speed (2, which moving tread sprite).
   */
  public int look() {
    return look(shape, sides, options);
  }

  public static int look(CellShape shape, int sides, EscalatorOptions options) {
    return shape.ordinal()
        | (sides & 3) << 4
        | options.balustrade().ordinal() << 6
        | options.finish().ordinal() << 8
        | options.trim().ordinal() << 10
        | options.speed().ordinal() << 12;
  }

  @Override
  public void readNBT(NBTTagCompound c) {
    low = c.hasKey(KEY_LOW) ? BlockPos.fromLong(c.getLong(KEY_LOW)) : null;
    high = c.hasKey(KEY_HIGH) ? BlockPos.fromLong(c.getLong(KEY_HIGH)) : null;
    if (c.hasKey(KEY_LOW_OFFSET) && c.hasKey(KEY_HIGH_OFFSET)) {
      low = pos.add(BlockPos.fromLong(c.getLong(KEY_LOW_OFFSET)));
      high = pos.add(BlockPos.fromLong(c.getLong(KEY_HIGH_OFFSET)));
    }
    EscalatorOptions o = EscalatorOptions.unpack(c.getInteger(KEY_OPTIONS));
    options = o != null ? o : EscalatorOptions.DEFAULT;
    shape = CellShape.byIndex(c.getByte(KEY_SHAPE));
    sides = c.hasKey(KEY_SIDES) ? c.getByte(KEY_SIDES) & 3 : RunPlan.LEFT | RunPlan.RIGHT;
    replaced = c.hasKey(KEY_REPLACED) ? c.getString(KEY_REPLACED) : null;
    replacedMeta = c.getByte(KEY_REPLACED_META) & 15;
    paid = c.getBoolean(KEY_PAID);
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound c) {
    if (low != null && high != null) {
      c.setLong(KEY_LOW, low.toLong());
      c.setLong(KEY_HIGH, high.toLong());
      c.setLong(KEY_LOW_OFFSET, low.subtract(pos).toLong());
      c.setLong(KEY_HIGH_OFFSET, high.subtract(pos).toLong());
    }
    c.setInteger(KEY_OPTIONS, options.pack());
    c.setByte(KEY_SHAPE, (byte) shape.ordinal());
    c.setByte(KEY_SIDES, (byte) sides);
    if (replaced != null) {
      c.setString(KEY_REPLACED, replaced);
      c.setByte(KEY_REPLACED_META, (byte) replacedMeta);
    }
    if (paid) {
      c.setBoolean(KEY_PAID, true);
    }
    return c;
  }

  /** Only the look is drawn from this, so a sync that leaves it alone rebuilds nothing. */
  @Override
  protected long getBakedModelKey() {
    return look();
  }
}

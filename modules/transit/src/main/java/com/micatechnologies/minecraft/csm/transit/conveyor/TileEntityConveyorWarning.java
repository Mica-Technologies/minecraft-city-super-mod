package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTickableTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmChunks;
import com.micatechnologies.minecraft.csm.codeutils.CsmServerThread;
import com.micatechnologies.minecraft.csm.transit.TransitSounds;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * A conveyor beacon's, buzzer's or combined unit's tile entity: its settings and its warning.
 *
 * <p>By a line it warns two ways, as {@link Mode} allows. <b>Start-up:</b> when a line it stands by (within
 * a block of any of its cells) is told to start, {@link ConveyorLines} holds the line for this
 * device's {@link #getWarnSeconds} (the longest of its devices) and calls {@link #startWarning}:
 * the beacon flashes and the buzzer sounds once a second until the line moves. <b>Items:</b>
 * while items ride a conveyor within {@link #ITEM_REACH} blocks it flashes, and holds for two
 * seconds after the last one; the buzzer sounds once as items arrive. Or, as an alarm or jam
 * lamp ({@link Mode#POWERED}), it warns while it is powered and at no other time.</p>
 *
 * <p>It ticks every half second on the server only, and does nothing then unless it is warning
 * or watching for items. What the client sees is the block's {@code lit} bit, set only when it
 * changes, and the sounds: no packet on a cadence.</p>
 *
 * @since 2026.12
 */
public class TileEntityConveyorWarning extends AbstractTickableTileEntity {

  /** How far (blocks, sideways; up and down 2) a device looks for items on conveyors. */
  public static final int ITEM_REACH = 4;
  public static final int MIN_SECONDS = 1;
  public static final int MAX_SECONDS = 10;
  public static final int DEFAULT_SECONDS = 4;
  private static final int ITEM_HOLD_TICKS = 40;
  private static final int BUZZ_EVERY = 20;

  private static final String KEY_MODE = "wm";
  private static final String KEY_SOUND = "ws";
  private static final String KEY_SECONDS = "wt";

  /** When a device warns. */
  public enum Mode {
    OFF(false, false), STARTUP(true, false), ITEMS(false, true), BOTH(true, true),
    /** An alarm or jam lamp: on while it is powered, whatever its line and its belt do. */
    POWERED(false, false);

    public final boolean startup;
    public final boolean items;

    Mode(boolean startup, boolean items) {
      this.startup = startup;
      this.items = items;
    }

    public static Mode of(int ordinal) {
      Mode[] all = values();
      return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
    }

    public Mode next() {
      return values()[(ordinal() + 1) % values().length];
    }

    public String key() {
      return name().toLowerCase(java.util.Locale.ROOT);
    }
  }

  private Mode mode = Mode.BOTH;
  private boolean sound = true;
  private int warnSeconds = DEFAULT_SECONDS;

  private transient long warnUntil;
  private transient long itemsUntil;
  private transient long nextBuzz;
  private transient boolean hadItems;
  private transient boolean estop;
  private transient boolean powered;

  public Mode getMode() {
    return mode;
  }

  public boolean isSoundOn() {
    return sound;
  }

  public int getWarnSeconds() {
    return warnSeconds;
  }

  /** Sets the device up (from its GUI's packet; values are checked here too). */
  public void configure(Mode mode, boolean sound, int seconds) {
    this.mode = mode == null ? Mode.BOTH : mode;
    this.sound = sound;
    this.warnSeconds = MathHelper.clamp(seconds, MIN_SECONDS, MAX_SECONDS);
    if (world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
  }

  private BlockConveyorWarning device() {
    return world.getBlockState(pos).getBlock() instanceof BlockConveyorWarning
        ? (BlockConveyorWarning) world.getBlockState(pos).getBlock() : null;
  }

  /** How long this device warns before its line starts, 0 if it does not. */
  public int startupWarnTicks() {
    return mode.startup ? warnSeconds * 20 : 0;
  }

  /** Its line is about to start: warn for {@code ticks}. */
  public void startWarning(int ticks) {
    long now = world.getTotalWorldTime();
    warnUntil = now + ticks;
    nextBuzz = now;
    onTick();
  }

  /** An emergency stop on its line is latched (or was reset). */
  public void setEStop(boolean latched) {
    if (latched != estop) {
      estop = latched;
      nextBuzz = world.getTotalWorldTime();
      onTick();
    }
  }

  /** Its line's start was called off. */
  public void cancelWarning() {
    warnUntil = 0;
    onTick();
  }

  @Override
  public boolean doClientTick() {
    return false;
  }

  @Override
  public boolean pauseTicking() {
    return false;
  }

  @Override
  public long getTickRate() {
    return 10;
  }

  @Override
  public void onTick() {
    BlockConveyorWarning device = device();
    if (device == null) {
      return;
    }
    long now = world.getTotalWorldTime();
    boolean warning = now < warnUntil;
    boolean items = false;
    powered = CsmChunks.isBlockPoweredIfLoaded(world, pos, powered);
    if (mode.items) {
      // a photo-eye (or any signal) wired to it counts as items approaching
      items = powered || itemsNear();
      if (items) {
        itemsUntil = now + ITEM_HOLD_TICKS;
        if (!hadItems && sound && device.kind.sounds) {
          buzz();
        }
      }
    }
    hadItems = items;
    warning = mode == Mode.POWERED ? powered : warning || estop;
    if (warning && sound && device.kind.sounds && now >= nextBuzz) {
      buzz();
      nextBuzz = now + BUZZ_EVERY;
    }
    boolean lit = warning || (mode.items && now < itemsUntil);
    IBlockState state = world.getBlockState(pos);
    if (state.getValue(BlockConveyorWarning.LIT) != lit) {
      world.setBlockState(pos, state.withProperty(BlockConveyorWarning.LIT, lit), 2);
    }
  }

  private void buzz() {
    world.playSound(null, pos, TransitSounds.CONVEYOR_BUZZER.getSoundEvent(),
        SoundCategory.BLOCKS, 1.0F, 1.0F);
  }

  /** Whether items or riders are on the belt cells around it ({@link ConveyorSensors}). */
  private boolean itemsNear() {
    return ConveyorSensors.occupiedNear(world, pos.getX(), pos.getY(), pos.getZ(), ITEM_REACH,
        2);
  }

  @Override
  public void onLoad() {
    super.onLoad();
    if (world != null && !world.isRemote) {
      CsmServerThread.runOnLoad(this, () -> {
        ConveyorLines.addDevice(world, pos);
        // a stop latched on its line is not saved here: the line says so when it is looked at
        ConveyorLines.requestNearOnLoad(world, pos);
      });
    }
  }

  @Override
  public void invalidate() {
    super.invalidate();
    if (world != null && !world.isRemote) {
      BlockPos at = pos;
      CsmServerThread.runOnUnloadByPos(this, () -> ConveyorLines.removeDevice(world, at, this));
    }
  }

  @Override
  public void onChunkUnload() {
    super.onChunkUnload();
    if (world != null && !world.isRemote) {
      BlockPos at = pos;
      CsmServerThread.runOnUnloadByPos(this, () -> ConveyorLines.removeDevice(world, at, this));
    }
  }

  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    Mode m = Mode.of(compound.hasKey(KEY_MODE) ? compound.getByte(KEY_MODE) : Mode.BOTH.ordinal());
    mode = m == null ? Mode.BOTH : m;
    sound = !compound.hasKey(KEY_SOUND) || compound.getBoolean(KEY_SOUND);
    warnSeconds = compound.hasKey(KEY_SECONDS)
        ? MathHelper.clamp(compound.getByte(KEY_SECONDS), MIN_SECONDS, MAX_SECONDS)
        : DEFAULT_SECONDS;
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setByte(KEY_MODE, (byte) mode.ordinal());
    compound.setBoolean(KEY_SOUND, sound);
    compound.setByte(KEY_SECONDS, (byte) warnSeconds);
    return compound;
  }
}

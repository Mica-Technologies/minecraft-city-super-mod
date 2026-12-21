package com.micatechnologies.minecraft.csm.transit.conveyor;

import java.util.Collection;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;

/**
 * A splitter's, diverter's or screening machine's tile entity: a conveyor cell's, plus its
 * router. The splitter saves whose turn it is, so a split survives the chunk unloading; the
 * diverter and the screening machine save their filter and their divert side, which their GUI
 * shows (so they are sent to the client too).
 *
 * @since 2026.12
 */
public class TileEntityConveyorRouter extends TileEntityConveyor {

  private static final String KEY_NEXT = "nx";
  private static final String KEY_FILTER = "fl";
  private static final String KEY_RIGHT = "dr";
  private static final String KEY_CODES = "dc";
  private static final String KEY_PRINT = "pc";

  /** A tag printer's code ({@link BagTags}), or empty. */
  private String printCode = "";

  private final ConveyorRouter.Splitter splitter = new ConveyorRouter.Splitter();
  private final ConveyorRouter.Diverter diverter = new ConveyorRouter.Diverter();

  /** The router for a block of {@code type}. */
  public ConveyorRouter routerFor(ConveyorType type) {
    return type == ConveyorType.SPLITTER ? splitter : diverter;
  }

  public ConveyorRouter.Splitter getSplitter() {
    return splitter;
  }

  public ConveyorRouter.Diverter getDiverter() {
    return diverter;
  }

  /** How long a screening machine's comparator output stays up after a suspect item. */
  public static final int ALARM_TICKS = 20;

  private transient long alarmUntil;

  public String getPrintCode() {
    return printCode;
  }

  /**
   * Sets a tag printer's code, or a tag reader's codes and side (from the GUI's packet, each code
   * already made canonical).
   */
  public void setTags(String print, Collection<String> codes, boolean right) {
    String p = BagTags.normalize(print);
    printCode = p == null ? "" : p;
    diverter.setDestinations(codes);
    diverter.setDivertRight(right);
    if (world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
  }

  /** Called after a route: the splitter's turn moved on. */
  public void routed() {
    markDirty();
  }

  /** A screening machine sent an item to its suspect exit. */
  public void alarm(long now) {
    alarmUntil = now + ALARM_TICKS;
  }

  public boolean isAlarming(long now) {
    return now < alarmUntil;
  }

  /**
   * Sets the filter and divert side (from the GUI's packet, already checked).
   *
   * @param entries the entries
   * @param right   whether matches leave by the right
   */
  public void setFilter(List<ConveyorFilter.Entry> entries, boolean right) {
    diverter.getFilter().set(entries);
    diverter.setDivertRight(right);
    if (world != null && !world.isRemote) {
      markDirtySync(world, pos, true);
    }
  }

  @Override
  public void readNBT(NBTTagCompound compound) {
    super.readNBT(compound);
    splitter.setNext(compound.getByte(KEY_NEXT));
    diverter.getFilter().read(compound, KEY_FILTER);
    diverter.setDivertRight(compound.getBoolean(KEY_RIGHT));
    diverter.setDestinations(BagTags.parseList(compound.getString(KEY_CODES)));
    String p = BagTags.normalize(compound.getString(KEY_PRINT));
    printCode = p == null ? "" : p;
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    super.writeNBT(compound);
    compound.setByte(KEY_NEXT, (byte) splitter.getNext());
    diverter.getFilter().write(compound, KEY_FILTER);
    compound.setBoolean(KEY_RIGHT, diverter.isDivertRight());
    if (!diverter.getDestinations().isEmpty()) {
      compound.setString(KEY_CODES, BagTags.join(diverter.getDestinations()));
    }
    if (!printCode.isEmpty()) {
      compound.setString(KEY_PRINT, printCode);
    }
    return compound;
  }
}

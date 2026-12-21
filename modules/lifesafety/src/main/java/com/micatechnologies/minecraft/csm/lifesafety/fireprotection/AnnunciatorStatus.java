package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.lifesafety.BlockFireAlarmControlPanel;
import com.micatechnologies.minecraft.csm.lifesafety.FireAlarmZones;
import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmControlPanel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * What a remote annunciator knows of its panel (#403): the panel's alarm, supervisory and trouble
 * state, the first alarm, and the devices it is missing. Built on the server from the panel once a
 * second ({@link BlockRemoteAnnunciator#followPanel}), kept on the annunciator's tile entity and
 * synced to the clients, where the face renderer and the GUI read it. The panel may be far off in a
 * chunk the client never has, so nothing on the client reads the panel itself.
 *
 * <p>The LEDs and the four LCD lines are worked out here, from the fields alone, so the face and
 * the GUI can never disagree. Device names are resolved by the caller, on the client.</p>
 *
 * @since 2026.12
 */
public final class AnnunciatorStatus {

  /** Linked to a panel that answered. */
  public static final int LINK_OK = 0;
  /** Not linked to any panel. */
  public static final int LINK_NONE = 1;
  /** Linked, but the panel's position holds no panel: a communication fault. */
  public static final int LINK_NO_PANEL = 2;

  /** An LED that is off. */
  public static final int LED_OFF = 0;
  /** An LED lit steady. */
  public static final int LED_ON = 1;
  /** An LED flashing: something not yet acknowledged. */
  public static final int LED_FLASH = 2;

  /** Characters across the display, per line: the real 5860's 4 x 20 LCD. */
  public static final int LCD_COLUMNS = 20;

  /** Lines on the display. */
  public static final int LCD_ROWS = 4;

  /** Columns the clock takes at the right of SYSTEM NORMAL's first line ("12:00P"). */
  public static final int CLOCK_COLUMNS = 6;

  /** How many missing devices of each kind are carried to the client. */
  public static final int MAX_LISTED_MISSING = 16;

  private static final String KEY_LINK = "lk";
  private static final String KEY_PANEL = "pp";
  private static final String KEY_TITLE = "pt";
  private static final String KEY_FLAGS = "f";
  private static final String KEY_ZONES = "zn";
  private static final String KEY_ORIGIN = "op";
  private static final String KEY_ORIGIN_NAME = "on";
  private static final String KEY_ORIGIN_ZONE = "oz";
  private static final String KEY_APPLIANCES = "na";
  private static final String KEY_INITIATING = "ni";
  private static final String KEY_MISSING_APPLIANCES = "ma";
  private static final String KEY_MISSING_INITIATING = "mi";
  private static final String KEY_MISSING_APPLIANCE_COUNT = "mac";
  private static final String KEY_MISSING_INITIATING_COUNT = "mic";

  private static final int F_ALARM = 1;
  private static final int F_ACK = 1 << 1;
  private static final int F_SILENCED = 1 << 2;
  private static final int F_DRILL = 1 << 3;
  private static final int F_CO = 1 << 4;
  private static final int F_STORM = 1 << 5;
  private static final int F_TROUBLE_LATCHED = 1 << 6;
  private static final int F_ZONED = 1 << 7;

  /** Longest title or device registry name kept. */
  private static final int MAX_NAME = 96;

  private int link = LINK_NONE;
  private BlockPos panelPos;
  private String panelTitle = "";
  private int flags;
  private int alarmZones;
  private BlockPos originPos;
  private String originName = "";
  private int originZone;
  private int appliances;
  private int initiating;
  private int missingApplianceCount;
  private int missingInitiatingCount;
  private final List<BlockPos> missingAppliances = new ArrayList<>();
  private final List<BlockPos> missingInitiating = new ArrayList<>();

  private AnnunciatorStatus() {
  }

  /**
   * An annunciator with no panel. Its only news is whether an alarm sounds near it.
   *
   * @param alarmNearby whether a fire alarm is sounding near the annunciator
   *
   * @return the status
   */
  public static AnnunciatorStatus unlinked(boolean alarmNearby) {
    AnnunciatorStatus s = new AnnunciatorStatus();
    s.link = LINK_NONE;
    s.flags = alarmNearby ? F_ALARM : 0;
    return s;
  }

  /**
   * An annunciator whose panel is gone from its position.
   *
   * @param panelPos where the panel was
   *
   * @return the status
   */
  public static AnnunciatorStatus noPanel(BlockPos panelPos) {
    AnnunciatorStatus s = new AnnunciatorStatus();
    s.link = LINK_NO_PANEL;
    s.panelPos = panelPos.toImmutable();
    return s;
  }

  /**
   * Reads a panel, on the server.
   *
   * @param world    the world
   * @param panelPos the panel's position
   * @param panel    the panel
   *
   * @return the status
   */
  public static AnnunciatorStatus fromPanel(World world, BlockPos panelPos,
      TileEntityFireAlarmControlPanel panel) {
    AnnunciatorStatus s = new AnnunciatorStatus();
    s.link = LINK_OK;
    s.panelPos = panelPos.toImmutable();
    Block block = world.getBlockState(panelPos).getBlock();
    s.panelTitle = block instanceof BlockFireAlarmControlPanel
        ? ((BlockFireAlarmControlPanel) block).getPanelTitle() : "CSM 4100";
    boolean alarm = panel.getAlarmState();
    int f = 0;
    f |= alarm ? F_ALARM : 0;
    f |= alarm && panel.getAcknowledged() ? F_ACK : 0;
    f |= alarm && panel.getAudibleSilence() ? F_SILENCED : 0;
    f |= alarm && panel.getDrill() ? F_DRILL : 0;
    f |= alarm && panel.getCarbonMonoxideOnly() ? F_CO : 0;
    f |= panel.getAlarmStormState() ? F_STORM : 0;
    f |= panel.getTrouble() ? F_TROUBLE_LATCHED : 0;
    f |= panel.hasZonedAppliances() ? F_ZONED : 0;
    s.flags = f;
    s.alarmZones = alarm ? panel.getAlarmZones() : 0;
    BlockPos origin = panel.getAlarmOriginPos();
    if (alarm && origin != null) {
      s.originPos = origin.toImmutable();
      String name = panel.getAlarmOriginName();
      s.originName = name == null ? "" : name;
      s.originZone = panel.getAlarmOriginZone();
    }
    s.appliances = panel.getConnectedAppliances().size();
    s.initiating = panel.getLinkedInitiatingDevices().size();
    // A missing NAC booster is shown with the missing appliances: everything on it is silent
    List<BlockPos> ma = new java.util.ArrayList<>(panel.getMissingAppliances());
    ma.addAll(panel.getMissingBoosters());
    List<BlockPos> mi = panel.getMissingInitiatingDevices();
    s.missingApplianceCount = ma.size();
    s.missingInitiatingCount = mi.size();
    s.missingAppliances.addAll(ma.subList(0, Math.min(MAX_LISTED_MISSING, ma.size())));
    s.missingInitiating.addAll(mi.subList(0, Math.min(MAX_LISTED_MISSING, mi.size())));
    return s;
  }

  /**
   * The same status with the alarm as the panel registry reports it, for a panel whose chunk is
   * not loaded: the rest is kept as it was last seen.
   *
   * @param alarm whether the panel is in alarm
   *
   * @return this status, or a copy with the alarm changed
   */
  public AnnunciatorStatus withAlarm(boolean alarm) {
    if (alarm == isAlarm()) {
      return this;
    }
    AnnunciatorStatus s = fromNbt(toNbt());
    if (alarm) {
      s.flags |= F_ALARM;
    } else {
      s.flags &= ~(F_ALARM | F_ACK | F_SILENCED | F_DRILL | F_CO);
      s.alarmZones = 0;
      s.originPos = null;
      s.originName = "";
      s.originZone = 0;
    }
    return s;
  }

  // ----------------------------------------------------------------------------------------
  // NBT
  // ----------------------------------------------------------------------------------------

  /**
   * Writes the status for the tile entity and its sync packet.
   *
   * @return the compound
   */
  public NBTTagCompound toNbt() {
    NBTTagCompound tag = new NBTTagCompound();
    tag.setByte(KEY_LINK, (byte) link);
    if (panelPos != null) {
      tag.setIntArray(KEY_PANEL, new int[] {panelPos.getX(), panelPos.getY(), panelPos.getZ()});
    }
    if (!panelTitle.isEmpty()) {
      tag.setString(KEY_TITLE, panelTitle);
    }
    tag.setInteger(KEY_FLAGS, flags);
    if (alarmZones != 0) {
      tag.setInteger(KEY_ZONES, alarmZones);
    }
    if (originPos != null) {
      tag.setIntArray(KEY_ORIGIN, new int[] {originPos.getX(), originPos.getY(), originPos.getZ()});
      tag.setString(KEY_ORIGIN_NAME, originName);
      tag.setInteger(KEY_ORIGIN_ZONE, originZone);
    }
    tag.setInteger(KEY_APPLIANCES, appliances);
    tag.setInteger(KEY_INITIATING, initiating);
    if (missingApplianceCount > 0) {
      tag.setInteger(KEY_MISSING_APPLIANCE_COUNT, missingApplianceCount);
      tag.setIntArray(KEY_MISSING_APPLIANCES, flatten(missingAppliances));
    }
    if (missingInitiatingCount > 0) {
      tag.setInteger(KEY_MISSING_INITIATING_COUNT, missingInitiatingCount);
      tag.setIntArray(KEY_MISSING_INITIATING, flatten(missingInitiating));
    }
    return tag;
  }

  /**
   * Reads a status written by {@link #toNbt()}. Everything is bounded, since the compound comes
   * from a save or a server.
   *
   * @param tag the compound
   *
   * @return the status
   */
  public static AnnunciatorStatus fromNbt(NBTTagCompound tag) {
    AnnunciatorStatus s = new AnnunciatorStatus();
    int link = tag.getByte(KEY_LINK);
    s.link = link == LINK_OK || link == LINK_NO_PANEL ? link : LINK_NONE;
    s.panelPos = pos(tag.getIntArray(KEY_PANEL));
    s.panelTitle = cap(tag.getString(KEY_TITLE));
    s.flags = tag.getInteger(KEY_FLAGS);
    s.alarmZones = tag.getInteger(KEY_ZONES) & FireAlarmZones.ALL;
    s.originPos = pos(tag.getIntArray(KEY_ORIGIN));
    s.originName = cap(tag.getString(KEY_ORIGIN_NAME));
    s.originZone = FireAlarmZones.clamp(tag.getInteger(KEY_ORIGIN_ZONE));
    s.appliances = Math.max(0, tag.getInteger(KEY_APPLIANCES));
    s.initiating = Math.max(0, tag.getInteger(KEY_INITIATING));
    s.missingApplianceCount = Math.max(0, tag.getInteger(KEY_MISSING_APPLIANCE_COUNT));
    s.missingInitiatingCount = Math.max(0, tag.getInteger(KEY_MISSING_INITIATING_COUNT));
    unflatten(tag.getIntArray(KEY_MISSING_APPLIANCES), s.missingAppliances);
    unflatten(tag.getIntArray(KEY_MISSING_INITIATING), s.missingInitiating);
    return s;
  }

  private static int[] flatten(List<BlockPos> list) {
    int[] out = new int[list.size() * 3];
    for (int i = 0; i < list.size(); i++) {
      BlockPos p = list.get(i);
      out[i * 3] = p.getX();
      out[i * 3 + 1] = p.getY();
      out[i * 3 + 2] = p.getZ();
    }
    return out;
  }

  private static void unflatten(int[] in, List<BlockPos> out) {
    for (int i = 0; i + 2 < in.length && out.size() < MAX_LISTED_MISSING; i += 3) {
      out.add(new BlockPos(in[i], in[i + 1], in[i + 2]));
    }
  }

  private static BlockPos pos(int[] xyz) {
    return xyz.length == 3 ? new BlockPos(xyz[0], xyz[1], xyz[2]) : null;
  }

  private static String cap(String s) {
    return s.length() > MAX_NAME ? s.substring(0, MAX_NAME) : s;
  }

  // ----------------------------------------------------------------------------------------
  // State
  // ----------------------------------------------------------------------------------------

  public int getLink() {
    return link;
  }

  public BlockPos getPanelPos() {
    return panelPos;
  }

  public String getPanelTitle() {
    return panelTitle.isEmpty() ? "CSM 4100" : panelTitle;
  }

  public boolean isAlarm() {
    return (flags & F_ALARM) != 0;
  }

  public boolean isAcknowledged() {
    return (flags & F_ACK) != 0;
  }

  public boolean isSilenced() {
    return (flags & F_SILENCED) != 0;
  }

  public boolean isDrill() {
    return (flags & F_DRILL) != 0;
  }

  public boolean isSupervisory() {
    return (flags & F_STORM) != 0;
  }

  /** An unacknowledged trouble: a device went missing since the last ACK. */
  public boolean isTroubleLatched() {
    return (flags & F_TROUBLE_LATCHED) != 0;
  }

  /** Whether the panel can be operated from here. */
  public boolean canOperate() {
    return link == LINK_OK;
  }

  private int missingTotal() {
    return missingApplianceCount + missingInitiatingCount;
  }

  /** Any trouble at all, acknowledged or not, as the panel's TROUBLE lamp shows it. */
  public boolean hasTrouble() {
    return link == LINK_NO_PANEL || (link == LINK_OK
        && (isTroubleLatched() || missingTotal() > 0 || appliances == 0));
  }

  /** Linked, and nothing in alarm, supervisory or trouble: the display reads SYSTEM NORMAL. */
  public boolean isNormal() {
    return link == LINK_OK && !isAlarm() && !isSupervisory() && !hasTrouble();
  }

  /** The AC POWER LED: lit steady whenever the annunciator is on a panel's bus. */
  public int powerLed() {
    return link == LINK_NONE ? LED_OFF : LED_ON;
  }

  /** The ALARM LED: flashing until the alarm is acknowledged, then steady. */
  public int alarmLed() {
    if (!isAlarm()) {
      return LED_OFF;
    }
    return isAcknowledged() ? LED_ON : LED_FLASH;
  }

  /** The SUPERVISORY LED: the panel's storm warning, which its own SUPERVISORY lamp shows. */
  public int supervisoryLed() {
    return isSupervisory() ? LED_ON : LED_OFF;
  }

  /** The TROUBLE LED: flashing for an unacknowledged trouble, steady while a fault remains. */
  public int troubleLed() {
    if (isTroubleLatched() || link == LINK_NO_PANEL) {
      return LED_FLASH;
    }
    return hasTrouble() ? LED_ON : LED_OFF;
  }

  /** The SILENCED LED: lit while the panel's signals are silenced. */
  public int silencedLed() {
    return isSilenced() ? LED_ON : LED_OFF;
  }

  // ----------------------------------------------------------------------------------------
  // Text
  // ----------------------------------------------------------------------------------------

  /**
   * One entry of the annunciator's event list: a category and the four lines the LCD shows, each
   * at most {@link #LCD_COLUMNS} long. The first line leaves room at its right for the corner text
   * the caller draws there: the "1/N" event counter, or SYSTEM NORMAL's clock.
   */
  public static final class Event {

    /** Alarm, red. */
    public static final int ALARM = 0;
    /** Supervisory, yellow. */
    public static final int SUPERVISORY = 1;
    /** Trouble, yellow. */
    public static final int TROUBLE = 2;
    /** A status line: silenced, acknowledged, normal. */
    public static final int STATUS = 3;

    public final int kind;
    /** The display's lines, always {@link #LCD_ROWS} of them, empty where nothing is shown. */
    private final String[] lines;
    /** The whole message on one line, for the screen's event list. */
    public final String text;

    Event(int kind, int reserve, String... fields) {
      this.kind = kind;
      this.lines = layout(reserve, fields);
      StringBuilder sb = new StringBuilder();
      for (String field : fields) {
        if (field != null && !field.isEmpty()) {
          sb.append(sb.length() == 0 ? "" : "  ").append(field);
        }
      }
      this.text = sb.toString();
    }

    /**
     * A line of the display.
     *
     * @param row 0 to {@link #LCD_ROWS} - 1
     *
     * @return the line, never null
     */
    public String line(int row) {
      return lines[row];
    }
  }

  /** What an event says before it is laid out: its kind and its fields, each on its own line. */
  private static final class Draft {

    final int kind;
    final String[] fields;

    Draft(int kind, String... fields) {
      this.kind = kind;
      this.fields = fields;
    }
  }

  /**
   * The events, most important first, as the annunciator steps through them: alarms, then
   * supervisories, then troubles, then the status lines. Never empty.
   *
   * @param deviceName resolves a block registry name to the name to show (on the client, its
   *                   localised name); may return an empty string
   *
   * @return the events
   */
  public List<Event> events(Function<String, String> deviceName) {
    List<Draft> out = new ArrayList<>();
    if (link == LINK_NONE) {
      out.add(new Draft(isAlarm() ? Event.ALARM : Event.STATUS, "NOT LINKED TO A PANEL",
          isAlarm() ? "FIRE ALARM SOUNDING NEARBY" : "LINK WITH THE FIRE ALARM LINKER"));
    } else if (link == LINK_NO_PANEL) {
      out.add(new Draft(Event.TROUBLE, "TROUBLE", "COMMUNICATION FAULT",
          "NO PANEL AT " + xyz(panelPos)));
    } else {
      linkedEvents(out, deviceName);
    }
    // The first line of each leaves room for the corner: the "1/N" counter when there is more than
    // one event, the clock on SYSTEM NORMAL
    int reserve;
    if (out.size() > 1) {
      reserve = counter(out.size(), out.size()).length() + 1;
    } else {
      reserve = isNormal() ? CLOCK_COLUMNS + 1 : 0;
    }
    List<Event> events = new ArrayList<>(out.size());
    for (Draft d : out) {
      events.add(new Event(d.kind, reserve, d.fields));
    }
    return Collections.unmodifiableList(events);
  }

  private void linkedEvents(List<Draft> out, Function<String, String> deviceName) {
    if (isAlarm()) {
      String head = isDrill() ? "EVACUATION DRILL"
          : (flags & F_CO) != 0 ? "CO ALARM" : "FIRE ALARM";
      if (originPos == null) {
        out.add(new Draft(Event.ALARM, head,
            isDrill() ? "STARTED AT THE PANEL" : "NO DEVICE REPORTED", zonesText()));
      } else {
        String where = (originZone != FireAlarmZones.GENERAL ? "Z" + originZone + " " : "")
            + xyz(originPos);
        String name = originName.isEmpty() ? "" : deviceName.apply(originName);
        name = name == null ? "" : name.toUpperCase(java.util.Locale.ROOT);
        out.add(new Draft(Event.ALARM, head, where, name, zonesText()));
      }
    }
    if (isSupervisory()) {
      out.add(new Draft(Event.SUPERVISORY, "SUPERVISORY", "STORM WARNING",
          "STORM MESSAGE ON THE SPEAKERS"));
    }
    if (isTroubleLatched()) {
      out.add(new Draft(Event.TROUBLE, "TROUBLE", "DEVICE REMOVED", "PRESS ACK TO ACKNOWLEDGE"));
    }
    int total = missingTotal();
    int listed = 0;
    for (BlockPos p : missingAppliances) {
      listed++;
      out.add(new Draft(Event.TROUBLE, "TROUBLE", "MISSING APPLIANCE", "AT " + xyz(p)));
    }
    for (BlockPos p : missingInitiating) {
      listed++;
      out.add(new Draft(Event.TROUBLE, "TROUBLE", "MISSING INITIATING", "AT " + xyz(p)));
    }
    if (total > listed) {
      out.add(new Draft(Event.TROUBLE, "TROUBLE", (total - listed) + " MORE MISSING",
          "SEE THE PANEL FOR THE REST"));
    }
    if (appliances == 0) {
      out.add(new Draft(Event.TROUBLE, "TROUBLE", "NO APPLIANCES LINKED",
          "LINK HORNS AND STROBES TO THE PANEL"));
    }
    if (isAlarm() && isSilenced()) {
      out.add(new Draft(Event.STATUS, "SIGNALS SILENCED", "STROBES STILL FLASHING"));
    }
    if (isAlarm() && isAcknowledged()) {
      out.add(new Draft(Event.STATUS, "ALARM ACKNOWLEDGED"));
    }
    if (out.isEmpty()) {
      out.add(new Draft(Event.STATUS, "SYSTEM NORMAL", getPanelTitle(),
          appliances + " APPLIANCES", initiating + " INITIATING"));
    }
  }

  /**
   * The event counter shown at the right of the first line, as the 5860 numbers its events.
   *
   * @param index the event shown, from 1
   * @param total how many events there are
   *
   * @return the counter, or empty for a single event
   */
  public static String counter(int index, int total) {
    return total > 1 ? index + "/" + total : "";
  }

  /** The zones in alarm, as the panel's display gives them, or empty for an unzoned system. */
  private String zonesText() {
    if (alarmZones == 0 || (alarmZones == FireAlarmZones.ALL && (flags & F_ZONED) == 0)) {
      return "";
    }
    return FireAlarmZones.describeMask(alarmZones);
  }

  private static String xyz(BlockPos p) {
    return p == null ? "?" : p.getX() + "," + p.getY() + "," + p.getZ();
  }

  /**
   * Lays fields out on the display: each starts a new line and wraps at word boundaries, a word too
   * long for a line breaking after a comma (coordinates) or, failing that, where the line ends. The
   * first line is {@code reserve} columns short, for the corner text. A message longer than the
   * display loses its last lines: the fields are ordered so that what matters comes first.
   *
   * @param reserve columns kept free at the right of the first line
   * @param fields  the fields; null or empty ones are skipped
   *
   * @return exactly {@link #LCD_ROWS} lines
   */
  static String[] layout(int reserve, String... fields) {
    List<String> rows = new ArrayList<>();
    int first = Math.max(1, LCD_COLUMNS - Math.max(0, reserve));
    for (String field : fields) {
      if (field == null || field.trim().isEmpty()) {
        continue;
      }
      wrap(field.trim(), rows, first);
    }
    String[] out = new String[LCD_ROWS];
    for (int i = 0; i < LCD_ROWS; i++) {
      out[i] = i < rows.size() ? rows.get(i) : "";
    }
    return out;
  }

  /** Wraps one field onto new lines at the end of {@code rows}. */
  private static void wrap(String field, List<String> rows, int firstWidth) {
    StringBuilder line = new StringBuilder();
    for (String word : field.split(" +")) {
      String rest = word;
      while (!rest.isEmpty()) {
        int width = rows.isEmpty() ? firstWidth : LCD_COLUMNS;
        int room = line.length() == 0 ? width : width - line.length() - 1;
        if (rest.length() <= room) {
          line.append(line.length() == 0 ? "" : " ").append(rest);
          rest = "";
        } else if (line.length() > 0) {
          rows.add(line.toString());
          line.setLength(0);
        } else {
          int cut = rest.lastIndexOf(',', width - 1) + 1;
          if (cut <= 0) {
            cut = width;
          }
          rows.add(rest.substring(0, cut));
          rest = rest.substring(cut);
        }
      }
    }
    if (line.length() > 0) {
      rows.add(line.toString());
    }
  }
}

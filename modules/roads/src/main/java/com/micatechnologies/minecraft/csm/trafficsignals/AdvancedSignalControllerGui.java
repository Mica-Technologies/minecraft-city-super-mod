package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AdvancedPlanJson;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalCoordinationMode;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalCoordinationPlan;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPriorityPlan;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficTimeOfDaySchedule;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalFlashOverride;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPhaseMovement;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalOverlapType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPatternSelect;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPreempt;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalProgrammedOverlap;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalPreemptType;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalProgrammedPhase;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalProgrammedPhasePlan;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalRecallMode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.input.Keyboard;

/**
 * "CSM ASC-3" — a NEMA controller-style front-panel GUI for programming a traffic signal
 * controller's ADVANCED (ring-and-barrier) mode. Amber-on-black LCD with a rubber keypad and
 * status LEDs, navigated like a real cabinet controller. Edits are sent to the server via
 * {@link AdvancedSignalControllerConfigPacket}; the controller (client-synced) is read back for
 * display.
 *
 * <p>Screens: STATUS (program overview + ring diagram), TIMING (per-phase intervals), MAP
 * (phase&rarr;circuit/movement/recall), COORD (cycle/offset/splits), PREEMPT (preempt table).
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public class AdvancedSignalControllerGui extends GuiScreen {

  private enum Screen { STATUS, TIMING, MAP, COORD, PREEMPT, TSP, ACT, OVL, HELP }

  // Palette — controller front panel.
  private static final int COLOR_BODY = 0xFF23272B;
  private static final int COLOR_BODY_EDGE = 0xFF3B4046;
  private static final int COLOR_LCD_BG = 0xFF0A0F0A;
  private static final int COLOR_AMBER = 0xFFFFB000;
  private static final int COLOR_AMBER_DIM = 0xFF9A6A12;
  private static final int COLOR_AMBER_HEAD = 0xFFFFD27A;
  private static final int COLOR_SEL = 0xFF5A3A00;
  private static final int COLOR_LED_GREEN = 0xFF3CE03C;
  private static final int COLOR_LED_RED = 0xFFE03C3C;
  private static final int COLOR_LED_OFF = 0xFF333A33;

  // Keypad button ids.
  private static final int BTN_DIGIT_BASE = 200; // 200..209 -> 0..9
  private static final int BTN_DOT = 210;
  private static final int BTN_PLUS = 211;
  private static final int BTN_MINUS = 212;
  private static final int BTN_CLR = 213;
  private static final int BTN_ENT = 214;
  private static final int BTN_UP = 215;
  private static final int BTN_DOWN = 216;
  private static final int BTN_LEFT = 217;
  private static final int BTN_RIGHT = 218;
  // Screen-select tabs occupy BTN_SCREEN_BASE .. BTN_SCREEN_BASE + Screen.values().length - 1.
  // Reserve a generous block (220..239) so adding a screen never collides with the buttons below.
  private static final int BTN_SCREEN_BASE = 220;
  private static final int BTN_TEMPLATE = 240;
  private static final int BTN_BACK = 241;
  private static final int BTN_PE_ADD = 242;
  private static final int BTN_PE_REMOVE = 243;
  private static final int BTN_PE_PREV = 244;
  private static final int BTN_PE_NEXT = 245;
  private static final int BTN_PLAN_COPY = 246;
  private static final int BTN_PLAN_PASTE = 247;

  private static final String TEMPLATE_LABEL = "Load Std 8-Phase";

  /** How long the template button waits for the click that confirms it, in ticks. */
  private static final int CONFIRM_TICKS = 60;

  private static final int W = 384;
  private static final int H = 296;

  /**
   * Uniform render scale applied to the whole panel. The panel is laid out in a fixed
   * {@code W}&times;{@code H} design space, then drawn (and mouse-picked) at this scale so it fits
   * comfortably inside smaller GUI resolutions / higher GUI-scale settings instead of overflowing
   * the screen's right and bottom edges.
   */
  private static final float PANEL_SCALE = 0.8f;

  /**
   * Vertical offset (from the LCD top {@code lcdY}) at which a table's body rows begin. Leaves a
   * clear row for the screen title ({@code lcdY}) and the column-header row ({@code lcdY + 12}) so
   * the first phase row does not render on top of the headers.
   */
  private static final int TABLE_BODY_DY = 24;

  // By TrafficSignalPhaseMovement ordinal. PROT is the protected (bus/train/bike) lane.
  private static final String[] MOVEMENT_ABBR = {"THRU", "LEFT", "PLFT", "RGHT", "PED", "PROT"};
  /** The movements a preempt may trigger on, in cycle order: every movement but PED. */
  private static final TrafficSignalPhaseMovement[] PREEMPT_TRIGGER_MOVEMENTS =
      java.util.Arrays.stream(TrafficSignalPhaseMovement.values())
          .filter(m -> m != TrafficSignalPhaseMovement.PED)
          .toArray(TrafficSignalPhaseMovement[]::new);
  private static final String[] RECALL_ABBR = {"NONE", "MIN", "MAX", "PED", "SOFT"};
  // Combined ped-recall (bit 0) + rest-in-walk (bit 1) state labels for the MAP "PED" column.
  private static final String[] PED_OPT_LABELS = {"no", "PedR", "Walk", "P+W"};
  // Combined dual-entry (bit 0) + conditional-service (bit 1) labels for the MAP "OPT" column.
  private static final String[] PHASE_OPT_LABELS = {"-", "DE", "CS", "D+C"};
  // Flash-mode override labels for the MAP "FLSH" column (TrafficSignalFlashOverride ordinals).
  private static final String[] FLASH_LABELS = {"--", "YEL", "RED", "off"};
  // MAP screen columns, in visual (and arrow-key) order. Offsets are from the LCD's left edge and
  // are shared by the cells, the header row and the hover-help regions so they cannot drift apart.
  private static final String[] MAP_HEADERS =
      {"EN", "CKT", "MOVE", "RCL", "PED", "FYA", "OPT", "LOCK", "FLSH", "EXC"};
  private static final int[] MAP_COL_DX = {22, 56, 96, 140, 182, 214, 244, 274, 308, 338};
  private static final int[] MAP_COL_W = {30, 36, 40, 38, 28, 26, 26, 30, 30, 22};
  private static final String[] TIMING_HEADERS =
      {"MnG", "Pas", "MxG", "Yel", "Red", "Wlk", "PCl", "DGn"};
  private static final String[] TIMING_ACTIONS = {"ph.minGreen", "ph.passage", "ph.maxGreen",
      "ph.yellow", "ph.redClear", "ph.walk", "ph.pedClear", "ph.dlyGreen"};
  // ACT (actuation / volume-density) screen: Max 2, Bike Min Green, Added Initial, Max Initial,
  // Min Gap, Time-Before-Reduce, Time-To-Reduce.
  private static final String[] ACT_HEADERS =
      {"Mx2", "BkG", "AdI", "MxI", "Gap", "TB4", "TTR"};
  private static final String[] ACT_ACTIONS = {"ph.max2", "ph.bikeMinGreen", "ph.addedInitial",
      "ph.maxInitial", "ph.minGap", "ph.timeB4Reduce", "ph.timeToReduce"};

  // HELP screen copy. Paragraphs are word-wrapped to the LCD width at draw time; "" is a blank line
  // and a line ending in ":" (or the title) renders as a heading.
  private static final String[] HELP_PARAGRAPHS = {
      "CSM ASC-3 — Quick Help",
      "",
      "TABS:",
      // Named as the tab row shows them, since this is that row's legend; the hover help on each
      // tab spells the two abbreviated ones out.
      "STAT: live mode + ring/barrier view.  TIMING: per-phase intervals.  MAP: assign phases to "
          + "circuits & movements.  COORD: cycle/offset/splits.  PREMT: priority/rail preempts.  "
          + "ACT: volume-density timing.  OVL: right-turn & ped overlaps.",
      "",
      "BASIC SETUP:",
      "1. Link each approach's signal heads to a circuit with the Signal Link Tool (one circuit "
          + "per approach).",
      "2. On MAP, press 'Load Std 8-Phase' to auto-assign the standard NEMA phases from the head "
          + "facings, or set each phase's circuit and movement by hand.",
      "3. On TIMING, set min/max green, passage, yellow, red clear, walk and ped clear (seconds).",
      "4. Set a phase's RCL to MIN/MAX/PED to recall it every cycle, or SOFT to rest on it.",
      "",
      "EDITING VALUES:",
      "Click a field (or use the arrows) to select it, type a number and press ENTER to set it in "
          + "seconds. +/- nudge a value or cycle a list. Selecting another field, changing tab or closing "
          + "the panel also saves a typed value; CLR drops it.",
      "",
      "FYA LEFT TURNS:",
      "An FYA head is TWO linked blocks: the 3-section flashing-left lens (linked as the "
          + "flashing-left signal) and the 1-section green-arrow add-on (linked as the left signal) "
          + "mounted below it.",
      "To program: on MAP set the left phase's movement to PROT LEFT, assign its circuit, and set "
          + "the FYA column to the OPPOSING through phase (e.g. left 1 → P2). 0 = protected "
          + "only, no flash.",
      "It then shows: green arrow during the protected phase, solid yellow during clearance, "
          + "flashing yellow while the opposing through is green, and red otherwise.",
      "",
      "PEDESTRIANS:",
      "Rest-in-Walk holds WALK while the controller rests on a phase; it always runs a full "
          + "flashing-don't-walk clearance before the phase yields.",
      "",
      "DETECTION & CALLS (LOCK):",
      "Calls are presence-based by default: a phase calls only while a vehicle is actually in its "
          + "detector zone, so a car that clears on a permissive FYA flash (or drives off) drops "
          + "its call — like a stop-bar presence loop.",
      "Set a phase's LOCK column (MAP screen) to latch instead: a call registered while the phase "
          + "is not green is remembered until the phase is next served, even after the car leaves "
          + "the zone — like a pulse detector. Guarantees service once anything touched the zone, "
          + "at the cost of occasionally serving a lane the car already left.",
      "",
      "CONCURRENT PHASES (DUAL RING):",
      "Two compatible phases — one from each ring on the same barrier — run green together. So two "
          + "phases that are both called (e.g. the two opposing throughs 2 & 6, or the two lefts "
          + "1 & 5) are served at the same time automatically; no setting needed.",
      "To also bring up a companion phase that has NO call of its own (e.g. give 6 a green while 2 "
          + "holds the street, or 2 while 5 turns), set that phase's OPT column to DE (Dual Entry). "
          + "When one ring is serving and the other ring has no call, the idle ring companions with "
          + "its first active DE phase on that barrier. A real call always wins over dual entry.",
      "Note: DE serves the FIRST active DE phase in the ring, so flag only the phase you want as the "
          + "companion (e.g. DE on 6, not 5, to pair 6 with 2).",
      "",
      "COORDINATION (COORD):",
      "To sync with nearby signals, set Mode to COORDINATED, pick a cycle length and offset, enter "
          + "per-phase splits, and toggle COORD on the main-street phase(s) — usually the arterial "
          + "throughs 2 & 6. Coordinated phases rest in green and are served every cycle without "
          + "needing a call; every other phase is only called and served inside its split window "
          + "and is forced off when the window closes.",
      "The two rings time in PARALLEL and cross each barrier together, so the cycle is budgeted "
          + "barrier by barrier: each barrier's time is split among the phases on it in EACH ring. "
          + "With phases 2,4,5,6,8 on a 90s cycle: 5+6 = 2 = 55 on barrier A, and 8 = 4 = 35 on "
          + "barrier B. Barrier A + barrier B = the cycle. That makes all eight splits add up to "
          + "twice the cycle. That is parallelism, not overbooking.",
      "A ring with NO phase on a barrier just waits there, e.g. a T intersection with 1,2,4 / 6: "
          + "1 = 10, 2 = 45, 4 = 35, and 6 = 55 (= 1 + 2). Leave ring 2's missing barrier out: 6 "
          + "stays 55, not 90. When the two rings' totals on a barrier differ, the longer one wins "
          + "and the shorter ring's phases are stretched to fill it (the game log warns). If the "
          + "barriers don't add up to the cycle they are all scaled to fit, and a split of 0 means "
          + "an even share.",
      "A split is the whole slice a movement owns — its green AND the yellow and red clearance "
          + "that follow. Each phase therefore starts clearing early enough that its red finishes "
          + "as its split ends, so the next phase goes green exactly when its own split starts. "
          + "Budget min green (or walk + ped clear, whichever is longer) plus yellow plus red "
          + "clearance into every split; a split too short to hold its own phase makes the next "
          + "one start late every cycle, and the game log will say so.",
      "Recovering the offset: the coordinated phase is the slack. It will not give up green early "
          + "even to waiting traffic — it holds until its yield point — and a controller that has "
          + "been knocked off its offset (a preempt, a chunk reload, a mode change) dwells on the "
          + "coordinated green, running it past max green, until the cycle lines back up. "
          + "Correction only ever ADDS to the coordinated phase; no side street's split and no "
          + "pedestrian interval is ever cut short to catch up. While it recovers, the coordinated "
          + "green starts late and runs across the top of the cycle — that is the correction "
          + "working, not a fault.",
      "Dual entry never adds time: a DE companion comes up WITH the called phase and clears WITH "
          + "it when the barrier's work is done — demand waiting on the other barrier (including "
          + "the coordinated phases' standing calls) never strips it off early. The called "
          + "phase's split sets the green; the companion's own split is ignored while it rides "
          + "along (it only applies when that phase is served on its own call).",
      "",
      "TIP: hover any on-screen label for a one-line explanation.",
  };

  private final TileEntityTrafficSignalController controller;
  private final BlockPos blockPos;

  private Screen screen = Screen.STATUS;
  /** Which transit priority plan the TSP screen shows and edits (0-based). */
  private int editingPriority = 0;
  /** First visible line on the HELP screen (scroll offset). */
  private int helpScroll = 0;
  private final List<Cell> cells = new ArrayList<>();
  /** Hover-help regions, rebuilt each frame as the current screen is drawn. */
  private final List<Help> helps = new ArrayList<>();
  private int selected = 0;
  private String entry = "";
  private int selectedPreempt = 0;
  private int selectedOverlap = 0;

  /** Length of the list the current cells were built against; see {@link #updateScreen()}. */
  private int cellsBuiltForListSize = -1;

  /** Ticks left in which a second click loads the template; 0 when it was not clicked. */
  private int templateConfirmTicks = 0;

  private int left;
  private int top;
  private int lcdX;
  private int lcdY;
  private int lcdW;

  /**
   * Which coordination pattern the COORD screen is editing. Purely a view state — the running
   * pattern is chosen by the clock, and this only says which one the operator is looking at.
   */
  private int editingSlot = 0;

  public AdvancedSignalControllerGui(TileEntityTrafficSignalController controller) {
    this.controller = controller;
    this.blockPos = controller.getPos();
  }

  /** An editable LCD field: a position, a live value string, and adjust/commit hooks. */
  private static final class Cell {
    final int x;
    final int y;
    final int w;
    final Supplier<String> value;
    final IntConsumer adjust;        // +1 / -1; null if not adjustable
    final DoubleConsumer commitSeconds; // seconds entry; null if non-numeric

    Cell(int x, int y, int w, Supplier<String> value, IntConsumer adjust,
        DoubleConsumer commitSeconds) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.value = value;
      this.adjust = adjust;
      this.commitSeconds = commitSeconds;
    }
  }

  /** A hover-help region: design-space bounds plus the lines to show. First line is the title. */
  private static final class Help {
    final int x;
    final int y;
    final int w;
    final int h;
    final String[] lines;

    Help(int x, int y, int w, int h, String[] lines) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.lines = lines;
    }
  }

  private void addHelp(int x, int y, int w, int h, String... lines) {
    helps.add(new Help(x, y, w, h, lines));
  }

  /** Registers a help region over the on-screen bounds of the button with the given id. */
  private void addButtonHelp(int id, String... lines) {
    for (GuiButton b : buttonList) {
      if (b.id == id && b.visible) {
        addHelp(b.x, b.y, b.width, b.height, lines);
        return;
      }
    }
  }

  // region: lifecycle

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    left = (width - W) / 2;
    top = (height - H) / 2;
    lcdX = left + 12;
    lcdY = top + 34;
    lcdW = W - 24;
    templateConfirmTicks = 0;
    buildKeypad();
    rebuildCells();
  }

  @Override
  public void onGuiClosed() {
    // Flush a value the operator typed but didn't ENTER before closing (Close button or ESC), so
    // "type a number, click Close" saves it instead of silently discarding it.
    commitPendingEntry();
    Keyboard.enableRepeatEvents(false);
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }

  private TrafficSignalProgrammedPhasePlan plan() {
    TrafficSignalProgrammedPhasePlan p = controller.getProgrammedPhasePlan();
    return p != null ? p : TrafficSignalProgrammedPhasePlan.createDefault();
  }

  /** A line in the player's chat, for the plan clipboard buttons. */
  private void status(TextFormatting color, String text) {
    if (mc != null && mc.player != null) {
      mc.player.sendMessage(new TextComponentString(color + "[CSM] " + text));
    }
  }

  private void send(String action, int index, long value) {
    CsmRoads.NETWORK.sendToServer(
        new AdvancedSignalControllerConfigPacket(blockPos, action, index, value));
  }

  /** Sends an action against one coordination pattern rather than the controller as a whole. */
  private void sendForSlot(String action, int index, long value) {
    CsmRoads.NETWORK.sendToServer(
        new AdvancedSignalControllerConfigPacket(blockPos, action, index, value, editingSlot));
  }

  /** Sends an edit to the transit priority plan the TSP screen is showing. */
  private void sendPriority(String action, long value) {
    send(action, editingPriority, value);
  }

  // endregion

  // region: keypad

  private void buildKeypad() {
    buttonList.clear();
    // Screen-select row across the top of the keypad.
    int sx = left + 12;
    int sy = top + H - 94;
    String[] names =
        {"STAT", "TIMING", "MAP", "COORD", "PREMT", "TSP", "ACT", "OVL", "HELP"};
    // Size the tab row to the panel so all tabs fit regardless of count. At nine tabs each button
    // is 37px, which is narrower than "STATUS" (36px) sits comfortably in and narrower than
    // "PREEMPT" (42px) fits at all, so those two are abbreviated here; the hover help spells both
    // out in full. Screen order still matches the Screen enum — these are labels only.
    int tabW = (W - 24) / names.length;
    for (int i = 0; i < names.length; i++) {
      buttonList.add(new GuiButton(BTN_SCREEN_BASE + i, sx + i * tabW, sy, tabW - 3, 14, names[i]));
    }

    // Numeric keypad (left cluster).
    int kx = left + 12;
    int ky = top + H - 76;
    int kw = 24;
    int kh = 16;
    int gap = 2;
    String[][] pad = {{"7", "8", "9"}, {"4", "5", "6"}, {"1", "2", "3"}, {"0", ".", "CLR"}};
    for (int r = 0; r < pad.length; r++) {
      for (int c = 0; c < pad[r].length; c++) {
        String label = pad[r][c];
        int id;
        if (label.equals(".")) {
          id = BTN_DOT;
        } else if (label.equals("CLR")) {
          id = BTN_CLR;
        } else {
          id = BTN_DIGIT_BASE + Integer.parseInt(label);
        }
        buttonList.add(new GuiButton(id, kx + c * (kw + gap), ky + r * (kh + gap), kw, kh, label));
      }
    }

    // Adjust / nav cluster (middle).
    int ax = kx + 3 * (kw + gap) + 10;
    buttonList.add(new GuiButton(BTN_MINUS, ax, ky, kw, kh, "-"));
    buttonList.add(new GuiButton(BTN_UP, ax + (kw + gap), ky, kw, kh, "▲"));
    buttonList.add(new GuiButton(BTN_PLUS, ax + 2 * (kw + gap), ky, kw, kh, "+"));
    buttonList.add(new GuiButton(BTN_LEFT, ax, ky + (kh + gap), kw, kh, "◄"));
    buttonList.add(new GuiButton(BTN_DOWN, ax + (kw + gap), ky + (kh + gap), kw, kh, "▼"));
    buttonList.add(new GuiButton(BTN_RIGHT, ax + 2 * (kw + gap), ky + (kh + gap), kw, kh, "►"));
    buttonList.add(new GuiButton(BTN_ENT, ax, ky + 2 * (kh + gap), kw * 3 + gap * 2, kh, "ENTER"));

    // Right cluster: template, preempt ops, close.
    int rx = ax + 3 * (kw + gap) + 12;
    buttonList.add(new GuiButton(BTN_TEMPLATE, rx, ky, 96, kh, TEMPLATE_LABEL));
    buttonList.add(new GuiButton(BTN_PE_ADD, rx, ky + (kh + gap), 46, kh, "P+"));
    buttonList.add(new GuiButton(BTN_PE_REMOVE, rx + 50, ky + (kh + gap), 46, kh, "P-"));
    buttonList.add(new GuiButton(BTN_PE_PREV, rx, ky + 2 * (kh + gap), 46, kh, "Prev"));
    buttonList.add(new GuiButton(BTN_PE_NEXT, rx + 50, ky + 2 * (kh + gap), 46, kh, "Next"));
    // Whole-plan JSON through the clipboard (SPATT's csm-asc3-plan format), so a plan moves in
    // and out on a server too.
    int jx = rx + 100;
    buttonList.add(new GuiButton(BTN_PLAN_COPY, jx, ky, 80, kh, "Copy Plan"));
    buttonList.add(new GuiButton(BTN_PLAN_PASTE, jx, ky + (kh + gap), 80, kh, "Paste Plan"));
    buttonList.add(new GuiButton(BTN_BACK, left + W - 52, top + 6, 46, 14, "Back"));
  }

  // endregion

  // region: cells

  private void rebuildCells() {
    cells.clear();
    selected = 0;
    entry = "";
    switch (screen) {
      case TIMING:
        buildTimingCells();
        break;
      case MAP:
        buildMapCells();
        break;
      case COORD:
        buildCoordCells();
        break;
      case PREEMPT:
        buildPreemptCells();
        break;
      case TSP:
        buildPriorityCells(lcdY + 2);
        break;
      case ACT:
        buildActCells();
        break;
      case OVL:
        buildOverlapCells();
        break;
      case HELP:
        helpScroll = 0; // no editable cells; the arrow/plus-minus keys scroll instead
        break;
      case STATUS:
      default:
        break;
    }
    cellsBuiltForListSize = screenListSize();
    boolean listScreen = screen == Screen.PREEMPT || screen == Screen.OVL;
    for (GuiButton b : buttonList) {
      if (b.id >= BTN_PE_ADD && b.id <= BTN_PE_NEXT) {
        b.visible = listScreen;
      }
    }
  }

  /** Starts (or with 0 ends) the wait for the second click on the template button. */
  private void setTemplateConfirm(int ticks) {
    templateConfirmTicks = ticks;
    for (GuiButton b : buttonList) {
      if (b.id == BTN_TEMPLATE) {
        b.displayString = ticks > 0 ? "Click to confirm" : TEMPLATE_LABEL;
      }
    }
  }

  /**
   * Number of entries backing the current screen, or -1 for screens that are not list-driven.
   *
   * @see #updateScreen()
   */
  private int screenListSize() {
    if (screen == Screen.PREEMPT) {
      return plan().getPreempts().size();
    }
    if (screen == Screen.OVL) {
      return plan().getVehicleOverlaps().size();
    }
    return -1;
  }

  /**
   * Rebuilds the cells when the list behind PREEMPT or OVL changes length.
   *
   * <p>Adding or removing an entry round-trips through the server, so the plan the client holds
   * when the button is released is still the old one. Rebuilding at the call site would therefore
   * build against a list that has not grown yet — and when the list was empty, {@code
   * buildPreemptCells} and {@code buildOverlapCells} return early, leaving the screen showing its
   * labels with no editable cells at all until a page change forced another rebuild. Watching the
   * length instead picks the change up on the tick the sync actually lands.
   */
  @Override
  public void updateScreen() {
    super.updateScreen();
    if (screenListSize() != cellsBuiltForListSize) {
      rebuildCells();
    }
    if (templateConfirmTicks > 0) {
      setTemplateConfirm(templateConfirmTicks - 1);
    }
  }

  private void buildTimingCells() {
    int rowH = 11;
    int colW = (lcdW - 24) / TIMING_HEADERS.length;
    int y0 = lcdY + TABLE_BODY_DY;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      int y = y0 + (pn - 1) * rowH;
      for (int ci = 0; ci < TIMING_ACTIONS.length; ci++) {
        final int fieldIdx = ci;
        final String action = TIMING_ACTIONS[ci];
        int x = lcdX + 24 + ci * colW;
        cells.add(new Cell(x, y, colW - 2,
            () -> secs(timingValue(plan().getPhase(n), fieldIdx)),
            dir -> send(action, n, timingValue(plan().getPhase(n), fieldIdx) + dir * 10L),
            sec -> send(action, n, Math.round(sec * 20))));
      }
    }
  }

  private void buildActCells() {
    int rowH = 11;
    int colW = (lcdW - 24) / ACT_HEADERS.length;
    int y0 = lcdY + TABLE_BODY_DY;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      int y = y0 + (pn - 1) * rowH;
      for (int ci = 0; ci < ACT_ACTIONS.length; ci++) {
        final int fieldIdx = ci;
        final String action = ACT_ACTIONS[ci];
        int x = lcdX + 24 + ci * colW;
        cells.add(new Cell(x, y, colW - 2,
            () -> secs(actValue(plan().getPhase(n), fieldIdx)),
            dir -> send(action, n, actValue(plan().getPhase(n), fieldIdx) + dir * 10L),
            sec -> send(action, n, Math.round(sec * 20))));
      }
    }
  }

  private long actValue(TrafficSignalProgrammedPhase p, int fieldIdx) {
    if (p == null) {
      return 0;
    }
    switch (fieldIdx) {
      case 0: return p.getMax2();
      case 1: return p.getBikeMinGreen();
      case 2: return p.getAddedInitial();
      case 3: return p.getMaxInitial();
      case 4: return p.getMinGap();
      case 5: return p.getTimeBeforeReduce();
      case 6: return p.getTimeToReduce();
      default: return 0;
    }
  }

  private void buildMapCells() {
    int rowH = 11;
    int y0 = lcdY + TABLE_BODY_DY;
    int circuitCount = controller.getSignalCircuitCount();
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      int y = y0 + (pn - 1) * rowH;
      // Columns are added in MAP_HEADERS order so the arrow keys walk the row left to right.
      // EN
      cells.add(new Cell(lcdX + MAP_COL_DX[0], y, MAP_COL_W[0],
          () -> plan().getPhase(n).isEnabled() ? "On" : "off",
          dir -> send("ph.enabled", n, plan().getPhase(n).isEnabled() ? 0 : 1), null));
      // Circuit
      cells.add(new Cell(lcdX + MAP_COL_DX[1], y, MAP_COL_W[1],
          () -> circuitLabel(plan().getPhase(n).getCircuitIndex()),
          dir -> send("ph.circuit", n,
              stepCircuit(plan().getPhase(n).getCircuitIndex(), dir, circuitCount)), null));
      // Movement
      cells.add(new Cell(lcdX + MAP_COL_DX[2], y, MAP_COL_W[2],
          () -> MOVEMENT_ABBR[plan().getPhase(n).getMovement().ordinal()],
          dir -> send("ph.movement", n,
              cyc(plan().getPhase(n).getMovement().ordinal(), dir,
                  TrafficSignalPhaseMovement.values().length)), null));
      // Recall
      cells.add(new Cell(lcdX + MAP_COL_DX[3], y, MAP_COL_W[3],
          () -> RECALL_ABBR[plan().getPhase(n).getRecallMode().ordinal()],
          dir -> send("ph.recall", n,
              cyc(plan().getPhase(n).getRecallMode().ordinal(), dir,
                  TrafficSignalRecallMode.values().length)), null));
      // Ped options: combined ped recall + rest-in-walk as a 4-state cycle.
      cells.add(new Cell(lcdX + MAP_COL_DX[4], y, MAP_COL_W[4],
          () -> PED_OPT_LABELS[pedOptState(plan().getPhase(n))],
          dir -> {
            int st = (pedOptState(plan().getPhase(n)) + (dir >= 0 ? 1 : 3)) & 3;
            send("ph.pedOpts", n, st);
          }, null));
      // FYA permissive phase (opposing through; 0 = protected-only)
      cells.add(new Cell(lcdX + MAP_COL_DX[5], y, MAP_COL_W[5],
          () -> {
            int pp = plan().getPhase(n).getPermissivePhase();
            return pp <= 0 ? "--" : ("P" + pp);
          },
          dir -> {
            int max = TrafficSignalProgrammedPhasePlan.PHASE_COUNT;
            int pp = plan().getPhase(n).getPermissivePhase() + dir;
            if (pp < 0) {
              pp = max;
            }
            if (pp > max) {
              pp = 0;
            }
            send("ph.permPhase", n, pp);
          }, null));
      // Phase options: combined dual entry + conditional service as a 4-state cycle.
      cells.add(new Cell(lcdX + MAP_COL_DX[6], y, MAP_COL_W[6],
          () -> PHASE_OPT_LABELS[phaseOptState(plan().getPhase(n))],
          dir -> {
            int st = (phaseOptState(plan().getPhase(n)) + (dir >= 0 ? 1 : 3)) & 3;
            send("ph.phaseOpts", n, st);
          }, null));
      // Locking detector memory (ASC/3 vehicle call memory): latch calls until served.
      cells.add(new Cell(lcdX + MAP_COL_DX[7], y, MAP_COL_W[7],
          () -> plan().getPhase(n).isLockCall() ? "Lock" : "-",
          dir -> send("ph.lockCall", n, plan().getPhase(n).isLockCall() ? 0 : 1), null));
      // Flash override: what this phase's movement does in flash mode. A pedestrian phase has no
      // vehicle movement of its own and ped heads are dark in flash, so the column is inert there
      // (checked live, so it tracks MOVE edits without a cell rebuild).
      cells.add(new Cell(lcdX + MAP_COL_DX[8], y, MAP_COL_W[8],
          () -> isFlashProgrammable(plan().getPhase(n))
              ? FLASH_LABELS[plan().getPhase(n).getFlashOverride().ordinal()] : "n/a",
          dir -> {
            if (!isFlashProgrammable(plan().getPhase(n))) {
              return;
            }
            send("ph.flash", n, cyc(plan().getPhase(n).getFlashOverride().ordinal(), dir,
                TrafficSignalFlashOverride.values().length));
          }, null));
      // Exclusion: a phase this one must never time beside, though the rings would allow it.
      cells.add(new Cell(lcdX + MAP_COL_DX[9], y, MAP_COL_W[9],
          () -> exclusionLabel(n),
          dir -> {
            int max = TrafficSignalProgrammedPhasePlan.PHASE_COUNT;
            int x = firstExclusion(n) + dir;
            if (x == n) {
              x += dir;
            }
            if (x < 0) {
              x = max;
            }
            if (x > max) {
              x = 0;
            }
            if (x == n) {
              x = 0;
            }
            send("ph.exclusion", n, x);
          }, null));
    }
  }

  /** The first phase {@code n} is barred from timing beside (either way round), or 0. */
  private int firstExclusion(int n) {
    for (int m = 1; m <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; m++) {
      if (plan().excludes(n, m)) {
        return m;
      }
    }
    return 0;
  }

  /** MAP "EXC" label: "--", "x5", or "x5+" when the NBT lists more than one. */
  private String exclusionLabel(int n) {
    int count = 0;
    for (int m = 1; m <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; m++) {
      if (plan().excludes(n, m)) {
        count++;
      }
    }
    int first = firstExclusion(n);
    return first == 0 ? "--" : ("x" + first + (count > 1 ? "+" : ""));
  }

  /** @return whether the phase drives vehicle heads, i.e. whether FLSH means anything for it. */
  private static boolean isFlashProgrammable(TrafficSignalProgrammedPhase phase) {
    return phase != null && phase.getMovement() != TrafficSignalPhaseMovement.PED;
  }

  private void buildCoordCells() {
    // The pattern selector sits on the header line rather than a row of its own: the phase table
    // below already reaches within a few pixels of the bottom of the LCD, so there is no vertical
    // room to add one without pushing the splits off the screen.
    cells.add(new Cell(lcdX + 112, lcdY, 34,
        () -> plan().isTimeOfDayPatterns() ? "TOD" : "SINGLE",
        dir -> send("co.todEnabled", 0, plan().isTimeOfDayPatterns() ? 0L : 1L), null));
    cells.add(new Cell(lcdX + 150, lcdY, 64,
        this::editingSlotLabel,
        dir -> editingSlot = cyc(editingSlot, dir, TrafficTimeOfDaySchedule.SLOT_COUNT), null));
    cells.add(new Cell(lcdX + 218, lcdY, 46,
        () -> plan().isTimeOfDayPatterns()
            ? "@" + TrafficTimeOfDaySchedule.formatHour(
                plan().getCoordinationSchedule().getStartHour(editingSlot))
            : "-",
        dir -> send("co.todStart", editingSlot,
            plan().getCoordinationSchedule().getStartHour(editingSlot) + dir), null));

    // Pattern select, in the free space to the right of mode and cycle: a pattern held by hand,
    // and the pattern a linked switch selects. Neither restarts the controller.
    cells.add(new Cell(lcdX + 204, lcdY + 14, 60,
        () -> patternLabel(plan().getManualPatternSlot(), "CLOCK"),
        dir -> send("co.manualSlot", 0, cyc(plan().getManualPatternSlot() + 1, dir,
            TrafficTimeOfDaySchedule.SLOT_COUNT + 1) - 1L), null));
    cells.add(new Cell(lcdX + 124, lcdY + 38, 32,
        () -> plan().isPatternChangeAtBarrier() ? "@BAR" : "@CYC",
        dir -> send("co.changeAtBarrier", 0, plan().isPatternChangeAtBarrier() ? 0L : 1L),
        null));
    cells.add(new Cell(lcdX + 204, lcdY + 26, 60,
        () -> patternLabel(plan().getSwitchPatternSlot(), "IGNORE")
            + (controller.getPatternSwitches().isEmpty() ? ""
                : controller.isPatternSwitchOn() ? " ON" : " off"),
        dir -> send("co.switchSlot", 0, cyc(plan().getSwitchPatternSlot() + 1, dir,
            TrafficTimeOfDaySchedule.SLOT_COUNT + 1) - 1L), null));

    int y = lcdY + 14;
    cells.add(new Cell(lcdX + 70, y, 80,
        () -> coord().getMode().getName(),
        dir -> sendForSlot("co.mode", 0,
            cyc(coord().getMode().ordinal(), dir,
                TrafficSignalCoordinationMode.values().length)), null));
    y += 12;
    cells.add(new Cell(lcdX + 70, y, 50,
        () -> secs(coord().getCycleLength()),
        dir -> sendForSlot("co.cycle", 0, coord().getCycleLength() + dir * 20L),
        sec -> sendForSlot("co.cycle", 0, Math.round(sec * 20))));
    y += 12;
    cells.add(new Cell(lcdX + 70, y, 50,
        () -> secs(coord().getOffset()),
        dir -> sendForSlot("co.offset", 0, coord().getOffset() + dir * 20L),
        sec -> sendForSlot("co.offset", 0, Math.round(sec * 20))));
    y += 24;
    int rowH = 11;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      int ry = y + (pn - 1) * rowH;
      cells.add(new Cell(lcdX + 70, ry, 36,
          () -> secs(coord().getSplit(n)),
          dir -> sendForSlot("co.split", n, coord().getSplit(n) + dir * 20L),
          sec -> sendForSlot("co.split", n, Math.round(sec * 20))));
      cells.add(new Cell(lcdX + 110, ry, 36,
          () -> coord().isCoordinatedPhase(n) ? "COORD" : "-",
          dir -> sendForSlot("co.coordToggle", 0, n), null));
      cells.add(new Cell(lcdX + 150, ry, 30,
          () -> coord().isPhaseOmitted(n) ? "OMIT" : "-",
          dir -> sendForSlot("co.omitToggle", 0, n), null));
      cells.add(new Cell(lcdX + 184, ry, 26,
          () -> coord().isMax2Phase(n) ? "MX2" : "-",
          dir -> sendForSlot("co.max2Toggle", 0, n), null));
      // "-" keeps the phase's own recall; the rest are the PHASE screen's recall modes
      cells.add(new Cell(lcdX + 214, ry, 50,
          () -> coord().getRecallOverride(n) == null ? "-"
              : RECALL_ABBR[coord().getRecallOverride(n).ordinal()],
          dir -> sendForSlot("co.recall", n,
              cyc((coord().getRecallOverride(n) == null ? -1
                  : coord().getRecallOverride(n).ordinal()) + 1, dir,
                  TrafficSignalRecallMode.values().length + 1) - 1L), null));
    }
  }

  /** The coordination pattern the COORD screen is currently editing. */
  private TrafficSignalCoordinationPlan coord() {
    // All four patterns are always there to edit: with the time-of-day table off, a manual hold
    // or a pattern select switch can still call for any of them.
    return plan().getCoordination(editingSlot);
  }

  /** "P1".."P4" for a pattern slot, or {@code none} for {@link TrafficSignalPatternSelect#NONE}. */
  private static String patternLabel(int slot, String none) {
    return slot == TrafficSignalPatternSelect.NONE ? none : "P" + (slot + 1);
  }

  /**
   * The pattern selector's label: the slot name, marked when it is the one the clock has
   * selected, so an operator can see at a glance whether they are editing the running pattern or
   * a different one.
   */
  private String editingSlotLabel() {
    // With the clock table on the patterns go by their times of day; without it they are only
    // numbers, which is also what the pattern select cells call them.
    String name = plan().isTimeOfDayPatterns()
        ? (editingSlot + 1) + ":" + TrafficTimeOfDaySchedule.SLOT_NAMES[editingSlot]
        : "PATTERN " + (editingSlot + 1);
    return editingSlot == activeSlot() ? name + "*" : name;
  }

  /**
   * Which pattern is in force: the one the controller reports running, or, until it has ticked in
   * ADVANCED, the one that is wanted (a switch's, the manual one, or the clock's).
   */
  private int activeSlot() {
    int running = controller.getRunningPatternSlot();
    if (running >= 0) {
      return running;
    }
    if (mc == null || mc.world == null) {
      return -1;
    }
    return plan().getWantedCoordinationSlot(mc.world, controller.isPatternSwitchOn());
  }

  /**
   * Resolves preempt {@code i} from the plan as it stands right now, or {@code null} if the list
   * no longer reaches that far.
   *
   * <p>Cells must go through this rather than closing over the list returned by
   * {@code plan().getPreempts()}. Editing a preempt round-trips to the server, which sends the
   * whole plan back, and the client deserializes a brand-new plan object out of the NBT — so a
   * captured list belongs to the plan that existed when the screen was built and is orphaned the
   * moment the first edit lands. That is what made the PREEMPT and OVL screens appear frozen until
   * a page change forced a rebuild, while screens like TIMING, whose cells call {@code plan()}
   * inside the lambda, updated immediately.
   */
  private TrafficSignalPreempt preempt(int i) {
    List<TrafficSignalPreempt> list = plan().getPreempts();
    return (i >= 0 && i < list.size()) ? list.get(i) : null;
  }

  /** Reads a display string off a live preempt, or "--" if it has gone away. */
  private String preemptText(int i, Function<TrafficSignalPreempt, String> read) {
    TrafficSignalPreempt p = preempt(i);
    return p == null ? "--" : read.apply(p);
  }

  /** Runs an edit against a live preempt, skipping it if the preempt has gone away. */
  private void preemptEdit(int i, Consumer<TrafficSignalPreempt> edit) {
    TrafficSignalPreempt p = preempt(i);
    if (p != null) {
      edit.accept(p);
    }
  }

  private void buildPreemptCells() {
    List<TrafficSignalPreempt> preempts = plan().getPreempts();
    if (preempts.isEmpty()) {
      return;
    }
    if (selectedPreempt >= preempts.size()) {
      selectedPreempt = preempts.size() - 1;
    }
    final int pi = selectedPreempt;
    int circuitCount = controller.getSignalCircuitCount();
    int y = lcdY + 26;
    cells.add(new Cell(lcdX + 80, y, 40,
        () -> preemptText(pi, p -> p.isEnabled() ? "On" : "off"),
        dir -> preemptEdit(pi, p -> send("pe.enabled", pi, p.isEnabled() ? 0 : 1)), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 110,
        () -> preemptText(pi, p -> p.getType().getName()),
        dir -> preemptEdit(pi, p -> send("pe.type", pi,
            cyc(p.getType().ordinal(), dir,
                TrafficSignalPreemptType.values().length))), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 50,
        () -> preemptText(pi, p -> circuitLabel(p.getTriggerCircuitIndex())),
        dir -> preemptEdit(pi, p -> send("pe.trigCircuit", pi,
            stepCircuit(p.getTriggerCircuitIndex(), dir, circuitCount))), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 60,
        () -> preemptText(pi, p -> p.isTriggerOnDetectors() ? "DET"
            : MOVEMENT_ABBR[p.getTriggerMovement().ordinal()]),
        // PED is excluded: a preempt cannot trigger on the pedestrian movement (a latched button
        // request would never drop, so the dwell could never exit). The cycle is every other
        // movement, then DET, the trigger circuit's preempt detectors.
        dir -> preemptEdit(pi, p -> {
          TrafficSignalPhaseMovement[] options = PREEMPT_TRIGGER_MOVEMENTS;
          int detectors = options.length;
          int current = detectors;
          if (!p.isTriggerOnDetectors()) {
            for (int i = 0; i < options.length; i++) {
              if (options[i] == p.getTriggerMovement()) {
                current = i;
              }
            }
          }
          int next = cyc(current, dir, detectors + 1);
          if (next == detectors) {
            send("pe.trigDetectors", pi, 1);
          } else {
            send("pe.trigMovement", pi, options[next].ordinal());
          }
        }), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 50,
        () -> preemptText(pi, p -> secs(p.getMinDwell())),
        dir -> preemptEdit(pi, p -> send("pe.minDwell", pi, p.getMinDwell() + dir * 20L)),
        sec -> send("pe.minDwell", pi, Math.round(sec * 20))));
    // On the same row: whether FYA lefts may keep flashing beside the phases this preempt serves.
    cells.add(new Cell(lcdX + 220, y, 40,
        () -> preemptText(pi, p -> p.isPermissiveLefts() ? "FYA" : "Red"),
        dir -> preemptEdit(pi, p -> send("pe.permLefts", pi, p.isPermissiveLefts() ? 0 : 1)),
        null));
    // Phase-set toggle rows: TRACK / DWELL / EXIT.
    y += 16;
    addPhaseToggleRow(pi, y, "pe.trackToggle", p -> contains(p.getTrackClearPhases()));
    y += 12;
    addPhaseToggleRow(pi, y, "pe.dwellToggle", p -> contains(p.getDwellPhases()));
    y += 12;
    addPhaseToggleRow(pi, y, "pe.exitToggle", p -> contains(p.getExitPhases()));
    // Blankout signs: circuits, not phases — the preempt-driven legends (No-U-Turn / Train) on
    // these circuits illuminate for the whole sequence.
    y += 12;
    for (int ci = 0; ci < circuitCount; ci++) {
      final int c = ci;
      cells.add(new Cell(lcdX + 70 + ci * 22, y, 18,
          () -> preemptText(pi, p -> p.lightsSignsOnCircuit(c) ? ("[" + (c + 1) + "]")
              : (" " + (c + 1) + " ")),
          dir -> send("pe.signToggle", pi, c), null));
    }
  }

  private interface PhaseSet {
    boolean[] of(TrafficSignalPreempt preempt);
  }

  private void addPhaseToggleRow(int pi, int y, String action, PhaseSet set) {
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      cells.add(new Cell(lcdX + 70 + (pn - 1) * 22, y, 18,
          () -> preemptText(pi, p -> set.of(p)[n] ? ("[" + n + "]") : (" " + n + " ")),
          dir -> send(action, pi, n), null));
    }
  }

  private static boolean[] contains(int[] arr) {
    boolean[] out = new boolean[TrafficSignalProgrammedPhasePlan.PHASE_COUNT + 1];
    for (int v : arr) {
      if (v >= 0 && v < out.length) {
        out[v] = true;
      }
    }
    return out;
  }

  /**
   * Resolves overlap {@code i} from the plan as it stands right now, or {@code null} if the list
   * no longer reaches that far. See {@link #preempt(int)} for why cells must not capture the list.
   */
  private TrafficSignalProgrammedOverlap overlap(int i) {
    List<TrafficSignalProgrammedOverlap> list = plan().getVehicleOverlaps();
    return (i >= 0 && i < list.size()) ? list.get(i) : null;
  }

  /** Reads a display string off a live overlap, or "--" if it has gone away. */
  private String overlapText(int i, Function<TrafficSignalProgrammedOverlap, String> read) {
    TrafficSignalProgrammedOverlap o = overlap(i);
    return o == null ? "--" : read.apply(o);
  }

  /** Runs an edit against a live overlap, skipping it if the overlap has gone away. */
  private void overlapEdit(int i, Consumer<TrafficSignalProgrammedOverlap> edit) {
    TrafficSignalProgrammedOverlap o = overlap(i);
    if (o != null) {
      edit.accept(o);
    }
  }

  private void buildOverlapCells() {
    List<TrafficSignalProgrammedOverlap> ovs = plan().getVehicleOverlaps();
    if (ovs.isEmpty()) {
      return;
    }
    if (selectedOverlap >= ovs.size()) {
      selectedOverlap = ovs.size() - 1;
    }
    final int oi = selectedOverlap;
    int circuitCount = controller.getSignalCircuitCount();
    int y = lcdY + 26;
    cells.add(new Cell(lcdX + 80, y, 40,
        () -> overlapText(oi, o -> o.isEnabled() ? "On" : "off"),
        dir -> overlapEdit(oi, o -> send("ov.enabled", oi, o.isEnabled() ? 0 : 1)), null));
    for (int ps = 0; ps < TrafficTimeOfDaySchedule.SLOT_COUNT; ps++) {
      final int slot = ps;
      cells.add(new Cell(lcdX + 176 + ps * 22, y, 18,
          () -> overlapText(oi, o -> !o.isPatternSwitchable() ? " - "
              : o.isOffInPattern(slot) ? ("[" + (slot + 1) + "]") : (" " + (slot + 1) + " ")),
          dir -> overlapEdit(oi, o -> {
            if (o.isPatternSwitchable()) {
              send("ov.patternToggle", oi, slot);
            }
          }), null));
    }
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 60,
        () -> overlapText(oi, o -> o.getType().getName()),
        dir -> overlapEdit(oi, o -> send("ov.type", oi,
            cyc(o.getType().ordinal(), dir,
                TrafficSignalOverlapType.values().length))), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 50,
        () -> overlapText(oi, o -> circuitLabel(o.getOutputCircuitIndex())),
        dir -> overlapEdit(oi, o -> send("ov.outCircuit", oi,
            stepCircuit(o.getOutputCircuitIndex(), dir, circuitCount))), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 60,
        () -> overlapText(oi, o -> MOVEMENT_ABBR[o.getOutputMovement().ordinal()]),
        dir -> overlapEdit(oi, o -> send("ov.outMovement", oi,
            cyc(o.getOutputMovement().ordinal(), dir,
                TrafficSignalPhaseMovement.values().length))), null));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 50,
        () -> overlapText(oi, o -> secs(o.getTrailGreen())),
        dir -> overlapEdit(oi, o -> send("ov.trailGreen", oi, o.getTrailGreen() + dir * 10L)),
        sec -> send("ov.trailGreen", oi, Math.round(sec * 20))));
    y += 12;
    cells.add(new Cell(lcdX + 80, y, 50,
        () -> overlapText(oi, o -> secs(o.getLeadGreen())),
        dir -> overlapEdit(oi, o -> send("ov.leadGreen", oi, o.getLeadGreen() + dir * 10L)),
        sec -> send("ov.leadGreen", oi, Math.round(sec * 20))));
    y += 12;
    // Detector-to-phase assignment: output-zone detection calls this phase (0 = no call).
    cells.add(new Cell(lcdX + 80, y, 50,
        () -> overlapText(oi, o -> o.getCallPhase() <= 0 ? "--" : ("P" + o.getCallPhase())),
        dir -> overlapEdit(oi, o -> {
          int max = TrafficSignalProgrammedPhasePlan.PHASE_COUNT;
          int cp = o.getCallPhase() + dir;
          if (cp < 0) {
            cp = max;
          }
          if (cp > max) {
            cp = 0;
          }
          send("ov.callPhase", oi, cp);
        }), null));
    y += 14;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      cells.add(new Cell(lcdX + 70 + (pn - 1) * 22, y, 18,
          () -> overlapText(oi,
              o -> contains(o.getIncludedPhases())[n] ? ("[" + n + "]") : (" " + n + " ")),
          dir -> send("ov.includedToggle", oi, n), null));
    }
    y += 14;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      cells.add(new Cell(lcdX + 70 + (pn - 1) * 22, y, 18,
          () -> overlapText(oi,
              o -> contains(o.getPermissivePhases())[n] ? ("[" + n + "]") : (" " + n + " ")),
          dir -> send("ov.permToggle", oi, n), null));
    }
    y += 14;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      final int n = pn;
      cells.add(new Cell(lcdX + 70 + (pn - 1) * 22, y, 18,
          () -> overlapText(oi,
              o -> contains(o.getModifierPhases())[n] ? ("[" + n + "]") : (" " + n + " ")),
          dir -> send("ov.modifierToggle", oi, n), null));
    }
  }

  /** Combined ped-recall (bit 0) + rest-in-walk (bit 1) state for the MAP "PED" column. */
  private static int pedOptState(TrafficSignalProgrammedPhase p) {
    return (p.isPedRecall() ? 1 : 0) | (p.isRestInWalk() ? 2 : 0);
  }

  /** Combined dual-entry (bit 0) + conditional-service (bit 1) state for the MAP "OPT" column. */
  private static int phaseOptState(TrafficSignalProgrammedPhase p) {
    return (p.isDualEntry() ? 1 : 0) | (p.isConditionalService() ? 2 : 0);
  }

  /** A circuit the way every screen names it: "C1" for index 0, "--" for none. */
  private static String circuitLabel(int circuitIndex) {
    return circuitIndex < 0 ? "--" : ("C" + (circuitIndex + 1));
  }

  /** The next circuit index in a cell's cycle: none (-1), then each circuit, then none again. */
  private static int stepCircuit(int circuitIndex, int dir, int circuitCount) {
    int next = circuitIndex + dir;
    if (next < -1) {
      return circuitCount - 1;
    }
    return next >= circuitCount ? -1 : next;
  }

  private static int cyc(int ordinal, int dir, int len) {
    return (ordinal + dir + len) % len;
  }

  private long timingValue(TrafficSignalProgrammedPhase p, int fieldIdx) {
    if (p == null) {
      return 0;
    }
    switch (fieldIdx) {
      case 0: return p.getMinGreen();
      case 1: return p.getPassage();
      case 2: return p.getMaxGreen();
      case 3: return p.getYellow();
      case 4: return p.getRedClear();
      case 5: return p.getWalk();
      case 6: return p.getPedClear();
      case 7: return p.getDelayedGreen();
      default: return 0;
    }
  }

  private static String secs(long ticks) {
    return SignalTimeFormat.ticksToSeconds(ticks);
  }

  // endregion

  // region: input

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    int id = button.id;
    if (id != BTN_TEMPLATE) {
      setTemplateConfirm(0);
    }
    if (id >= BTN_DIGIT_BASE && id <= BTN_DIGIT_BASE + 9) {
      typeChar((char) ('0' + (id - BTN_DIGIT_BASE)));
    } else if (id == BTN_DOT) {
      typeChar('.');
    } else if (id == BTN_CLR) {
      entry = "";
    } else if (id == BTN_ENT) {
      commitOrCycle();
    } else if (id == BTN_PLUS) {
      if (screen == Screen.HELP) {
        helpScroll += 3;
      } else {
        adjustSelected(1);
      }
    } else if (id == BTN_MINUS) {
      if (screen == Screen.HELP) {
        helpScroll -= 3;
      } else {
        adjustSelected(-1);
      }
    } else if (id == BTN_UP || id == BTN_LEFT) {
      if (screen == Screen.HELP) {
        helpScroll--;
      } else {
        moveSelection(-1);
      }
    } else if (id == BTN_DOWN || id == BTN_RIGHT) {
      if (screen == Screen.HELP) {
        helpScroll++;
      } else {
        moveSelection(1);
      }
    } else if (id >= BTN_SCREEN_BASE && id < BTN_SCREEN_BASE + Screen.values().length) {
      commitPendingEntry();
      screen = Screen.values()[id - BTN_SCREEN_BASE];
      rebuildCells();
    } else if (id == BTN_TEMPLATE) {
      // The template replaces the whole plan, so over an existing one it takes a second click.
      if (controller.getProgrammedPhasePlan() != null && templateConfirmTicks == 0) {
        setTemplateConfirm(CONFIRM_TICKS);
      } else {
        setTemplateConfirm(0);
        entry = "";
        send("loadTemplate", 0, 0);
      }
    } else if (id == BTN_PLAN_COPY) {
      setClipboardString(AdvancedPlanJson.export(plan(), controller.getCircuits(),
          controller.getRedAmberTime(), controller.getGreenFlashTime(), null));
      status(TextFormatting.GREEN, "Plan JSON copied to the clipboard.");
    } else if (id == BTN_PLAN_PASTE) {
      String text = getClipboardString();
      if (text == null || text.trim().isEmpty()) {
        status(TextFormatting.RED, "The clipboard is empty: copy a plan JSON first.");
      } else {
        byte[] compressed = AdvancedSignalControllerPlanImportPacket.compress(text);
        if (compressed == null) {
          status(TextFormatting.RED, "That plan is too large to send in one piece.");
        } else {
          // A half-typed value belongs to the plan being replaced.
          entry = "";
          CsmRoads.NETWORK.sendToServer(
              new AdvancedSignalControllerPlanImportPacket(blockPos, compressed));
        }
      }
    } else if (id == BTN_PE_ADD) {
      // The P+/P-/Prev/Next cluster edits overlaps on the OVL screen, preempts on PREEMPT; no
      // other screen shows it.
      commitPendingEntry();
      send(screen == Screen.OVL ? "ov.add" : "pe.add", 0, 0);
    } else if (id == BTN_PE_REMOVE) {
      entry = "";
      if (screen == Screen.OVL) {
        send("ov.remove", selectedOverlap, 0);
      } else {
        send("pe.remove", selectedPreempt, 0);
      }
    } else if (id == BTN_PE_PREV) {
      commitPendingEntry();
      if (screen == Screen.OVL) {
        selectedOverlap = Math.max(0, selectedOverlap - 1);
      } else {
        selectedPreempt = Math.max(0, selectedPreempt - 1);
      }
      rebuildCells();
    } else if (id == BTN_PE_NEXT) {
      commitPendingEntry();
      if (screen == Screen.OVL) {
        selectedOverlap++;
      } else {
        selectedPreempt++;
      }
      rebuildCells();
    } else if (id == BTN_BACK) {
      // Return to the main controller screen rather than the world, so the ASC-3 programmer sits
      // one level under it like every other sub-screen. onGuiClosed still runs on the way out, so
      // a typed-but-not-entered value is flushed exactly as it was when this closed outright.
      mc.displayGuiScreen(new SignalControllerVisualGui(controller));
    }
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    switch (keyCode) {
      case Keyboard.KEY_ESCAPE:
        mc.displayGuiScreen(null);
        return;
      case Keyboard.KEY_UP:
      case Keyboard.KEY_LEFT:
        if (screen == Screen.HELP) {
          helpScroll--;
        } else {
          moveSelection(-1);
        }
        return;
      case Keyboard.KEY_DOWN:
      case Keyboard.KEY_RIGHT:
        if (screen == Screen.HELP) {
          helpScroll++;
        } else {
          moveSelection(1);
        }
        return;
      case Keyboard.KEY_RETURN:
      case Keyboard.KEY_NUMPADENTER:
        commitOrCycle();
        return;
      case Keyboard.KEY_ADD:
      case Keyboard.KEY_EQUALS:
        adjustSelected(1);
        return;
      case Keyboard.KEY_SUBTRACT:
      case Keyboard.KEY_MINUS:
        adjustSelected(-1);
        return;
      case Keyboard.KEY_BACK:
        if (!entry.isEmpty()) {
          entry = entry.substring(0, entry.length() - 1);
        }
        return;
      default:
        if ((typedChar >= '0' && typedChar <= '9') || typedChar == '.' || typedChar == ',') {
          typeChar(typedChar == ',' ? '.' : typedChar);
        }
    }
  }

  private void typeChar(char c) {
    Cell cell = selectedCell();
    if (cell != null && cell.commitSeconds != null && entry.length() < 6) {
      entry += c;
    }
  }

  private void commitOrCycle() {
    Cell cell = selectedCell();
    if (cell == null) {
      return;
    }
    if (cell.commitSeconds != null && !entry.isEmpty()) {
      try {
        cell.commitSeconds.accept(Double.parseDouble(entry));
      } catch (NumberFormatException ignored) {
        // ignore malformed entry
      }
      entry = "";
    } else if (cell.adjust != null) {
      cell.adjust.accept(1); // ENTER cycles enums / toggles bools
    }
  }

  /**
   * Commits a pending typed numeric entry to the selected cell without the enum-cycle fallback of
   * {@link #commitOrCycle()}. Used on leaving a field, a tab or the panel, so a
   * typed-but-not-ENTERed value is still saved. Call it before {@link #selected}, {@link #screen}
   * or the plan being edited changes, or the value lands on the wrong field.
   */
  private void commitPendingEntry() {
    Cell cell = selectedCell();
    if (cell != null && cell.commitSeconds != null && !entry.isEmpty()) {
      try {
        cell.commitSeconds.accept(Double.parseDouble(entry));
      } catch (NumberFormatException ignored) {
        // ignore malformed entry
      }
    }
    entry = "";
  }

  private void adjustSelected(int dir) {
    Cell cell = selectedCell();
    if (cell != null && cell.adjust != null) {
      cell.adjust.accept(dir);
    }
  }

  private void moveSelection(int delta) {
    if (cells.isEmpty()) {
      return;
    }
    commitPendingEntry();
    selected = (selected + delta + cells.size()) % cells.size();
  }

  private Cell selectedCell() {
    return (selected >= 0 && selected < cells.size()) ? cells.get(selected) : null;
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    // Map screen-space click to design space (inverse of the PANEL_SCALE applied in drawScreen).
    final float cx = width / 2f;
    final float cy = height / 2f;
    int mx = Math.round((mouseX - cx) / PANEL_SCALE + cx);
    int my = Math.round((mouseY - cy) / PANEL_SCALE + cy);
    super.mouseClicked(mx, my, mouseButton);
    // Click a cell to select it.
    for (int i = 0; i < cells.size(); i++) {
      Cell c = cells.get(i);
      if (mx >= c.x - 1 && mx <= c.x + c.w && my >= c.y - 1 && my <= c.y + 9) {
        if (i != selected) {
          commitPendingEntry();
          selected = i;
        }
        break;
      }
    }
  }

  // endregion

  // region: rendering

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    helps.clear();
    // The full-screen dimming above stays unscaled; everything from here down is rendered in the
    // fixed W x H design space, scaled about the screen centre (== panel centre) so it fits.
    final float cx = width / 2f;
    final float cy = height / 2f;
    GlStateManager.pushMatrix();
    GlStateManager.translate(cx, cy, 0f);
    GlStateManager.scale(PANEL_SCALE, PANEL_SCALE, 1f);
    GlStateManager.translate(-cx, -cy, 0f);
    // Bezel.
    drawRect(left - 2, top - 2, left + W + 2, top + H + 2, COLOR_BODY_EDGE);
    drawRect(left, top, left + W, top + H, COLOR_BODY);
    // Header.
    fontRenderer.drawString("CSM ASC-3  ·  Advanced Signal Controller", left + 10, top + 8,
        COLOR_AMBER_HEAD);
    drawLeds();
    // LCD.
    int lcdBottom = top + H - 110;
    drawRect(lcdX - 4, lcdY - 6, lcdX + lcdW + 4, lcdBottom, COLOR_LCD_BG);

    switch (screen) {
      case STATUS:
        drawStatus();
        break;
      case TIMING:
        drawTiming();
        break;
      case MAP:
        drawMap();
        break;
      case COORD:
        drawCoord();
        break;
      case PREEMPT:
        drawPreempt();
        break;
      case TSP:
        drawPriorityBlock(lcdY + 2);
        break;
      case ACT:
        drawAct();
        break;
      case OVL:
        drawOverlap();
        break;
      case HELP:
        drawHelp();
        break;
      default:
        break;
    }

    drawCells();
    drawHint();
    registerButtonHelps();
    // Buttons are drawn by super in the same design space; feed it design-space mouse coords so
    // hover highlighting lines up with the scaled rendering.
    int dmx = Math.round((mouseX - cx) / PANEL_SCALE + cx);
    int dmy = Math.round((mouseY - cy) / PANEL_SCALE + cy);
    super.drawScreen(dmx, dmy, partialTicks);
    // Tooltips render last so they sit on top of everything, still in the scaled design space.
    drawTooltips(dmx, dmy);
    GlStateManager.popMatrix();
  }

  private void drawLeds() {
    int y = top + 8;
    int x = left + W - 150;
    boolean fault = controller.isInFaultState();
    String modeName = controller.getModeName();
    boolean advanced = "Advanced".equals(modeName);
    boolean coord = controller.getProgrammedPhasePlan() != null
        && controller.getProgrammedPhasePlan().getCoordination().isCoordinated();
    led(x, y, advanced && !fault ? COLOR_LED_GREEN : COLOR_LED_OFF, "RUN");
    led(x + 46, y, coord ? COLOR_LED_GREEN : COLOR_LED_OFF, "COORD");
    led(x + 100, y, fault ? COLOR_LED_RED : COLOR_LED_OFF, "FAULT");
    addHelp(x, y, 40, 9, "RUN", "Lit green when the controller is in",
        "ADVANCED mode and running with no fault.");
    addHelp(x + 46, y, 48, 9, "COORD", "Lit green when running a coordinated",
        "(fixed-cycle) plan — set on the COORD screen.");
    addHelp(x + 100, y, 46, 9, "FAULT", "Lit red when a fault is latched. Clear it",
        "from the main controller GUI (Clear Faults).");
  }

  private void led(int x, int y, int color, String label) {
    drawRect(x, y + 1, x + 6, y + 7, color);
    fontRenderer.drawString(label, x + 9, y, COLOR_AMBER_DIM);
  }

  private void drawStatus() {
    TrafficSignalProgrammedPhasePlan plan = plan();
    int y = lcdY;
    String modeLine = controller.getModeName()
        + (controller.getProgrammedPhasePlan() == null ? "  (not configured)" : "");
    fontRenderer.drawString("Mode: " + modeLine, lcdX, y, COLOR_AMBER);
    y += 12;
    if (controller.isInFaultState()) {
      fontRenderer.drawString("FAULT: " + trim(controller.getCurrentFaultMessage(), lcdW),
          lcdX, y, COLOR_LED_RED);
      y += 12;
    }
    // Ring diagram.
    int ringTop = y;
    fontRenderer.drawString("Ring/Barrier:", lcdX, y, COLOR_AMBER_DIM);
    y += 11;
    drawRingRow(plan, 1, lcdX, y);
    y += 11;
    drawRingRow(plan, 2, lcdX, y);
    addHelp(lcdX, ringTop, lcdW - 6, (y - ringTop) + 9, "Ring & Barrier diagram",
        "The two rings (R1/R2) time concurrently; a barrier keeps conflicting",
        "movements apart. Each box is phase:movement — bright = main-street",
        "barrier, dim = side-street barrier. Configure on MAP and TIMING.");
    y += 14;
    int coordTop = y;
    // The pattern in force, which a hold or a pattern select switch may have made another one
    // than the first.
    int runningSlot = Math.max(0, activeSlot());
    TrafficSignalCoordinationPlan running = plan.getCoordination(runningSlot);
    String coord = (running.isCoordinated()
        ? ("COORD cycle " + secs(running.getCycleLength()) + "s offset "
            + secs(running.getOffset()) + "s")
        : "FREE (fully actuated)") + "  [" + patternStatus() + "]";
    fontRenderer.drawString(coord, lcdX, y, COLOR_AMBER);
    addHelp(lcdX, coordTop, lcdW - 6, 9, "Coordination",
        "FREE = fully actuated, no fixed cycle. COORD shows the running cycle",
        "length and offset. Change it on the COORD screen.",
        "In brackets: the pattern running and who chose it (CLK the clock,",
        "MAN a manual hold, SW a pattern select switch).");
    y += 11;
    fontRenderer.drawString("Preempts: " + plan.getPreempts().size(), lcdX, y, COLOR_AMBER);
    addHelp(lcdX, y, lcdW - 6, 9, "Preempts",
        "Number of preemption sequences (railroad / emergency / transit)",
        "configured. Add and edit them on the PREEMPT screen.");
    y += 14;
    for (String line : fontRenderer.listFormattedStringToWidth(
        "Use the keys below to program. Load Std 8-Phase auto-assigns by approach.", lcdW - 6)) {
      fontRenderer.drawString(line, lcdX, y, COLOR_AMBER_DIM);
      y += 10;
    }
  }

  private void drawRingRow(TrafficSignalProgrammedPhasePlan plan, int ring, int x, int y) {
    fontRenderer.drawString("R" + ring, x, y, COLOR_AMBER_DIM);
    int cx = x + 22;
    for (int n : plan.getRingSequence(ring)) {
      TrafficSignalProgrammedPhase p = plan.getPhase(n);
      String box = p != null && p.isActive()
          ? (n + ":" + MOVEMENT_ABBR[p.getMovement().ordinal()])
          : (n + ":--");
      int color = (p != null && p.getBarrier() == 0) ? COLOR_AMBER : COLOR_AMBER_DIM;
      fontRenderer.drawString(box, cx, y, color);
      cx += 44;
    }
  }

  private void drawTiming() {
    fontRenderer.drawString("PHASE TIMING (seconds)", lcdX, lcdY, COLOR_AMBER_HEAD);
    int colW = (lcdW - 24) / TIMING_HEADERS.length;
    for (int i = 0; i < TIMING_HEADERS.length; i++) {
      fontRenderer.drawString(TIMING_HEADERS[i], lcdX + 24 + i * colW, lcdY + 12, COLOR_AMBER_DIM);
    }
    int rowH = 11;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      int y = lcdY + TABLE_BODY_DY + (pn - 1) * rowH;
      TrafficSignalProgrammedPhase p = plan().getPhase(pn);
      int color = p != null && p.isActive() ? COLOR_AMBER : COLOR_AMBER_DIM;
      fontRenderer.drawString("φ" + pn, lcdX, y, color);
    }
    // Hover help: each column (header + its 8 cells) explains the timing interval it sets.
    int colHelpH = (TABLE_BODY_DY - 12) + TrafficSignalProgrammedPhasePlan.PHASE_COUNT * rowH;
    String[][] colHelp = {
        {"Minimum Green (MnG)", "Shortest time the phase stays green once it starts,",
            "regardless of demand."},
        {"Passage / Gap (Pas)", "Green extension added by each vehicle call, up to",
            "Max Green. Larger = holds green through bigger gaps."},
        {"Maximum Green (MxG)", "Longest green allowed while a conflicting phase is",
            "calling; the phase force-offs when this is reached."},
        {"Yellow Change (Yel)", "Yellow clearance interval shown before the phase",
            "goes red."},
        {"Red Clearance (Red)", "All-red time after yellow, before the next phase",
            "is given green."},
        {"Walk (Wlk)", "Pedestrian WALK interval for this phase (steady",
            "WALK before the clearance countdown)."},
        {"Ped Clearance (PCl)", "Flashing DON'T WALK countdown after WALK ends,",
            "sized so pedestrians can finish crossing."},
        {"Delayed Green (DGn)", "Leading ped interval: holds the vehicle green this long",
            "after WALK starts (peds go first). 0 = off; ignored with no ped call."},
    };
    for (int i = 0; i < TIMING_HEADERS.length; i++) {
      addHelp(lcdX + 24 + i * colW, lcdY + 12, colW, colHelpH, colHelp[i]);
    }
    addHelp(lcdX, lcdY + TABLE_BODY_DY, 22,
        TrafficSignalProgrammedPhasePlan.PHASE_COUNT * rowH, "Phase φ1–φ8",
        "NEMA phase number. See the STATUS screen for how these",
        "phases are arranged into rings and barriers.");
  }

  private void drawAct() {
    fontRenderer.drawString("ACTUATION / VOLUME-DENSITY (seconds)", lcdX, lcdY, COLOR_AMBER_HEAD);
    int colW = (lcdW - 24) / ACT_HEADERS.length;
    for (int i = 0; i < ACT_HEADERS.length; i++) {
      fontRenderer.drawString(ACT_HEADERS[i], lcdX + 24 + i * colW, lcdY + 12, COLOR_AMBER_DIM);
    }
    int rowH = 11;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      int y = lcdY + TABLE_BODY_DY + (pn - 1) * rowH;
      TrafficSignalProgrammedPhase p = plan().getPhase(pn);
      int color = p != null && p.isActive() ? COLOR_AMBER : COLOR_AMBER_DIM;
      fontRenderer.drawString("φ" + pn, lcdX, y, color);
    }
    int colHelpH = (TABLE_BODY_DY - 12) + TrafficSignalProgrammedPhasePlan.PHASE_COUNT * rowH;
    String[][] colHelp = {
        {"Max Green 2 (Mx2)", "Secondary max green, used in coordinated operation",
            "when set. 0 = always use Max Green (the TIMING screen)."},
        {"Bike Min Green (BkG)", "Minimum green guaranteed when a bicycle is detected",
            "at green start. 0 = off."},
        {"Added Initial (AdI)", "Extra guaranteed initial green per vehicle waiting at",
            "green start (volume-density). 0 = off."},
        {"Max Initial (MxI)", "Cap on the added-initial green. 0 = uncapped."},
        {"Min Gap (Gap)", "Floor the passage/gap shrinks toward as the green runs",
            "on (gap reduction). 0 = no reduction."},
        {"Time Before Reduce (TB4)", "Green time before gap reduction begins."},
        {"Time To Reduce (TTR)", "Ramp time from the full passage down to the min gap.",
            "0 = gap reduction disabled."},
    };
    for (int i = 0; i < ACT_HEADERS.length; i++) {
      addHelp(lcdX + 24 + i * colW, lcdY + 12, colW, colHelpH, colHelp[i]);
    }
    addHelp(lcdX, lcdY + TABLE_BODY_DY, 22,
        TrafficSignalProgrammedPhasePlan.PHASE_COUNT * rowH, "Phase φ1–φ8",
        "NEMA phase number. Volume-density and Max-2 timing per phase.");
  }

  private void drawMap() {
    fontRenderer.drawString("PHASE MAP", lcdX, lcdY, COLOR_AMBER_HEAD);
    for (int i = 0; i < MAP_HEADERS.length; i++) {
      fontRenderer.drawString(MAP_HEADERS[i], lcdX + MAP_COL_DX[i], lcdY + 12, COLOR_AMBER_DIM);
    }
    int rowH = 11;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      int y = lcdY + TABLE_BODY_DY + (pn - 1) * rowH;
      fontRenderer.drawString("φ" + pn, lcdX, y, COLOR_AMBER);
    }
    int colHelpH = (TABLE_BODY_DY - 12) + TrafficSignalProgrammedPhasePlan.PHASE_COUNT * rowH;
    String[][] colHelp = {
        {"Enable (EN)", "On = this phase runs. off = the phase is skipped",
            "entirely and never served."},
        {"Circuit (CKT)", "Which signal circuit (C1, C2, …) this phase drives.",
            "'--' = unassigned. Manage circuits in the main GUI."},
        {"Movement (MOVE)", "THRU through · LEFT left · PLFT protected left ·",
            "RGHT right · PED walk · PROT bus/train/bike lane.",
            "Picks the signals driven and the zone that calls."},
        {"Recall (RCL)", "NONE actuated (served only on a call) · MIN recall",
            "to min green · MAX hold to max green · PED recall a",
            "walk each cycle · SOFT rest here when nothing else calls."},
        {"Ped Options (PED)", "PedR = recall a Walk every cycle (no button needed).",
            "Walk = rest in walk (hold WALK while resting here).",
            "P+W = both. 'no' = button-only, don't-walk at rest."},
        {"Flashing Yellow Arrow (FYA)", "For a left phase: the opposing-through phase whose",
            "green makes this left flash yellow (permissive). PnN =",
            "that phase; '--' = protected-only (no FYA)."},
        {"Phase Options (OPT)", "DE = dual entry (serve to companion the other ring",
            "when it has no call). CS = conditional service (re-serve",
            "once per barrier on a fresh call). D+C = both. - = neither."},
        {"Locking Detector Memory (LOCK)", "Lock = a vehicle call registered while this phase is",
            "not green is latched until the phase is next served, even",
            "if the car leaves the zone (pulse-detector behavior).",
            "'-' = presence: the call lasts only while the zone sees a",
            "vehicle — a car clearing on an FYA flash drops its call."},
        {"Flash Program (FLSH)", "What this phase's movement does in flash mode. '--' =",
            "automatic (the legacy circuit-order rule: first circuit",
            "yellow, the rest red). YEL / RED / off program it instead.",
            "Approaches alternate by barrier — φ1/φ2/φ5/φ6 flash on one",
            "beat, φ3/φ4/φ7/φ8 on the other — and anything you don't",
            "program flashes red. 'n/a' = a PED phase, which has no",
            "vehicle movement (ped heads are dark in flash)."},
        {"Exclusion (EXC)", "A phase this one must never time beside. The rings",
            "treat phases on one barrier in different rings as safe",
            "together; on a very wide junction two of them can cross",
            "(the two lefts of a boulevard). xN bars this phase and",
            "N: whichever comes up first runs, and the other waits",
            "until it has cleared. Applies both ways. '--' = none."},
    };
    for (int i = 0; i < MAP_COL_DX.length; i++) {
      addHelp(lcdX + MAP_COL_DX[i], lcdY + 12, MAP_COL_W[i], colHelpH, colHelp[i]);
    }
  }

  /** The COORD screen's readout of the pattern in force: "RUN P1 CLK", or "P1 > P2 SW". */
  private String patternStatus() {
    boolean switchOn = controller.isPatternSwitchOn();
    TrafficSignalPatternSelect.Source source = plan().getPatternSource(switchOn);
    String by = source == TrafficSignalPatternSelect.Source.SWITCH ? "SW"
        : source == TrafficSignalPatternSelect.Source.MANUAL ? "MAN" : "CLK";
    int wanted = mc == null || mc.world == null ? 0
        : plan().getWantedCoordinationSlot(mc.world, switchOn);
    int running = controller.getRunningPatternSlot();
    if (running < 0 || running == wanted) {
      return "RUN P" + (wanted + 1) + " " + by;
    }
    return "P" + (running + 1) + " > P" + (wanted + 1) + " " + by;
  }

  private void drawCoord() {
    fontRenderer.drawString("COORDINATION", lcdX, lcdY, COLOR_AMBER_HEAD);
    addHelp(lcdX + 112, lcdY, 34, 9, "Time-of-day patterns",
        "SINGLE = one coordination plan, always. TOD = four patterns",
        "(AM Peak / Midday / PM Peak / Night), each with its own mode,",
        "cycle, offset and splits, chosen by the world clock.");
    addHelp(lcdX + 150, lcdY, 64, 9, "Pattern being edited",
        "Which of the four patterns the settings below belong to.",
        "A * marks the one running right now. Changing this only",
        "changes what you are looking at, never what runs.",
        "All four can be set up with TOD off: Hold and Switch (right)",
        "can call for any of them.");
    fontRenderer.drawString("Hold:", lcdX + 160, lcdY + 14, COLOR_AMBER_DIM);
    fontRenderer.drawString("Switch:", lcdX + 160, lcdY + 26, COLOR_AMBER_DIM);
    fontRenderer.drawString(patternStatus(), lcdX + 160, lcdY + 38, COLOR_AMBER);
    addHelp(lcdX + 160, lcdY + 14, 104, 9, "Manual pattern (hold)",
        "CLOCK = the time-of-day table decides (pattern 1 when it is",
        "SINGLE). P1-P4 = hold that pattern until set back to CLOCK,",
        "whatever the clock says. Also: /csm signal pattern <clock|1-4>.",
        "Taken up at the end of the running cycle (or at the next",
        "barrier, see the @CYC / @BAR cell); the controller is not",
        "restarted. A preempt still overrides any pattern.");
    addHelp(lcdX + 160, lcdY + 26, 104, 9, "Pattern select switch",
        "The pattern a Pattern Select Switch selects while it is ON:",
        "an event plan thrown from a cabinet switch or a lever. Link",
        "the switch with the signal link tool (controller, then the",
        "switch); one switch can serve several controllers, and each",
        "controller picks its own pattern here. IGNORE = take no",
        "notice of switches. ON/off shows the linked switch's state.",
        "A switch that is on outranks Hold, which outranks the clock.");
    addHelp(lcdX + 160, lcdY + 38, 104, 9, "Pattern in force",
        "The pattern running and who chose it: CLK the clock, MAN the",
        "Hold setting, SW a pattern select switch. '> P2' means the",
        "controller changes to that pattern when this cycle ends,",
        "or at its next barrier when the cell to the left reads @BAR.");
    addHelp(lcdX + 124, lcdY + 38, 32, 9, "When a pattern change is taken",
        "@CYC = a coordinated controller changes pattern when its",
        "running cycle ends (the default: every phase keeps the",
        "timing it started the cycle with).",
        "@BAR = it changes at the next barrier instead: as soon as",
        "no green is timing, or it is resting on its coordinated",
        "phases. Use it where the cycle is long against the clock",
        "(a game hour is 1000 ticks) or where the patterns change",
        "which phases run. The first cycle after the change is",
        "uneven while it falls into step; clearances are unaffected.",
        "A FREE pattern always changes at once.");
    addHelp(lcdX + 218, lcdY, 46, 9, "Pattern start time",
        "The hour this pattern takes over. Each pattern runs until the",
        "next one begins, wrapping past midnight, so the four of them",
        "always cover the whole day with no gap.",
        "A new pattern is adopted at the end of a cycle, never in the",
        "middle of one — changing cycle length mid-cycle would move",
        "every force-off point out from under the phases running.");
    fontRenderer.drawString("Mode:", lcdX, lcdY + 14, COLOR_AMBER_DIM);
    fontRenderer.drawString("Cycle:", lcdX, lcdY + 26, COLOR_AMBER_DIM);
    fontRenderer.drawString("Offset:", lcdX, lcdY + 38, COLOR_AMBER_DIM);
    fontRenderer.drawString("Split / coord:", lcdX + 70, lcdY + 50, COLOR_AMBER_DIM);
    addHelp(lcdX, lcdY + 14, 64, 9, "Coordination Mode",
        "FREE = fully actuated (no fixed cycle). COORDINATED = run a",
        "fixed background cycle with per-phase splits and force-offs.");
    addHelp(lcdX, lcdY + 26, 64, 9, "Cycle Length",
        "Total length of one full cycle through all phases.",
        "Only used in COORDINATED mode. Non-coordinated phases are",
        "only called and served inside their split windows.");
    addHelp(lcdX, lcdY + 38, 64, 9, "Offset",
        "Cycle-start offset relative to the system master clock —",
        "stagger offsets along a corridor to build green waves.",
        "A controller knocked off its offset recovers by holding the",
        "coordinated phase green (past max) until it lines back up;",
        "no other phase's split or walk is ever shortened to catch up.");
    addHelp(lcdX, lcdY + 50, 146, 9, "Splits & coordinated phases",
        "Split = the slice of the cycle budgeted to each phase, GREEN",
        "PLUS its yellow and red clearance — a phase starts clearing",
        "early enough that the next one goes green exactly when its own",
        "split starts. Budget min green + walk + ped clear + yellow +",
        "red into every split, or the next phase runs late every cycle.",
        "Toggle COORD to mark a phase as a coordinated (synced) phase",
        "that rests in green between permissive windows. R1/R2 + A/B =",
        "the phase's ring and barrier. * = enabled; dim rows disabled.",
        "Budget per BARRIER: the phases on a barrier in each ring total",
        "that barrier's time (5+6 = 2), and barrier A + B = the cycle.",
        "A ring with no phase on a barrier waits there (T intersection:",
        "1,2,4 / 6 -> 6 = 1+2, not the whole cycle). 0 = even share.",
        "More on HELP.");
    fontRenderer.drawString("Mx2:", lcdX + 184, lcdY + 50, COLOR_AMBER_DIM);
    addHelp(lcdX + 184, lcdY + 50, 26, 9, "MAX 2 select (this pattern)",
        "MX2 = while this pattern runs the phase times its MAX 2 in",
        "place of its MAX 1 (set MAX 2 on the phase's timing screen;",
        "0 there means the phase has none and keeps MAX 1). Use it",
        "where two patterns differ only in how long a phase may run:",
        "a longer maximum on the main road in the peak. It is how a",
        "FREE pattern changes a maximum; a COORDINATED pattern times",
        "MAX 2 on every phase that has one already, and its splits",
        "end the green first. A green that is running when the",
        "pattern changes is held to the new maximum from where it is,",
        "and never ends short of its minimum green.");
    fontRenderer.drawString("Recall:", lcdX + 214, lcdY + 50, COLOR_AMBER_DIM);
    addHelp(lcdX + 214, lcdY + 50, 50, 9, "Recall (this pattern)",
        "- = the phase keeps the recall set on the PHASE screen.",
        "Anything else is the phase's recall while this pattern",
        "runs: NONE (called on demand only), MIN, MAX, PED or SOFT.",
        "Use it for a side street that should come up every cycle",
        "in the peak and only on demand at night, or a main road",
        "that rests in green in one pattern and not in another.",
        "A recall taken away stops calling at once; a green already",
        "running finishes as any green does.");
    fontRenderer.drawString("Omit:", lcdX + 150, lcdY + 50, COLOR_AMBER_DIM);
    addHelp(lcdX + 150, lcdY + 50, 30, 9, "Phase omit (this pattern)",
        "OMIT = this pattern does not serve the phase: it is not called",
        "and not served while the pattern runs, as if it were disabled,",
        "and its heads stay red. Every other pattern serves it as usual.",
        "Use it for a movement that only exists part of the day: a bus",
        "lane's own phase in the peak pattern, omitted off-peak. Works",
        "in a FREE pattern too. A phase that is green when the pattern",
        "is taken up finishes its minimum green and its walk, then",
        "clears. To change what an OVERLAP does by pattern, see",
        "'Off in' on the OVL screen. A preempt still serves the",
        "phases it names.");
    int rowH = 11;
    for (int pn = 1; pn <= TrafficSignalProgrammedPhasePlan.PHASE_COUNT; pn++) {
      int y = lcdY + 62 + (pn - 1) * rowH;
      boolean enabled = plan().getPhase(pn).isEnabled();
      fontRenderer.drawString(ringBarrierLabel(pn), lcdX, y, COLOR_AMBER_DIM);
      fontRenderer.drawString("φ" + pn + (enabled ? "*" : ""), lcdX + 40, y,
          enabled ? COLOR_AMBER : COLOR_AMBER_DIM);
    }
  }

  /**
   * The ring/barrier tag shown beside a phase on the COORD screen, e.g. {@code "R1/A"} — the ring
   * is resolved from the plan's ring sequences (the same membership the engine serves by, so a
   * resequenced phase reports the ring that actually runs it) and the barrier letter from the
   * phase (A = barrier 0, the main-street barrier). {@code "--"} if the phase is in neither
   * ring sequence (it can never be served).
   */
  private String ringBarrierLabel(int phaseNumber) {
    TrafficSignalProgrammedPhase p = plan().getPhase(phaseNumber);
    for (int ring = 1; ring <= 2; ring++) {
      for (int n : plan().getRingSequence(ring)) {
        if (n == phaseNumber) {
          return "R" + ring + "/" + (p != null && p.getBarrier() == 0 ? "A" : "B");
        }
      }
    }
    return "--";
  }

  /** Transit signal priority, drawn under the preempt table because that is where a reader
   * looks for it — and because the contrast with the preempt above is the point: this one does
   * not take the intersection, it nudges the cycle. */
  private void drawPriorityBlock(int y) {
    TrafficSignalPriorityPlan pri = pri();
    fontRenderer.drawString("TRANSIT PRIORITY", lcdX, y, COLOR_AMBER_HEAD);
    fontRenderer.drawString("of " + priorityPlanCount(), lcdX + 152, y, COLOR_AMBER_DIM);
    fontRenderer.drawString("Enabled:", lcdX, y + 12, COLOR_AMBER_DIM);
    fontRenderer.drawString("Circuit / move:", lcdX, y + 24, COLOR_AMBER_DIM);
    fontRenderer.drawString("Transit phase:", lcdX, y + 36, COLOR_AMBER_DIM);
    fontRenderer.drawString("Extend / return:", lcdX, y + 48, COLOR_AMBER_DIM);
    fontRenderer.drawString("Min cyc / jump:", lcdX, y + 60, COLOR_AMBER_DIM);
    addHelp(lcdX, y, lcdW - 6, 9, "Transit signal priority",
        "Not a preempt. Priority nudges the cycle it is already running:",
        "a call while the transit phase is GREEN holds that green longer,",
        "and a call while it is RED shortens the conflicting phases toward",
        "their minimums to bring it back sooner. Coordination survives,",
        "which is the whole difference from the PRIORITY preempt above.",
        "Nothing here can cut a phase below its minimum green or truncate",
        "a pedestrian clearance -- priority only ever moves the maximum.",
        "Min cycles rate limits it, so a frequent route cannot hold a",
        "corridor open permanently. DET: the circuit's preempt detectors",
        "call it when they see a bus's transit emitter. Jump: with queue",
        "jump heads on the transit phase's circuit, a granted call starts",
        "its green with the bus bar lit and the other heads held red.",
        "PLAN: up to four, one per bus movement (each direction on a",
        "corridor with buses both ways), each with its own trigger and",
        "transit phase. Click PLAN to page through them.");
    if (pri.isEnabled() && !pri.isRunnable()) {
      fontRenderer.drawString("(needs a circuit and a transit phase)", lcdX + 150, y + 12,
          COLOR_AMBER_DIM);
    }
  }

  private void buildPriorityCells(int y) {
    cells.add(new Cell(lcdX + 100, y, 48,
        () -> "PLAN " + (editingPriority + 1),
        dir -> editingPriority = cyc(editingPriority, dir,
            TrafficSignalProgrammedPhasePlan.MAX_PRIORITY_PLANS), null));
    cells.add(new Cell(lcdX + 100, y + 12, 40,
        () -> pri().isEnabled() ? "ON" : "OFF",
        dir -> sendPriority("pri.enabled", pri().isEnabled() ? 0L : 1L), null));
    cells.add(new Cell(lcdX + 100, y + 24, 40,
        () -> circuitLabel(pri().getTriggerCircuitIndex()),
        dir -> sendPriority("pri.circuit", stepCircuit(pri().getTriggerCircuitIndex(), dir,
            controller.getSignalCircuitCount())), null));
    // The movements, then DET: the trigger circuit's preempt detectors seeing a transit emitter.
    cells.add(new Cell(lcdX + 145, y + 24, 70,
        () -> pri().isTriggerOnDetectors() ? "DET"
            : pri().getTriggerMovement().name(),
        dir -> {
          int detectors = TrafficSignalPhaseMovement.values().length;
          int current = pri().isTriggerOnDetectors() ? detectors
              : pri().getTriggerMovement().ordinal();
          int next = cyc(current, dir, detectors + 1);
          if (next == detectors) {
            sendPriority("pri.detectors", 1L);
          } else {
            sendPriority("pri.movement", next);
          }
        }, null));
    cells.add(new Cell(lcdX + 100, y + 36, 40,
        () -> {
          int n = pri().getTransitPhase();
          return n <= 0 ? "-" : "\u03c6" + n;
        },
        dir -> sendPriority("pri.phase", pri().getTransitPhase() + dir), null));
    cells.add(new Cell(lcdX + 100, y + 48, 45,
        () -> secs(pri().getMaxExtension()),
        dir -> sendPriority("pri.extension", pri().getMaxExtension() + dir * 20L),
        sec -> sendPriority("pri.extension", Math.round(sec * 20))));
    cells.add(new Cell(lcdX + 150, y + 48, 45,
        () -> secs(pri().getMaxEarlyReturn()),
        dir -> sendPriority("pri.earlyReturn", pri().getMaxEarlyReturn() + dir * 20L),
        sec -> sendPriority("pri.earlyReturn", Math.round(sec * 20))));
    cells.add(new Cell(lcdX + 100, y + 60, 40,
        () -> String.valueOf(pri().getMinCyclesBetweenGrants()),
        dir -> sendPriority("pri.minCycles",
            Math.max(0, pri().getMinCyclesBetweenGrants() + dir)), null));
    cells.add(new Cell(lcdX + 150, y + 60, 45,
        () -> secs(pri().getQueueJump()),
        dir -> sendPriority("pri.queueJump", pri().getQueueJump() + dir * 20L),
        sec -> sendPriority("pri.queueJump", Math.round(sec * 20))));
  }

  /** The transit priority plan the TSP screen is editing. */
  private TrafficSignalPriorityPlan pri() {
    return plan().getPriority(editingPriority);
  }

  /** How many priority plans are set up, for the TSP header: at least one. */
  private int priorityPlanCount() {
    int count = 1;
    List<TrafficSignalPriorityPlan> plans = plan().getPriorities();
    for (int i = 1; i < plans.size(); i++) {
      if (!plans.get(i).isDefault()) {
        count = i + 1;
      }
    }
    return Math.max(count, editingPriority + 1);
  }

  private void drawPreempt() {
    List<TrafficSignalPreempt> preempts = plan().getPreempts();
    fontRenderer.drawString("PREEMPT  (" + preempts.size() + " configured)", lcdX, lcdY,
        COLOR_AMBER_HEAD);
    if (preempts.isEmpty()) {
      fontRenderer.drawString("No preempts. Press P+ to add one.", lcdX, lcdY + 16, COLOR_AMBER);
      return;
    }
    fontRenderer.drawString("Selected: #" + (selectedPreempt + 1) + " of " + preempts.size()
        + "  (Prev/Next)", lcdX, lcdY + 12, COLOR_AMBER_DIM);
    int y = lcdY + 26;
    fontRenderer.drawString("Enabled:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 70, 9, "Enabled", "Turn this preemption sequence on or off.");
    y += 12;
    fontRenderer.drawString("Type:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 70, 9, "Preempt Type",
        "RAILROAD > EMERGENCY VEHICLE > TRANSIT PRIORITY.",
        "If several fire at once, the higher type wins.");
    y += 12;
    fontRenderer.drawString("Trig CKT:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 70, 9, "Trigger Circuit",
        "Which signal circuit's detector input arms this preempt.");
    y += 12;
    fontRenderer.drawString("Trig MOV:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 70, 9, "Trigger Movement",
        "Which movement on the trigger circuit (e.g. THRU, LEFT)",
        "is watched as the preempt input. DET: the circuit's",
        "preempt detectors instead, which see an emergency vehicle",
        "far up the approach, or take redstone from a station.");
    y += 12;
    fontRenderer.drawString("Min Dwell:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 70, 9, "Minimum Dwell",
        "Shortest time the controller stays in the preempt's dwell",
        "(hold) state before it is allowed to end.");
    fontRenderer.drawString("Lefts:", lcdX + 150, y, COLOR_AMBER_DIM);
    addHelp(lcdX + 150, y, 60, 9, "Flashing Yellow Arrow Lefts",
        "Red: every FYA left this preempt does not serve is held red",
        "from entry to exit, so no left is told it may turn across",
        "the approach an emergency vehicle is coming down.",
        "FYA: a left keeps flashing beside its permissive phase when",
        "the preempt serves it (for a transit preempt).");
    y += 16;
    fontRenderer.drawString("TRACK", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "Track Clearance Phases",
        "Phases served first to clear the conflicting path (e.g. a grade",
        "crossing) before dwell. [n] = phase included in the set.");
    y += 12;
    fontRenderer.drawString("DWELL", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "Dwell Phases",
        "Phases held green throughout the preempt (e.g. the emergency",
        "or transit approach). [n] = phase included in the set.");
    y += 12;
    fontRenderer.drawString("EXIT", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "Exit Phases",
        "Phases served on the way out of the preempt before the",
        "controller returns to normal operation.");
    y += 12;
    fontRenderer.drawString("SIGNS", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "Blankout Sign Circuits",
        "Circuits whose preempt-driven blankout boxes light for the",
        "whole sequence: the Train legend flashes, No-U-Turn burns",
        "steady. [n] = circuit included. Those legends are dark",
        "whenever no preempt names their circuit. Set a box's legend",
        "with the signal head config tool.");
  }

  private void drawOverlap() {
    List<TrafficSignalProgrammedOverlap> ovs = plan().getVehicleOverlaps();
    fontRenderer.drawString("VEHICLE OVERLAPS  (" + ovs.size() + " configured)", lcdX, lcdY,
        COLOR_AMBER_HEAD);
    if (ovs.isEmpty()) {
      fontRenderer.drawString("No overlaps. Press P+ to add one.", lcdX, lcdY + 16, COLOR_AMBER);
      return;
    }
    fontRenderer.drawString("Selected: #" + (selectedOverlap + 1) + " of " + ovs.size()
        + "  (Prev/Next)", lcdX, lcdY + 12, COLOR_AMBER_DIM);
    int y = lcdY + 26;
    fontRenderer.drawString("Enabled:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Enabled", "Turn this vehicle overlap on or off.");
    fontRenderer.drawString("Off in:", lcdX + 132, y, COLOR_AMBER_DIM);
    addHelp(lcdX + 132, y, 132, 9, "Off in patterns",
        "[n] = this overlap is off while coordination pattern n runs",
        "(COORD screen: P1-P4, or AM Peak / Midday / PM Peak / Night).",
        "Its heads then follow the phases of their own circuit, as if",
        "the overlap were disabled; other patterns run it as usual.",
        "Example: a right turn that follows its through by overlap",
        "off-peak, and has a protected phase of its own in the peak.",
        "At a change of pattern what is taken away clears first, and",
        "what is given back starts after it. Not for a PED overlap.");
    y += 12;
    fontRenderer.drawString("Type:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Overlap Type",
        "Normal = green with the included phases. -Grn/Yel = also",
        "forced red while a MOD (modifier) phase is green/yellow.");
    y += 12;
    fontRenderer.drawString("Out CKT:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Output Circuit",
        "Which signal circuit's heads this overlap drives.");
    y += 12;
    fontRenderer.drawString("Out MOV:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Output Movement",
        "Which heads on the output circuit the overlap drives.",
        "RGHT = the common right-turn overlap. PROT = the",
        "protected (bus/train/bike) lane heads.");
    y += 12;
    fontRenderer.drawString("Trail:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Lag (Trailing) Green",
        "Seconds the overlap holds green after its included phases",
        "leave green, to clear turning vehicles. 0 = off.");
    y += 12;
    fontRenderer.drawString("Lead:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Lead (Advance) Green",
        "Seconds the overlap greens BEFORE an included phase's vehicles,",
        "in its delayed green or the red clearance before it. 0 = off.");
    y += 12;
    fontRenderer.drawString("Call:", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 76, 9, "Call Phase (detector assignment)",
        "Phase called while vehicles wait in the overlap's output zone,",
        "so a movement served only by this overlap can summon a green",
        "(e.g. a right-turn pocket calls its through). -- = no call.");
    y += 14;
    fontRenderer.drawString("INCL", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "Included (Protected) Phases",
        "The overlap runs GREEN while any included phase is green,",
        "YELLOW during their clearance, else red. [n] = included.");
    y += 14;
    fontRenderer.drawString("PERM", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "FYA Permissive Phases",
        "FYA display: flash a yellow arrow while any [n] phase is green",
        "(and no INCL phase is) — e.g. flash during the through whose",
        "concurrent WALK conflicts, green arrow during the INCL left.",
        "Link a flashing-right lens for the compound head. Empty = off.");
    y += 14;
    fontRenderer.drawString("MOD", lcdX, y, COLOR_AMBER_DIM);
    addHelp(lcdX, y, 60, 9, "Modifier Phases (-Grn/Yel)",
        "Only for the -Grn/Yel type: the overlap is forced red while",
        "any [n] modifier phase is green or yellow. [n] = modifier.");
  }

  private void drawCells() {
    for (int i = 0; i < cells.size(); i++) {
      Cell c = cells.get(i);
      boolean sel = i == selected;
      if (sel) {
        drawRect(c.x - 2, c.y - 1, c.x + c.w, c.y + 9, COLOR_SEL);
      }
      String text = (sel && c.commitSeconds != null && !entry.isEmpty()) ? (entry + "_")
          : c.value.get();
      fontRenderer.drawString(text, c.x, c.y, sel ? COLOR_AMBER_HEAD : COLOR_AMBER);
    }
  }

  private void drawHint() {
    // The full hint is too wide for one line, so it's split in two. The first half stays in its
    // spot just above the keypad's screen-select row (preserving the LCD's full height); the
    // second half is tucked into the empty band at the bottom of the panel, below the ENTER /
    // Prev / Next buttons (right of the numeric keypad's bottom row).
    fontRenderer.drawString(
        "Hover any label for help   ·   Arrows: select   ·   +/-: adjust",
        left + 12, top + H - 106, COLOR_AMBER_DIM);
    fontRenderer.drawString(
        "digits+ENTER: set time   ·   ENTER: cycle",
        left + 100, top + H - 14, COLOR_AMBER_DIM);
  }

  /** Scrollable, word-wrapped help copy shown on the HELP screen. */
  private void drawHelp() {
    int lineH = 10;
    int areaTop = lcdY;
    int areaBottom = top + H - 116; // leave the scroll indicator + hint band below
    int maxLines = Math.max(1, (areaBottom - areaTop) / lineH);
    java.util.List<String> lines = wrappedHelpLines();
    int maxScroll = Math.max(0, lines.size() - maxLines);
    helpScroll = Math.max(0, Math.min(helpScroll, maxScroll));
    int y = areaTop;
    for (int i = helpScroll; i < lines.size() && i < helpScroll + maxLines; i++) {
      String line = lines.get(i);
      boolean heading = line.endsWith(":") || line.startsWith("CSM ASC-3");
      fontRenderer.drawString(line, lcdX, y, heading ? COLOR_AMBER_HEAD : COLOR_AMBER);
      y += lineH;
    }
    if (lines.size() > maxLines) {
      fontRenderer.drawString(
          "▲▼ / +- scroll   (" + (helpScroll + 1) + "-"
              + Math.min(lines.size(), helpScroll + maxLines) + " of " + lines.size() + ")",
          lcdX, areaBottom + 2, COLOR_AMBER_DIM);
    }
  }

  /** The help paragraphs word-wrapped to the current LCD width (blank entries stay blank lines). */
  private java.util.List<String> wrappedHelpLines() {
    java.util.List<String> out = new java.util.ArrayList<>();
    for (String para : HELP_PARAGRAPHS) {
      if (para.isEmpty()) {
        out.add("");
      } else {
        out.addAll(fontRenderer.listFormattedStringToWidth(para, lcdW));
      }
    }
    return out;
  }

  /** Registers hover help over the screen-select and keypad buttons (static positions). */
  private void registerButtonHelps() {
    addButtonHelp(BTN_SCREEN_BASE, "STATUS",
        "Live overview: mode, ring/barrier diagram, coordination",
        "summary and preempt count. Start here.");
    addButtonHelp(BTN_SCREEN_BASE + 1, "TIMING",
        "Per-phase intervals: min/max green, passage, yellow,",
        "red clearance, walk and ped clearance (in seconds).");
    addButtonHelp(BTN_SCREEN_BASE + 2, "MAP",
        "Map each phase to a circuit and movement, and set its",
        "recall / ped-recall behavior.");
    addButtonHelp(BTN_SCREEN_BASE + 3, "COORD",
        "Coordination: free vs. fixed cycle, cycle length, offset",
        "and per-phase splits for green-wave timing.");
    addButtonHelp(BTN_SCREEN_BASE + 4, "PREEMPT",
        "Railroad / emergency / transit preemption sequences",
        "and the phases they clear, hold and exit through.");
    addButtonHelp(BTN_SCREEN_BASE + 5, "TSP",
        "Transit signal priority: up to four plans that hold or bring",
        "back a green for a bus without leaving the cycle.");
    addButtonHelp(BTN_SCREEN_BASE + 6, "ACT",
        "Actuation / volume-density timing: Max 2, bike min green,",
        "added/max initial, and gap reduction (min gap, TB4, TTR).");
    addButtonHelp(BTN_SCREEN_BASE + 7, "OVL",
        "Phase-based vehicle overlaps (e.g. right-turn overlaps): a",
        "circuit+movement that greens with its included phases.");
    addButtonHelp(BTN_SCREEN_BASE + 8, "HELP",
        "Quick reference: common setups, editing, and how to link",
        "and program FYA left turns. Arrows / +- scroll.");
    addButtonHelp(BTN_TEMPLATE, "Load Std 8-Phase",
        "Overwrites the plan with a standard NEMA 8-phase dual-ring",
        "layout and auto-assigns phases to your circuits by approach.",
        "The quickest way to get a working ADVANCED program.",
        "Click twice when there is a plan to overwrite.");
    addButtonHelp(BTN_PLAN_COPY, "Copy Plan",
        "Copies the whole program as plan JSON (SPATT's csm-asc3-plan",
        "format) to the clipboard, with red+amber and green flash.");
    addButtonHelp(BTN_PLAN_PASTE, "Paste Plan",
        "Loads plan JSON from the clipboard as one edit. Fields the plan",
        "leaves out (circuits, overlaps...) keep their values; phases it",
        "does not list are disabled. A plan that does not parse changes nothing.");
    String entryName = screen == Screen.OVL ? "Overlap" : "Preempt";
    addButtonHelp(BTN_PE_ADD, "Add " + entryName, "Add a new one to the list.");
    addButtonHelp(BTN_PE_REMOVE, "Remove " + entryName, "Delete the selected one.");
    addButtonHelp(BTN_PE_PREV, "Previous " + entryName, "Select the previous one in the list.");
    addButtonHelp(BTN_PE_NEXT, "Next " + entryName, "Select the next one in the list.");
    addButtonHelp(BTN_ENT, "ENTER",
        "On a time field: set the typed value. On a list/toggle field:",
        "advance to the next option.");
    addButtonHelp(BTN_PLUS, "Increment", "Increase the selected value, or cycle a list forward.");
    addButtonHelp(BTN_MINUS, "Decrement", "Decrease the selected value, or cycle a list backward.");
    addButtonHelp(BTN_CLR, "Clear", "Discard the number currently being typed.");
    addButtonHelp(BTN_UP, "Move Up", "Move the selection to the previous field.");
    addButtonHelp(BTN_DOWN, "Move Down", "Move the selection to the next field.");
    addButtonHelp(BTN_LEFT, "Move Left", "Move the selection to the previous field.");
    addButtonHelp(BTN_RIGHT, "Move Right", "Move the selection to the next field.");
    addButtonHelp(BTN_BACK, "Back", "Return to the signal controller screen.");
  }

  /** Draws the help box for the first region under the (design-space) cursor, if any. */
  private void drawTooltips(int mx, int my) {
    for (Help h : helps) {
      if (mx >= h.x && mx <= h.x + h.w && my >= h.y && my <= h.y + h.h) {
        drawTip(mx, my, h.lines);
        return;
      }
    }
  }

  private void drawTip(int mx, int my, String[] lines) {
    int textW = 0;
    for (String line : lines) {
      textW = Math.max(textW, fontRenderer.getStringWidth(line));
    }
    int boxW = textW + 8;
    int boxH = lines.length * 10 + 4;
    int x = mx + 10;
    int y = my + 8;
    if (x + boxW > left + W - 2) {
      x = mx - 10 - boxW;
    }
    if (x < left + 2) {
      x = left + 2;
    }
    if (y + boxH > top + H - 2) {
      y = (top + H - 2) - boxH;
    }
    if (y < top + 2) {
      y = top + 2;
    }
    drawRect(x - 1, y - 1, x + boxW + 1, y + boxH + 1, 0xF00A0F0A);
    drawRect(x - 1, y - 1, x + boxW + 1, y, COLOR_AMBER_DIM);
    drawRect(x - 1, y + boxH, x + boxW + 1, y + boxH + 1, COLOR_AMBER_DIM);
    drawRect(x - 1, y - 1, x, y + boxH + 1, COLOR_AMBER_DIM);
    drawRect(x + boxW, y - 1, x + boxW + 1, y + boxH + 1, COLOR_AMBER_DIM);
    for (int i = 0; i < lines.length; i++) {
      fontRenderer.drawString(lines[i], x + 4, y + 3 + i * 10,
          i == 0 ? COLOR_AMBER_HEAD : COLOR_AMBER);
    }
  }

  private String trim(String s, int maxPx) {
    if (s == null) {
      return "";
    }
    while (s.length() > 0 && fontRenderer.getStringWidth(s) > maxPx) {
      s = s.substring(0, s.length() - 1);
    }
    return s;
  }

  // endregion
}

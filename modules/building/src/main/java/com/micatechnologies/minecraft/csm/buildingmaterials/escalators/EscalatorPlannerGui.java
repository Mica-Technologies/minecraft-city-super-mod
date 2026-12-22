package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import com.micatechnologies.minecraft.csm.buildingmaterials.CsmBuilding;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Balustrade;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Finish;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Kind;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Speed;
import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorOptions.Trim;
import java.io.IOException;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The Escalator Planner's screen: ten choices (the slope shown for escalators only), a status line that plans and checks the run
 * against the client's world as the choices change, and Preview (outline the run in the world)
 * and Build (ask the server, which checks it all again). The choices are remembered for the next
 * run planned this session.
 *
 * @version 1.0
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class EscalatorPlannerGui extends GuiScreen {

  private static final int BTN_KIND = 0;
  private static final int BTN_SLOPE = 1;
  private static final int BTN_WIDTH = 2;
  private static final int BTN_LANE = 3;
  private static final int BTN_DIRECTION = 4;
  private static final int BTN_SPEED = 5;
  private static final int BTN_REDSTONE = 6;
  private static final int BTN_BALUSTRADE = 7;
  private static final int BTN_FINISH = 8;
  private static final int BTN_TRIM = 9;
  private static final int CHOICES = 10;
  private static final int ROWS = CHOICES / 2;
  private static final int BTN_PREVIEW = 10;
  private static final int BTN_BUILD = 11;
  private static final int BTN_CANCEL = 12;

  private static final int W = 150;
  private static final int H = 20;
  private static final int GAP = 24;

  /** The last choices made, kept for the next run. */
  private static EscalatorOptions remembered = EscalatorOptions.DEFAULT;

  /** A cell of the built run whose settings this changes, or null for a run to build. */
  @Nullable
  private final BlockPos cell;
  /** The built run's settings as they were when the screen opened. */
  @Nullable
  private final EscalatorOptions before;
  private final BlockPos first;
  private final BlockPos second;
  private EscalatorOptions options;
  private final GuiButton[] choice = new GuiButton[CHOICES];
  private GuiButton build;
  private RunPlan plan;
  private RunPlan.Problem problem;

  /** The settings of a built run. */
  public EscalatorPlannerGui(BlockPos cell, TileEntityEscalatorCell run) {
    this.cell = cell;
    this.before = run.options();
    this.first = run.low();
    this.second = run.high();
    this.options = before;
  }

  public EscalatorPlannerGui(BlockPos first, BlockPos second) {
    this.cell = null;
    this.before = null;
    this.first = first;
    this.second = second;
    this.options = guess(first, second, remembered).normalised();
  }

  /** Where the first row of choices starts. */
  private int top() {
    return height / 2 - GAP * 3 - 10;
  }

  /** Level landings are a walkway; landings at different heights are not. */
  private static EscalatorOptions guess(BlockPos a, BlockPos b, EscalatorOptions o) {
    if (a.getY() == b.getY()) {
      return o.withKind(Kind.WALKWAY);
    }
    return o.kind() == Kind.WALKWAY ? o.withKind(Kind.ESCALATOR) : o;
  }

  @Override
  public void initGui() {
    buttonList.clear();
    int left = width / 2 - W - 4;
    int right = width / 2 + 4;
    int y = top();
    for (int i = 0; i < CHOICES; i++) {
      choice[i] = new GuiButton(i, i % 2 == 0 ? left : right, y + (i / 2) * GAP, W, H, "");
      buttonList.add(choice[i]);
    }
    int by = y + ROWS * GAP + 28;
    int bw = (2 * W + 8 - 8) / 3;
    if (cell != null) {
      build = new GuiButton(BTN_BUILD, left, by, W, H, I18n.format("gui.csm.escalator.apply"));
      buttonList.add(build);
      buttonList.add(new GuiButton(BTN_CANCEL, right, by, W, H, I18n.format("gui.cancel")));
      refresh();
      return;
    }
    buttonList.add(new GuiButton(BTN_PREVIEW, left, by, bw, H,
        I18n.format("gui.csm.escalator.preview")));
    build = new GuiButton(BTN_BUILD, left + bw + 4, by, bw, H,
        I18n.format("gui.csm.escalator.build"));
    buttonList.add(build);
    buttonList.add(new GuiButton(BTN_CANCEL, left + 2 * (bw + 4), by, bw, H,
        I18n.format("gui.cancel")));
    refresh();
  }

  private static String line(String key, String value) {
    return I18n.format("gui.csm.escalator." + key) + ": "
        + I18n.format("gui.csm.escalator." + key + "." + value);
  }

  private void refresh() {
    boolean level = options.kind() == Kind.WALKWAY;
    choice[BTN_KIND].displayString = line("type", options.kind().key());
    choice[BTN_SLOPE].displayString = line("slope", options.steep() ? "steep" : "normal");
    choice[BTN_SLOPE].visible = options.kind() == Kind.ESCALATOR;
    choice[BTN_SPEED].displayString = line("speed", options.speed().key());
    choice[BTN_WIDTH].displayString = line("width", options.twoLanes() ? "2" : "1");
    choice[BTN_LANE].displayString = line("lane", options.laneLeft() ? "left" : "right");
    choice[BTN_LANE].enabled = options.twoLanes();
    choice[BTN_DIRECTION].displayString = line("direction",
        (options.runsDown() ? "down" : "up") + (level ? "_level" : ""));
    choice[BTN_REDSTONE].displayString = line("redstone",
        options.redstoneReverses() ? "reverse" : "stop");
    choice[BTN_BALUSTRADE].displayString = line("balustrade", options.balustrade().key());
    choice[BTN_FINISH].displayString = line("finish", options.finish().key());
    choice[BTN_TRIM].displayString = line("trim", options.trim().key());
    if (cell != null) {
      // where a built run's cells are is fixed
      choice[BTN_KIND].enabled = false;
      choice[BTN_SLOPE].enabled = false;
      choice[BTN_WIDTH].enabled = false;
      choice[BTN_LANE].enabled = false;
      build.enabled = !options.equals(before);
      return;
    }
    plan = EscalatorPlanner.plan(first, second, options);
    problem = EscalatorPlanner.check(plan, clientProbe());
    if (problem == null && !mc.player.capabilities.isCreativeMode) {
      int need = plan.cells().size();
      int have = EscalatorRuns.modulesCarried(mc.player);
      if (have < need) {
        problem = new RunPlan.Problem("csm.escalator.err.modules", null, need, have);
      }
    }
    build.enabled = problem == null;
  }

  /** The client's view of the world: what it has loaded, and what the player may edit. */
  private EscalatorPlanner.Probe clientProbe() {
    World world = mc.world;
    EntityPlayer player = mc.player;
    ItemStack held = ItemEscalatorPlanner.held(player);
    return new EscalatorPlanner.Probe() {
      @Override
      public EscalatorPlanner.Space space(BlockPos pos) {
        return EscalatorRuns.classify(world, pos);
      }

      @Override
      public boolean mayEdit(BlockPos pos) {
        return player.canPlayerEdit(pos, EnumFacing.UP, held);
      }
    };
  }

  /** The next speed on the screen's cycle that this kind of run may have. */
  private static Speed nextSpeed(EscalatorOptions o) {
    Speed[] order = Speed.ORDER;
    int at = 0;
    for (int i = 0; i < order.length; i++) {
      if (order[i] == o.speed()) {
        at = i;
      }
    }
    for (int step = 1; step <= order.length; step++) {
      Speed s = order[(at + step) % order.length];
      if (s.allowedFor(o.kind())) {
        return s;
      }
    }
    return Speed.NORMAL;
  }

  private static <T extends Enum<T>> T next(T value, T[] values) {
    return values[(value.ordinal() + 1) % values.length];
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    switch (button.id) {
      case BTN_KIND:
        options = options.withKind(next(options.kind(), Kind.values())).normalised();
        break;
      case BTN_SLOPE:
        options = options.withSteep(!options.steep());
        break;
      case BTN_SPEED:
        options = options.withSpeed(nextSpeed(options));
        break;
      case BTN_WIDTH:
        options = options.withTwoLanes(!options.twoLanes());
        break;
      case BTN_LANE:
        options = options.withLaneLeft(!options.laneLeft());
        break;
      case BTN_DIRECTION:
        options = options.withRunsDown(!options.runsDown());
        break;
      case BTN_REDSTONE:
        options = options.withRedstoneReverses(!options.redstoneReverses());
        break;
      case BTN_BALUSTRADE:
        options = options.withBalustrade(next(options.balustrade(), Balustrade.values()));
        break;
      case BTN_FINISH:
        options = options.withFinish(next(options.finish(), Finish.values()));
        break;
      case BTN_TRIM:
        options = options.withTrim(next(options.trim(), Trim.values()));
        break;
      case BTN_PREVIEW:
        remembered = options;
        EscalatorPreview.show(plan, problem);
        mc.displayGuiScreen(null);
        return;
      case BTN_BUILD:
        if (cell != null) {
          CsmBuilding.NETWORK.sendToServer(new EscalatorChangePacket(cell, options));
          mc.displayGuiScreen(null);
          return;
        }
        remembered = options;
        CsmBuilding.NETWORK.sendToServer(new EscalatorBuildPacket(first, second, options));
        EscalatorClient.forget();
        mc.displayGuiScreen(null);
        return;
      case BTN_CANCEL:
        if (cell == null) {
          remembered = options;
        }
        mc.displayGuiScreen(null);
        return;
      default:
        return;
    }
    if (cell == null) {
      remembered = options;   // a built run's settings are its own, not the next run's
    }
    refresh();
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    int top = top();
    drawCenteredString(fontRenderer, I18n.format("gui.csm.escalator." + (cell != null ? "settings" : "title")), width / 2,
        top - 24, 0xFFFFFF);
    drawCenteredString(fontRenderer, I18n.format("gui.csm.escalator.landings",
        EscalatorPlanner.fmt(first), EscalatorPlanner.fmt(second)), width / 2, top - 12,
        0xA0A0A0);
    String status;
    int colour;
    if (cell != null) {
      status = I18n.format("gui.csm.escalator.fixed");
      colour = 0xA0A0A0;
    } else if (problem != null) {
      status = I18n.format(problem.key, problem.args);
      colour = 0xFF6060;
    } else {
      status = I18n.format("csm.escalator.ready",
          I18n.format("gui.csm.escalator.type." + options.kind().key()), plan.length() + 1,
          plan.rise(), plan.cells().size());
      colour = 0x60FF60;
    }
    int sy = top + ROWS * GAP + 6;
    for (String l : fontRenderer.listFormattedStringToWidth(status, 2 * W + 8)) {
      drawCenteredString(fontRenderer, l, width / 2, sy, colour);
      sy += 10;
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

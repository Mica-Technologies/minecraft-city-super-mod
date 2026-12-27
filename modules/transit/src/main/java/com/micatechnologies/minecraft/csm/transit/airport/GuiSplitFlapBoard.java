package com.micatechnologies.minecraft.csm.transit.airport;

import com.micatechnologies.minecraft.csm.transit.CsmTransit;
import com.micatechnologies.minecraft.csm.transit.panel.CellPanel;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * The split-flap board's editor: its letters' colour, its frame, a gate board's gate, and rows
 * of its own, a field a row of flaps, {@value #PAGE} rows to a page. Leaving every row empty
 * gives the board back to the flight schedule. Saving sends {@link SplitFlapBoardPacket}.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class GuiSplitFlapBoard extends GuiScreen {

  private static final int W = 340;
  private static final int PAGE = 6;
  private static final int CAPTION = 0xA0A0A0;

  private static final int ID_LETTERS = 0;
  private static final int ID_FRAME = 1;
  private static final int ID_PREV = 2;
  private static final int ID_NEXT = 3;
  private static final int ID_CLEAR = 4;
  private static final int ID_SAVE = 5;
  private static final int ID_CANCEL = 6;

  private final BlockPos pos;
  private final boolean gateBoard;
  private final String[] rows;
  private final int cols;
  private boolean yellow;
  private int frame;
  private final int gate;
  private int page;

  private GuiButton lettersButton;
  private GuiButton frameButton;
  private GuiButton prevButton;
  private GuiButton nextButton;
  private GuiTextField gateField;
  private final GuiTextField[] fields = new GuiTextField[PAGE];

  /**
   * An editor for a board.
   *
   * @param te the board's controller
   */
  public GuiSplitFlapBoard(TileEntitySplitFlapBoard te) {
    this.pos = te.getPos();
    this.gateBoard = te.getKind() == SplitFlapText.GATE;
    this.yellow = te.isYellow();
    this.frame = te.getFrame();
    this.gate = te.getGate();
    int width = 1;
    int height = 1;
    IBlockState state = te.getWorld().getBlockState(pos);
    if (state.getBlock() instanceof BlockSplitFlapBoard) {
      width = CellPanel.widthFrom(te.getWorld(), pos, state.getBlock(),
          state.getValue(BlockSplitFlapBoard.FACING), BlockSplitFlapBoard.MAX_WIDTH);
      height = gateBoard ? 1 : CellPanel.heightFrom(te.getWorld(), pos, state.getBlock(),
          state.getValue(BlockSplitFlapBoard.FACING), BlockSplitFlapBoard.MAX_HEIGHT);
    }
    this.cols = SplitFlapText.cols(width);
    // every row the board has, and any kept from when it was taller
    this.rows = new String[Math.max(SplitFlapText.rows(te.getKind(), height),
        te.getRows().size())];
    for (int i = 0; i < rows.length; i++) {
      rows[i] = i < te.getRows().size() ? te.getRows().get(i) : "";
    }
  }

  private int left() {
    return (width - W) / 2;
  }

  private int top() {
    return Math.max(16, (height - 216) / 2);
  }

  private int rowsTop() {
    return top() + 62;
  }

  private int pages() {
    return Math.max(1, (rows.length + PAGE - 1) / PAGE);
  }

  @Override
  public void initGui() {
    // the window was resized: keep what has been typed so far
    String gateText = FlightSchedule.gateName(gate);
    if (gateField != null) {
      store();
      gateText = gateField.getText();
    }
    buttonList.clear();
    Keyboard.enableRepeatEvents(true);
    int x = left();
    int y = top();
    lettersButton = new GuiButton(ID_LETTERS, x, y, 110, 20, "");
    frameButton = new GuiButton(ID_FRAME, x + 114, y, 110, 20, "");
    buttonList.add(lettersButton);
    buttonList.add(frameButton);
    gateField = new GuiTextField(0, fontRenderer, x + 290, y, 50, 20);
    gateField.setMaxStringLength(3);
    gateField.setText(gateText);
    for (int i = 0; i < PAGE; i++) {
      fields[i] = new GuiTextField(0, fontRenderer, x + 16, rowsTop() + i * 22, W - 16, 20);
      fields[i].setMaxStringLength(TileEntitySplitFlapBoard.MAX_ROW_LENGTH);
    }
    int y2 = rowsTop() + PAGE * 22 + 2;
    prevButton = new GuiButton(ID_PREV, x, y2, 20, 20, "<");
    nextButton = new GuiButton(ID_NEXT, x + 24, y2, 20, 20, ">");
    buttonList.add(prevButton);
    buttonList.add(nextButton);
    buttonList.add(new GuiButton(ID_CLEAR, x + 48, y2, 80, 20,
        I18n.format("csm.transit.split_flap.clear")));
    buttonList.add(new GuiButton(ID_SAVE, x + W - 164, y2, 80, 20,
        I18n.format("csm.transit.split_flap.save")));
    buttonList.add(new GuiButton(ID_CANCEL, x + W - 80, y2, 80, 20,
        I18n.format("gui.cancel")));
    load();
    fields[0].setFocused(true);
    labels();
  }

  /** Puts the page's rows in the fields. */
  private void load() {
    for (int i = 0; i < PAGE; i++) {
      int row = page * PAGE + i;
      fields[i].setText(row < rows.length ? rows[row] : "");
      fields[i].setCursorPositionZero();
    }
  }

  /** Keeps what the fields say. */
  private void store() {
    for (int i = 0; i < PAGE; i++) {
      int row = page * PAGE + i;
      if (row < rows.length) {
        rows[row] = fields[i].getText().toUpperCase(Locale.ROOT);
      }
    }
  }

  private void labels() {
    lettersButton.displayString = I18n.format("csm.transit.split_flap.letters",
        I18n.format(yellow ? "csm.transit.split_flap.letters.yellow"
            : "csm.transit.split_flap.letters.white"));
    frameButton.displayString = I18n.format("csm.transit.split_flap.frame",
        I18n.format("csm.transit.split_flap.frame." + frame));
    prevButton.enabled = page > 0;
    nextButton.enabled = page < pages() - 1;
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
  }

  @Override
  protected void actionPerformed(GuiButton button) throws IOException {
    switch (button.id) {
      case ID_LETTERS:
        yellow = !yellow;
        break;
      case ID_FRAME:
        frame = (frame + 1) % 3;
        break;
      case ID_PREV:
      case ID_NEXT:
        store();
        page = Math.max(0, Math.min(pages() - 1, page + (button.id == ID_NEXT ? 1 : -1)));
        load();
        break;
      case ID_CLEAR:
        for (int i = 0; i < rows.length; i++) {
          rows[i] = "";
        }
        load();
        break;
      case ID_SAVE:
        save();
        mc.displayGuiScreen(null);
        return;
      case ID_CANCEL:
        mc.displayGuiScreen(null);
        return;
      default:
        return;
    }
    labels();
  }

  private void save() {
    store();
    List<String> out = new ArrayList<>();
    for (int i = 0; i < rows.length && i < TileEntitySplitFlapBoard.MAX_ROWS; i++) {
      out.add(rows[i]);
    }
    CsmTransit.NETWORK.sendToServer(new SplitFlapBoardPacket(pos, out, yellow, frame,
        gateBoard ? parseGate(gateField.getText(), gate) : gate));
  }

  /**
   * A gate as typed, "B12", to its number, as {@link FlightSchedule#gateValue} counts.
   *
   * @param text     what was typed
   * @param fallback the gate to keep if that is no gate
   *
   * @return 1 to 80
   */
  static int parseGate(String text, int fallback) {
    String s = text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    if (s.length() < 2) {
      return fallback;
    }
    int letter = FlightSchedule.GATE_LETTERS.indexOf(s.charAt(0));
    try {
      int number = Integer.parseInt(s.substring(1));
      if (letter < 0 || number < 1 || number > FlightSchedule.GATE_NUMBERS) {
        return fallback;
      }
      return letter * FlightSchedule.GATE_NUMBERS + number;
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_TAB) {
      int focused = -1;
      for (int i = 0; i < PAGE; i++) {
        if (fields[i].isFocused()) {
          focused = i;
        }
      }
      int next = (focused + (isShiftKeyDown() ? PAGE - 1 : 1)) % PAGE;
      for (int i = 0; i < PAGE; i++) {
        fields[i].setFocused(i == next);
      }
      gateField.setFocused(false);
      return;
    }
    if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
      save();
      mc.displayGuiScreen(null);
      return;
    }
    if (gateBoard && gateField.textboxKeyTyped(typedChar, keyCode)) {
      return;
    }
    for (GuiTextField field : fields) {
      if (field.textboxKeyTyped(typedChar, keyCode)) {
        return;
      }
    }
    super.keyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    super.mouseClicked(mouseX, mouseY, mouseButton);
    if (gateBoard) {
      gateField.mouseClicked(mouseX, mouseY, mouseButton);
    }
    for (int i = 0; i < PAGE; i++) {
      if (page * PAGE + i < rows.length) {
        fields[i].mouseClicked(mouseX, mouseY, mouseButton);
      }
    }
  }

  @Override
  public void updateScreen() {
    super.updateScreen();
    gateField.updateCursorCounter();
    for (GuiTextField field : fields) {
      field.updateCursorCounter();
    }
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    int x = left();
    int y = top();
    drawCenteredString(fontRenderer, I18n.format("csm.transit.split_flap.title"), width / 2,
        y - 12, 0xFFFFFF);
    if (gateBoard) {
      String label = I18n.format("csm.transit.split_flap.gate");
      drawString(fontRenderer, label, x + 286 - fontRenderer.getStringWidth(label), y + 6,
          CAPTION);
      gateField.drawTextBox();
    }
    int first = page * PAGE;
    int last = Math.min(rows.length, first + PAGE);
    drawString(fontRenderer, I18n.format("csm.transit.split_flap.rows", first + 1, last,
        rows.length), x, rowsTop() - 12, CAPTION);
    for (int i = 0; i < PAGE; i++) {
      int row = first + i;
      if (row >= rows.length) {
        continue;
      }
      drawString(fontRenderer, Integer.toString(row + 1), x, rowsTop() + i * 22 + 6, CAPTION);
      fields[i].drawTextBox();
      // a row longer than the board is wide is cut off at its last flap
      int over = fields[i].getText().length() - cols;
      if (over > 0) {
        drawString(fontRenderer, "+" + over, x + W + 4, rowsTop() + i * 22 + 6, 0xFF6050);
      }
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

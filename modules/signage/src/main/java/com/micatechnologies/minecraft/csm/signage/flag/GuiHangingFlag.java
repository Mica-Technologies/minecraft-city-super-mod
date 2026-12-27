package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.signage.CsmSignage;
import java.io.IOException;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

/**
 * The hanging flag's editor: a searchable list of the presets on the left, the flag as it will
 * hang on the right, and under it a line for a custom design, which wins over the preset while
 * it is a design. Save sends both to the server.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class GuiHangingFlag extends GuiScreen {

  private static final int GUI_WIDTH = 340;
  private static final int GUI_HEIGHT = 226;
  private static final int LIST_ROWS = 7;
  private static final int ROW_HEIGHT = 18;
  private static final int LIST_WIDTH = 170;

  private static final int ID_SAVE = 0;
  private static final int ID_CANCEL = 1;
  private static final int ID_PREV = 2;
  private static final int ID_NEXT = 3;
  private static final int ID_ROW = 100;

  private final BlockPos pos;
  private String preset;
  private String custom;
  private String searchText = "";

  private GuiTextField search;
  private GuiTextField design;
  private List<FlagCatalogue.Flag> found;
  private int page;
  private int left;
  private int top;

  public GuiHangingFlag(TileEntityHangingFlag te) {
    this.pos = te.getPos();
    this.preset = te.getPreset();
    this.custom = te.getCustom();
  }

  @Override
  public void initGui() {
    Keyboard.enableRepeatEvents(true);
    left = (width - GUI_WIDTH) / 2;
    top = (height - GUI_HEIGHT) / 2;
    search = new GuiTextField(10, fontRenderer, left + 10, top + 24, LIST_WIDTH - 2, 14);
    search.setMaxStringLength(32);
    search.setText(searchText);
    search.setFocused(true);
    design = new GuiTextField(11, fontRenderer, left + 10, top + 204, GUI_WIDTH - 130, 14);
    design.setMaxStringLength(FlagDesign.MAX_LENGTH);
    design.setText(custom);
    refresh();
  }

  @Override
  public void onGuiClosed() {
    Keyboard.enableRepeatEvents(false);
  }

  /** Rebuilds the list's buttons for the search text and the page. */
  private void refresh() {
    found = FlagCatalogue.get().search(searchText);
    int pages = Math.max(1, (found.size() + LIST_ROWS - 1) / LIST_ROWS);
    page = Math.max(0, Math.min(page, pages - 1));
    buttonList.clear();
    for (int i = 0; i < LIST_ROWS; i++) {
      int index = page * LIST_ROWS + i;
      if (index >= found.size()) {
        break;
      }
      FlagCatalogue.Flag flag = found.get(index);
      String label = fontRenderer.trimStringToWidth(flag.name, LIST_WIDTH - 34);
      GuiButton row = new GuiButton(ID_ROW + i, left + 9, top + 42 + i * ROW_HEIGHT, LIST_WIDTH,
          ROW_HEIGHT, flag.id.equals(preset) ? "\u00a7a\u00bb " + label + " \u00ab" : label);
      buttonList.add(row);
    }
    int navY = top + 42 + LIST_ROWS * ROW_HEIGHT + 2;
    GuiButton prev = new GuiButton(ID_PREV, left + 9, navY, 20, 14, "<");
    GuiButton next = new GuiButton(ID_NEXT, left + 9 + LIST_WIDTH - 20, navY, 20, 14, ">");
    prev.enabled = page > 0;
    next.enabled = page < pages - 1;
    buttonList.add(prev);
    buttonList.add(next);
    buttonList.add(new GuiButton(ID_SAVE, left + GUI_WIDTH - 114, top + 201, 50, 20,
        I18n.format("csm.flag.save")));
    buttonList.add(new GuiButton(ID_CANCEL, left + GUI_WIDTH - 60, top + 201, 50, 20,
        I18n.format("gui.cancel")));
  }

  @Override
  protected void actionPerformed(GuiButton button) {
    if (button.id == ID_SAVE) {
      String text = design.getText().trim();
      CsmSignage.NETWORK.sendToServer(new HangingFlagPacket(pos, preset,
          FlagDesign.problem(text) == null ? text : ""));
      mc.displayGuiScreen(null);
    } else if (button.id == ID_CANCEL) {
      mc.displayGuiScreen(null);
    } else if (button.id == ID_PREV || button.id == ID_NEXT) {
      page += button.id == ID_PREV ? -1 : 1;
      refresh();
    } else if (button.id >= ID_ROW) {
      int index = page * LIST_ROWS + button.id - ID_ROW;
      if (index < found.size()) {
        preset = found.get(index).id;
        // choosing a flag is choosing it over the design
        custom = "";
        design.setText(custom);
        refresh();
      }
    }
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (keyCode == Keyboard.KEY_TAB) {
      boolean toDesign = search.isFocused();
      search.setFocused(!toDesign);
      design.setFocused(toDesign);
      return;
    }
    if (search.textboxKeyTyped(typedChar, keyCode)) {
      if (!search.getText().equals(searchText)) {
        searchText = search.getText();
        page = 0;
        refresh();
      }
      return;
    }
    if (design.textboxKeyTyped(typedChar, keyCode)) {
      // Kept here too: the text box is made again when the window changes size.
      custom = design.getText();
      return;
    }
    super.keyTyped(typedChar, keyCode);
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    super.mouseClicked(mouseX, mouseY, mouseButton);
    search.mouseClicked(mouseX, mouseY, mouseButton);
    design.mouseClicked(mouseX, mouseY, mouseButton);
  }

  @Override
  public void updateScreen() {
    search.updateCursorCounter();
    design.updateCursorCounter();
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    drawRect(left, top, left + GUI_WIDTH, top + GUI_HEIGHT, 0xE0101418);
    drawRect(left, top, left + GUI_WIDTH, top + 16, 0xFF24303C);
    fontRenderer.drawString(I18n.format("csm.flag.title"), left + 8, top + 4, 0xFFFFFF);
    if (search.getText().isEmpty() && !search.isFocused()) {
      fontRenderer.drawString(I18n.format("csm.flag.search"), left + 14, top + 27, 0x707880);
    }
    search.drawTextBox();
    int pages = Math.max(1, (found.size() + LIST_ROWS - 1) / LIST_ROWS);
    String count = found.isEmpty() ? I18n.format("csm.flag.none")
        : I18n.format("csm.flag.page", page + 1, pages);
    drawCenteredString(fontRenderer, count, left + 9 + LIST_WIDTH / 2,
        top + 45 + LIST_ROWS * ROW_HEIGHT, 0xA0A8B0);

    String text = design.getText().trim();
    String problem = FlagDesign.problem(text);
    FlagDesign custom = problem == null ? FlagDesign.parse(text) : null;
    FlagCatalogue.Flag flag = FlagCatalogue.get().orDefault(preset);

    // the flag as it will hang: 3 to 5, under a rod
    int pw = 81;
    int ph = 135;
    int px = left + LIST_WIDTH + 20 + (GUI_WIDTH - LIST_WIDTH - 30 - pw) / 2;
    int py = top + 30;
    drawRect(px - 8, py - 5, px + pw + 8, py - 2, 0xFF4A4D52);
    GlStateManager.color(1f, 1f, 1f, 1f);
    float[] uv = custom != null ? FlagTextures.bindCustom(custom)
        : FlagTextures.bindPreset(flag.id);
    Tessellator tess = Tessellator.getInstance();
    BufferBuilder buf = tess.getBuffer();
    buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
    buf.pos(px, py + ph, zLevel).tex(uv[0], uv[3]).endVertex();
    buf.pos(px + pw, py + ph, zLevel).tex(uv[2], uv[3]).endVertex();
    buf.pos(px + pw, py, zLevel).tex(uv[2], uv[1]).endVertex();
    buf.pos(px, py, zLevel).tex(uv[0], uv[1]).endVertex();
    tess.draw();
    drawCenteredString(fontRenderer, custom != null ? custom.text().length() > 28
            ? custom.text().substring(0, 27) + "..." : custom.text() : flag.name + " (" + flag.id + ")",
        px + pw / 2, py + ph + 5, 0xFFFFFF);

    // What is wrong with the design takes the heading's place: there is no room for both
    boolean bad = problem != null && !text.isEmpty();
    fontRenderer.drawString(fontRenderer.trimStringToWidth(bad
        ? I18n.format("csm.flag.custom.bad", problem) : I18n.format("csm.flag.custom"),
        GUI_WIDTH - 20), left + 10, top + 192, bad ? 0xFF7060 : 0xA0A8B0);
    design.drawTextBox();
    if (text.isEmpty() && !design.isFocused()) {
      fontRenderer.drawString(I18n.format("csm.flag.custom.hint"), left + 14, top + 207,
          0x707880);
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
  }
}

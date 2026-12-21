package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.transit.CsmTransit;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.ParametersAreNonnullByDefault;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/**
 * A diverter's or screening machine's filter. The top row holds its entries (click one to take
 * it out; the button under it says how it matches: the item, its ore dictionary names, or its
 * mod); below is the player's own inventory, and clicking an item there adds it. The button at
 * the top sets which side matching items leave by. Sent when the screen closes
 * ({@link ConveyorFilterPacket}); the filter is a list of item kinds, nothing is taken from the
 * player.
 *
 * @since 2026.12
 */
public class GuiConveyorFilter extends GuiScreen {

  private static final int PANEL_W = 200;
  private static final int PANEL_H = 196;
  private static final int CELL = 20;
  private static final int COLOR_PANEL = 0xFF263043;
  private static final int COLOR_HEADER = 0xFF1F2A3D;
  private static final int COLOR_SLOT = 0xFF3A4660;
  private static final int COLOR_TEXT = 0xFFE2EBFF;
  private static final int COLOR_DIM = 0xFFB8C0D0;

  private static final int BTN_SIDE = 1;
  private static final int BTN_DONE = 2;
  private static final int BTN_MODE = 100;

  private static final class Row {

    ConveyorFilter.Mode mode;
    final ItemStack icon;
    final int meta;

    Row(ConveyorFilter.Mode mode, ItemStack icon, int meta) {
      this.mode = mode;
      this.icon = icon;
      this.meta = meta;
    }
  }

  private final BlockPos pos;
  private final boolean screening;
  private final List<Row> rows = new ArrayList<>();
  private boolean right;

  public GuiConveyorFilter(TileEntityConveyorRouter te, boolean screening) {
    this.pos = te.getPos();
    this.screening = screening;
    this.right = te.getDiverter().isDivertRight();
    for (ConveyorFilter.Entry e : te.getDiverter().getFilter().getEntries()) {
      Item item = Item.REGISTRY.getObject(new ResourceLocation(e.item.itemId));
      if (item != null) {
        rows.add(new Row(e.mode, new ItemStack(item, 1,
            e.item.meta == ConveyorFilter.ANY_META ? 0 : e.item.meta), e.item.meta));
      }
    }
  }

  private int left() {
    return (width - PANEL_W) / 2;
  }

  private int top() {
    return (height - PANEL_H) / 2;
  }

  @Override
  public void initGui() {
    buttonList.clear();
    int x = left();
    int y = top();
    buttonList.add(new GuiButton(BTN_SIDE, x + 10, y + 26, PANEL_W - 20, 20, sideLabel()));
    for (int i = 0; i < rows.size(); i++) {
      buttonList.add(new GuiButton(BTN_MODE + i, x + 10 + i * CELL, y + 72, CELL - 1, 12,
          modeLetter(rows.get(i).mode)));
    }
    buttonList.add(new GuiButton(BTN_DONE, x + (PANEL_W - 80) / 2, y + PANEL_H - 24, 80, 20,
        I18n.format("gui.done")));
  }

  private String sideLabel() {
    return I18n.format(right ? "csm.conveyor.filter.right" : "csm.conveyor.filter.left");
  }

  private static String modeLetter(ConveyorFilter.Mode mode) {
    return I18n.format("csm.conveyor.filter.mode." + mode.name().toLowerCase(
        java.util.Locale.ROOT));
  }

  @Override
  public void drawScreen(int mouseX, int mouseY, float partialTicks) {
    drawDefaultBackground();
    int x = left();
    int y = top();
    drawRect(x, y, x + PANEL_W, y + PANEL_H, COLOR_PANEL);
    drawRect(x, y, x + PANEL_W, y + 22, COLOR_HEADER);
    fontRenderer.drawString(I18n.format(screening ? "csm.conveyor.filter.screening"
        : "csm.conveyor.filter.title"), x + 8, y + 7, COLOR_TEXT);
    for (int i = 0; i < ConveyorFilter.MAX_ENTRIES; i++) {
      drawRect(x + 10 + i * CELL, y + 52, x + 10 + i * CELL + 18, y + 70, COLOR_SLOT);
    }
    String hint = I18n.format(rows.isEmpty() ? "csm.conveyor.filter.empty"
        : "csm.conveyor.filter.hint");
    fontRenderer.drawString(hint, x + 10, y + 90, COLOR_DIM);
    int invY = y + 104;
    for (int i = 0; i < 36; i++) {
      int sx = x + 10 + (i % 9) * CELL;
      int sy = invY + (i / 9) * 18;
      drawRect(sx, sy, sx + 18, sy + 17, COLOR_SLOT);
    }
    super.drawScreen(mouseX, mouseY, partialTicks);
    RenderHelper.enableGUIStandardItemLighting();
    GlStateManager.enableDepth();
    ItemStack hovered = ItemStack.EMPTY;
    for (int i = 0; i < rows.size(); i++) {
      int sx = x + 11 + i * CELL;
      itemRender.renderItemAndEffectIntoGUI(rows.get(i).icon, sx, y + 53);
      if (inside(mouseX, mouseY, sx - 1, y + 52)) {
        hovered = rows.get(i).icon;
      }
    }
    List<ItemStack> inv = mc.player.inventory.mainInventory;
    for (int i = 0; i < 36 && i < inv.size(); i++) {
      ItemStack s = inv.get(i);
      if (!s.isEmpty()) {
        int sx = x + 11 + (i % 9) * CELL;
        int sy = invY + 1 + (i / 9) * 18;
        itemRender.renderItemAndEffectIntoGUI(s, sx, sy);
        if (inside(mouseX, mouseY, sx - 1, sy - 1)) {
          hovered = s;
        }
      }
    }
    RenderHelper.disableStandardItemLighting();
    if (!hovered.isEmpty()) {
      renderToolTip(hovered, mouseX, mouseY);
    }
  }

  private static boolean inside(int mx, int my, int x, int y) {
    return mx >= x && mx < x + 18 && my >= y && my < y + 18;
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
    super.mouseClicked(mouseX, mouseY, button);
    int x = left();
    int y = top();
    for (int i = 0; i < rows.size(); i++) {
      if (inside(mouseX, mouseY, x + 10 + i * CELL, y + 52)) {
        rows.remove(i);
        initGui();
        return;
      }
    }
    List<ItemStack> inv = mc.player.inventory.mainInventory;
    int invY = y + 104;
    for (int i = 0; i < 36 && i < inv.size(); i++) {
      if (inside(mouseX, mouseY, x + 10 + (i % 9) * CELL, invY + (i / 9) * 18)) {
        ItemStack s = inv.get(i);
        if (!s.isEmpty() && rows.size() < ConveyorFilter.MAX_ENTRIES) {
          ItemStack icon = s.copy();
          icon.setCount(1);
          rows.add(new Row(ConveyorFilter.Mode.ITEM, icon, s.getMetadata()));
          initGui();
        }
        return;
      }
    }
  }

  @Override
  @ParametersAreNonnullByDefault
  protected void actionPerformed(GuiButton button) {
    if (button.id == BTN_SIDE) {
      right = !right;
      button.displayString = sideLabel();
    } else if (button.id == BTN_DONE) {
      mc.displayGuiScreen(null);
    } else if (button.id >= BTN_MODE && button.id - BTN_MODE < rows.size()) {
      Row row = rows.get(button.id - BTN_MODE);
      row.mode = row.mode.next();
      button.displayString = modeLetter(row.mode);
    }
  }

  @Override
  public void onGuiClosed() {
    List<ConveyorFilterPacket.Sent> sent = new ArrayList<>();
    for (Row r : rows) {
      ResourceLocation id = r.icon.getItem().getRegistryName();
      if (id != null) {
        sent.add(new ConveyorFilterPacket.Sent(r.mode.ordinal(), id.toString(), r.meta));
      }
    }
    CsmTransit.NETWORK.sendToServer(new ConveyorFilterPacket(pos, right, sent));
  }

  @Override
  public boolean doesGuiPauseGame() {
    return false;
  }
}

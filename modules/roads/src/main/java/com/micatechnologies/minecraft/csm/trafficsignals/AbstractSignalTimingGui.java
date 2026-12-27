package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

/**
 * Base of the signal controller screens with typed timings. It keeps each seconds field in line
 * with the controller while nobody is typing in it, and sends a field only when its text was
 * changed, so clicking through the fields never alters a timing.
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
abstract class AbstractSignalTimingGui extends GuiScreen {

  private static final int COLOR_TEXT = 0xFFFFFF;
  private static final int COLOR_TEXT_INVALID = 0xFF5555;

  protected final TileEntityTrafficSignalController controller;
  protected final BlockPos blockPos;

  private final List<TimingField> timingFields = new ArrayList<>();
  private TimingField focused;

  AbstractSignalTimingGui(TileEntityTrafficSignalController controller) {
    this.controller = controller;
    this.blockPos = controller.getPos();
  }

  /** A seconds field, the controller timing it shows and the setting it is sent as. */
  private static final class TimingField {

    final GuiTextField field;
    final LongSupplier ticks;
    final String paramKey;
    /** The text last taken from the controller or sent to it. */
    String syncedText = "";

    TimingField(GuiTextField field, LongSupplier ticks, String paramKey) {
      this.field = field;
      this.ticks = ticks;
      this.paramKey = paramKey;
    }

    void sync() {
      String text = SignalTimeFormat.ticksToSeconds(ticks.getAsLong());
      if (!text.equals(syncedText) || !text.equals(field.getText())) {
        field.setText(text);
        syncedText = text;
      }
    }

    boolean isChanged() {
      return !field.getText().equals(syncedText);
    }
  }

  /** Forgets the fields, for the start of {@link #initGui()}, which also runs on a resize. */
  protected final void clearTimingFields() {
    timingFields.clear();
    focused = null;
  }

  /**
   * Adds a seconds field. Tab moves between the fields in the order they were added.
   *
   * @param ticks    the timing the field shows, read from the controller
   * @param paramKey the setting name {@link SignalControllerSetValuePacketHandler} knows it by
   *
   * @return the field, for the screen to draw
   */
  protected final GuiTextField addTimingField(int x, int y, int w, int h, LongSupplier ticks,
      String paramKey) {
    GuiTextField field = new GuiTextField(0, fontRenderer, x, y, w, h);
    field.setMaxStringLength(7);
    field.setTextColor(COLOR_TEXT);
    TimingField timingField = new TimingField(field, ticks, paramKey);
    timingField.sync();
    timingFields.add(timingField);
    return field;
  }

  @Override
  public void updateScreen() {
    super.updateScreen();
    for (TimingField timingField : timingFields) {
      // The one being typed in is left alone, so it does not fight the player.
      if (timingField != focused) {
        timingField.sync();
      }
      boolean valid = SignalTimeFormat.secondsToTicks(timingField.field.getText())
          != SignalTimeFormat.INVALID;
      timingField.field.setTextColor(valid ? COLOR_TEXT : COLOR_TEXT_INVALID);
    }
  }

  @Override
  protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
    super.mouseClicked(mouseX, mouseY, mouseButton);

    commitFocused();
    for (TimingField timingField : timingFields) {
      timingField.field.mouseClicked(mouseX, mouseY, mouseButton);
      if (timingField.field.isFocused()) {
        focused = timingField;
      }
    }
  }

  @Override
  protected void keyTyped(char typedChar, int keyCode) throws IOException {
    if (focused == null) {
      super.keyTyped(typedChar, keyCode);
    } else if (keyCode == Keyboard.KEY_ESCAPE) {
      // Escape drops an unfinished edit; with nothing to drop it closes the screen as usual.
      boolean changed = focused.isChanged();
      cancelFocused();
      if (!changed) {
        super.keyTyped(typedChar, keyCode);
      }
    } else if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
      commitFocused();
    } else if (keyCode == Keyboard.KEY_TAB) {
      TimingField next =
          timingFields.get((timingFields.indexOf(focused) + 1) % timingFields.size());
      commitFocused();
      next.field.setFocused(true);
      focused = next;
    } else {
      focused.field.textboxKeyTyped(typedChar, keyCode);
    }
  }

  /** Sends the field being typed in, if its text was changed to a time, and leaves it. */
  protected final void commitFocused() {
    if (focused == null) {
      return;
    }
    if (focused.isChanged()) {
      long ticks = SignalTimeFormat.secondsToTicks(focused.field.getText());
      if (ticks != SignalTimeFormat.INVALID) {
        CsmRoads.NETWORK.sendToServer(
            new SignalControllerSetValuePacket(blockPos, focused.paramKey, ticks));
        focused.syncedText = focused.field.getText();
      }
    }
    leaveFocused();
  }

  /** Leaves the field being typed in and puts the controller's own value back in it. */
  protected final void cancelFocused() {
    if (focused != null) {
      focused.sync();
      leaveFocused();
    }
  }

  private void leaveFocused() {
    focused.field.setFocused(false);
    focused = null;
  }
}

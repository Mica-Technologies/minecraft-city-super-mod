package com.micatechnologies.minecraft.csm.codeutils;

import java.util.List;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ChatAllowedCharacters;
import org.lwjgl.input.Keyboard;

/**
 * This multi-line text field component was adapted from the publicly available version by
 * <em>Draco18s</em> on GitHub at <a
 * href="https://gist.github.com/Draco18s/2b02762b597e67a9b887aed241f25077">https://gist.github
 * .com/Draco18s/2b02762b597e67a9b887aed241f25077</a>.
 *
 * <p>The text, the cursor and every edit are in {@link WrappedTextEditor}; this class draws them and
 * turns keys and clicks into edits.</p>
 */
public class GuiMultiLineTextField extends Gui {

  private final int id;
  private final FontRenderer fontRenderer;
  private final int x, y, width, height;
  private final WrappedTextEditor editor;
  private boolean isFocused = false;
  private int viewOffset = 0; // Line offset for viewing

  public GuiMultiLineTextField(int id, FontRenderer fontRenderer, int x, int y, int width,
      int height) {
    this.id = id;
    this.fontRenderer = fontRenderer;
    this.x = x;
    this.y = y;
    this.width = width;
    this.height = height;
    this.editor = new WrappedTextEditor(width - 4, fontRenderer::getStringWidth);
  }

  public void drawTextBox() {
    if (isFocused) {
      // Background
      drawRect(this.x, this.y, this.x + this.width, this.y + this.height, 0xFF000000);

      // Text rendering starts here
      int yPos = this.y + 2; // Start a bit inside the box
      int lineCounter = 0; // Keep track of how many lines have been rendered

      List<String> lines = editor.getLines();
      int selectionStartLine = editor.lineOf(editor.getSelectionStart());
      int selectionStartColumn = editor.columnOf(editor.getSelectionStart());
      int selectionEndLine = editor.lineOf(editor.getSelectionEnd());
      int selectionEndColumn = editor.columnOf(editor.getSelectionEnd());
      int cursorLine = editor.lineOf(editor.getCursor());
      int cursorColumn = editor.columnOf(editor.getCursor());

      for (int i = viewOffset; i < lines.size(); i++) {
        String line = lines.get(i);
        int xPos = this.x + 2; // X position to start drawing the line

        if (lineCounter >= (this.height / fontRenderer.FONT_HEIGHT)) {
          break; // Stop if we've rendered enough lines to fill the text field
        }

        // Check if this line is within the selection
        if (editor.hasSelection() && i >= selectionStartLine && i <= selectionEndLine) {
          int highlightStartX = xPos;
          int highlightEndX = this.x + width - 2;

          // Adjust the start and end positions for highlighting within the line
          if (i == selectionStartLine) {
            String textBeforeSelection =
                line.substring(0, Math.min(selectionStartColumn, line.length()));
            highlightStartX += fontRenderer.getStringWidth(textBeforeSelection);
          }
          if (i == selectionEndLine) {
            String textInSelection = line.substring(0, Math.min(selectionEndColumn, line.length()));
            highlightEndX = xPos + fontRenderer.getStringWidth(textInSelection);
          }

          // Highlight background for selected text
          drawRect(highlightStartX, yPos, highlightEndX, yPos + fontRenderer.FONT_HEIGHT,
              0x80FFFFFF); // Semi-transparent white
        }

        // Draw the text
        fontRenderer.drawString(line, xPos, yPos, 0xE0E0E0);
        yPos += fontRenderer.FONT_HEIGHT; // Move Y position down for the next line
        lineCounter++;
      }

      // Improved Cursor Rendering
      if ((System.currentTimeMillis() / 500) % 2 == 0) { // Blinking effect
        if (cursorLine >= viewOffset && cursorLine < viewOffset + lineCounter) {
          String currentLineText = cursorLine < lines.size() ? lines.get(cursorLine) : "";

          // Calculate cursorX considering the special case where the cursor moves to a blank
          // line below
          int cursorX = this.x + 2; // Default starting position
          String textUpToCursor =
              currentLineText.substring(0, Math.min(cursorColumn, currentLineText.length()));
          cursorX += fontRenderer.getStringWidth(textUpToCursor);

          // Calculate cursorY to potentially move the cursor to the start of the next line if
          // it's blank
          int cursorY = this.y + 2 + (cursorLine - viewOffset) * fontRenderer.FONT_HEIGHT;

          drawRect(cursorX, cursorY, cursorX + 1, cursorY + fontRenderer.FONT_HEIGHT - 1,
              0xFFFFFFFF);
        }
      }
    }
  }

  private void copy() {
    if (editor.hasSelection()) {
      GuiScreen.setClipboardString(editor.getSelectedText());
    }
  }

  private void cut() {
    if (editor.hasSelection()) {
      copy();
      editor.insert("");
    }
  }

  private void paste() {
    String clipboardText = GuiScreen.getClipboardString();
    if (clipboardText != null && !clipboardText.isEmpty()) {
      editor.insert(clipboardText);
    }
  }

  public void textboxKeyTyped(char typedChar, int keyCode) {
    if (!isFocused) {
      return;
    }

    boolean select = GuiScreen.isShiftKeyDown();
    // GuiScreen's own tests leave out Ctrl with Alt, which is how Windows reports AltGr: on many
    // European keyboards that is how @, { and the euro sign are typed.
    if (GuiScreen.isKeyComboCtrlA(keyCode)) {
      editor.toggleSelectAll();
    } else if (GuiScreen.isKeyComboCtrlC(keyCode)) {
      copy();
    } else if (GuiScreen.isKeyComboCtrlX(keyCode)) {
      cut();
    } else if (GuiScreen.isKeyComboCtrlV(keyCode)) {
      paste();
    } else {
      switch (keyCode) {
        case Keyboard.KEY_RETURN:
          editor.insert("\n");
          break;
        case Keyboard.KEY_BACK:
          editor.backspace();
          break;
        case Keyboard.KEY_DELETE:
          editor.delete();
          break;
        case Keyboard.KEY_LEFT:
          editor.moveLeft(select);
          break;
        case Keyboard.KEY_RIGHT:
          editor.moveRight(select);
          break;
        case Keyboard.KEY_UP:
          editor.moveLines(-1, select);
          break;
        case Keyboard.KEY_DOWN:
          editor.moveLines(1, select);
          break;
        default:
          if (ChatAllowedCharacters.isAllowedCharacter(typedChar)) {
            editor.insert(String.valueOf(typedChar));
          }
          break;
      }
    }
    updateViewOffsetForCursor();
  }

  private void updateViewOffsetForCursor() {
    int cursorLine = editor.lineOf(editor.getCursor());
    int lineCount = editor.getLines().size();
    // Check if the cursor is out of view after backspacing
    int currentLineHeight = fontRenderer.FONT_HEIGHT;
    int cursorY = (cursorLine - viewOffset) * currentLineHeight;
    int maxY = this.height - currentLineHeight;

    if (cursorY < 0) {
      // Cursor is above the view, adjust the view offset immediately
      this.viewOffset = cursorLine;
    } else if (cursorY > maxY) {
      // Cursor is below the view, adjust the view offset immediately
      this.viewOffset = cursorLine - (this.height / currentLineHeight) + 1;
    }

    // Adjust view offset if lines were removed due to backspace
    if (lineCount < (this.height / currentLineHeight)) {
      this.viewOffset = 0;
    }
    if (lineCount - viewOffset < (this.height / currentLineHeight)) {
      this.viewOffset = Math.max(0, lineCount - (this.height / currentLineHeight));
    }
  }

  public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
    // isFocused = mouseX >= this.x && mouseY >= this.y && mouseX < this.x + this.width
    //     && mouseY < this.y + this.height;
    if (mouseButton == 0) {
      List<String> lines = editor.getLines();
      int lineIndex = (mouseY - y) / fontRenderer.FONT_HEIGHT + viewOffset;
      if (lineIndex >= 0 && lineIndex < lines.size()) {
        String currentLine = lines.get(lineIndex);
        int column = 0;
        for (int i = 0; i <= currentLine.length(); i++) {
          int stringWidth = fontRenderer.getStringWidth(currentLine.substring(0, i));
          if (stringWidth + 2 > mouseX - x) {
            break;
          }
          column = i;
        }
        editor.moveTo(lineIndex, column, GuiScreen.isShiftKeyDown());
      }
    }
  }

  // Add the following method to handle mouse wheel events
  public void handleMouseInput(int mouseX, int mouseY, int scrollDelta) {
    if (isFocused) {
      // Adjust the view offset based on the scroll direction
      if (scrollDelta > 0) { // Scrolling up
        if (viewOffset > 0) {
          viewOffset--;
        }
      } else if (scrollDelta < 0) { // Scrolling down
        int totalLines = editor.getLines().size();
        if (totalLines > (height / fontRenderer.FONT_HEIGHT) && viewOffset < totalLines - (height
            / fontRenderer.FONT_HEIGHT)) {
          viewOffset++;
        }
      }
    }
  }


  public String getText() {
    return editor.getText().trim();
  }

  public void setText(String text) {
    editor.setText(text);
    adjustViewOffsetForNewContent();
  }

  private void adjustViewOffsetForNewContent() {
    // Adjust viewOffset based on new content, if necessary.
    // Placeholder for logic to ensure the newly set text is properly viewable.
    viewOffset = Math.max(0, editor.getLines().size() - (height / fontRenderer.FONT_HEIGHT));
  }

  /**
   * Sets the maximum number of characters this field will accept via typing, newlines, or paste.
   * No limit by default; a caller that saves the text should set the server's own limit, so a
   * player cannot type past what is kept.
   * Existing content set through {@link #setText(String)} is not truncated.
   *
   * @param maxLength the character cap; values &le; 0 are treated as no limit
   */
  public void setMaxLength(int maxLength) {
    editor.setMaxLength(maxLength <= 0 ? Integer.MAX_VALUE : maxLength);
  }

  public void setFocused(boolean isFocused) {
    this.isFocused = true;
  }

  public boolean isFocused() {
    return true;
  }
}

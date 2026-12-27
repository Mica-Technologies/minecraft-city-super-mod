package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GuideSignRow {

  // Six: a bike destination row is arrow, bicycle, destination, fill, distance and room for a
  // travel time or for the arrow on the right.
  private static final int MAX_ELEMENTS = 6;

  private List<GuideSignElement> elements = new ArrayList<>();
  private int verticalSpacing = 0;
  private int alignment = RowAlignment.CENTER.ordinal();
  // MUTCD "EXIT ONLY"-style yellow patch: the row renders on a yellow band spanning the
  // sign width, with dark legend. Absent in older sign JSON, so Gson defaults to false.
  private boolean yellowPatch = false;

  public GuideSignRow() {
  }

  public List<GuideSignElement> getElements() {
    return elements;
  }

  public void setElements(List<GuideSignElement> elements) {
    this.elements = elements != null ? elements : new ArrayList<>();
  }

  public int getVerticalSpacing() {
    return verticalSpacing;
  }

  public void setVerticalSpacing(int verticalSpacing) {
    this.verticalSpacing = Math.max(0, Math.min(16, verticalSpacing));
  }

  public boolean isYellowPatch() {
    return yellowPatch;
  }

  public void setYellowPatch(boolean yellowPatch) {
    this.yellowPatch = yellowPatch;
  }

  public int getAlignmentOrdinal() {
    return alignment;
  }

  public RowAlignment getAlignment() {
    return RowAlignment.fromOrdinal(alignment);
  }

  public void setAlignment(int alignment) {
    this.alignment = alignment;
  }

  public void cycleAlignment() {
    this.alignment = getAlignment().next().ordinal();
  }

  public boolean canAddElement() {
    return elements.size() < MAX_ELEMENTS;
  }

  public void addElement(GuideSignElement element) {
    if (canAddElement() && element != null) {
      elements.add(element);
    }
  }

  public void removeElement(int index) {
    if (index >= 0 && index < elements.size()) {
      elements.remove(index);
    }
  }

  public void moveElementUp(int index) {
    if (index > 0 && index < elements.size()) {
      GuideSignElement e = elements.remove(index);
      elements.add(index - 1, e);
    }
  }

  public void moveElementDown(int index) {
    if (index >= 0 && index < elements.size() - 1) {
      GuideSignElement e = elements.remove(index);
      elements.add(index + 1, e);
    }
  }

  /** Repairs values Gson wrote past the setters and drops missing or surplus elements. */
  void sanitize() {
    setElements(elements);
    elements.removeIf(Objects::isNull);
    if (elements.size() > MAX_ELEMENTS) {
      elements.subList(MAX_ELEMENTS, elements.size()).clear();
    }
    elements.forEach(GuideSignElement::sanitize);
    setVerticalSpacing(verticalSpacing);
  }

  public String getSummary() {
    if (elements.isEmpty()) return "(empty)";
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < elements.size(); i++) {
      if (i > 0) sb.append("  ");
      sb.append(elements.get(i).getSummary());
    }
    return sb.toString();
  }

  public GuideSignRow copy() {
    GuideSignRow r = new GuideSignRow();
    r.verticalSpacing = verticalSpacing;
    r.alignment = alignment;
    r.yellowPatch = yellowPatch;
    for (GuideSignElement e : elements) {
      r.elements.add(e.copy());
    }
    return r;
  }
}

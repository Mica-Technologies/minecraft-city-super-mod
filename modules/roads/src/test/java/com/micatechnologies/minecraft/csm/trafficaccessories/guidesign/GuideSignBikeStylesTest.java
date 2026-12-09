package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The bicycle destination guide sign styles: the symbol element, the fill space and the bike
 * templates, and that a sign saved before them loads and saves back unchanged.
 */
class GuideSignBikeStylesTest {

  /** A sign as the version before the symbol and fill space wrote it: every element type. */
  private static final String OLD_SIGN = "{\"version\":1,\"signColor\":0,\"postType\":3,"
      + "\"borderWidth\":1,\"cornerStyle\":0,\"minWidth\":32,\"minHeight\":16,\"autoFit\":false,"
      + "\"lightType\":0,\"lightMode\":0,\"panels\":[{\"rows\":[{\"elements\":["
      + "{\"type\":0,\"text\":\"BALTIMORE\",\"textScale\":1.0,\"shieldType\":0,\"routeNumber\":\"\","
      + "\"bannerType\":0,\"bannerPosition\":0,\"shieldBack\":false,\"arrowType\":0,"
      + "\"spacingWidth\":4},"
      + "{\"type\":4,\"text\":\"\",\"textScale\":1.0,\"shieldType\":0,\"routeNumber\":\"\","
      + "\"bannerType\":0,\"bannerPosition\":0,\"shieldBack\":false,\"arrowType\":0,"
      + "\"spacingWidth\":7},"
      + "{\"type\":2,\"text\":\"\",\"textScale\":1.0,\"shieldType\":0,\"routeNumber\":\"\","
      + "\"bannerType\":0,\"bannerPosition\":0,\"shieldBack\":false,\"arrowType\":3,"
      + "\"spacingWidth\":4}],"
      + "\"verticalSpacing\":0,\"alignment\":1,\"yellowPatch\":false}],"
      + "\"aplLanes\":0,\"aplExitLanes\":0,\"aplExitLeft\":false,\"aplArrowType\":0,"
      + "\"aplExitArrowType\":0}]}";

  @Test
  void ordinalsAreAppendOnly() {
    assertEquals(5, GuideSignElement.TYPE_SYMBOL);
    assertEquals(6, GuideSignElement.TYPE_COUNT);
    assertEquals(0, GuideSignSymbolType.BICYCLE.ordinal());
    assertEquals(GuideSignSymbolType.BICYCLE, GuideSignSymbolType.fromOrdinal(-1));
    assertEquals(GuideSignSymbolType.BICYCLE, GuideSignSymbolType.fromOrdinal(99));
  }

  @Test
  void oldSignLoadsAndSavesUnchanged() {
    GuideSignData data = GuideSignData.fromJson(OLD_SIGN);
    List<GuideSignElement> elems = data.getPanels().get(0).getRows().get(0).getElements();
    assertEquals(3, elems.size());
    assertFalse(elems.get(1).isFill(), "an old space is a fixed space");
    assertEquals(7, elems.get(1).getSpacingWidth());
    assertEquals(OLD_SIGN, data.toJson(), "the new fields add nothing to a sign that has none");
  }

  @Test
  void signsWithoutTheNewElementsWriteNoNewKeys() {
    for (int i = 0; i < 6; i++) {
      String json = SignTemplates.get(i).toJson();
      assertFalse(json.contains("fill"), SignTemplates.getName(i));
      assertFalse(json.contains("symbolType"), SignTemplates.getName(i));
    }
  }

  @Test
  void symbolAndFillRoundTrip() {
    GuideSignData data = SignTemplates.get(11);   // D1-3c
    GuideSignData back = GuideSignData.fromJson(data.toJson());
    assertEquals(data.toJson(), back.toJson());
    GuideSignRow last = back.getPanels().get(2).getRows().get(0);
    int[] types = {GuideSignElement.TYPE_SYMBOL, GuideSignElement.TYPE_TEXT,
        GuideSignElement.TYPE_SPACING, GuideSignElement.TYPE_TEXT, GuideSignElement.TYPE_ARROW};
    assertEquals(types.length, last.getElements().size());
    for (int i = 0; i < types.length; i++) {
      assertEquals(types[i], last.getElements().get(i).getType(), "element " + i);
    }
    assertEquals(GuideSignSymbolType.BICYCLE, last.getElements().get(0).getGuideSignSymbolType());
    assertTrue(last.getElements().get(2).isFill());
    assertEquals("Kingston", last.getElements().get(1).getText());
    assertEquals(GuideSignArrowType.RIGHT, last.getElements().get(4).getGuideSignArrowType());
  }

  @Test
  void fillOnlyAppliesToSpaces() {
    GuideSignElement e = GuideSignElement.createFill();
    assertTrue(e.isFill());
    e.setType(GuideSignElement.TYPE_TEXT);
    assertFalse(e.isFill());
    e.setType(GuideSignElement.TYPE_SPACING);
    assertTrue(e.isFill());
    e.setFill(false);
    assertFalse(e.isFill());
    assertFalse(e.copy().isFill());
  }

  @Test
  void unknownElementTypeLoadsWithoutError() {
    String json = OLD_SIGN.replace("{\"type\":4,", "{\"type\":9,");
    GuideSignData data = GuideSignData.fromJson(json);
    GuideSignElement e = data.getPanels().get(0).getRows().get(0).getElements().get(1);
    assertEquals(9, e.getType());
    assertEquals("?", e.getSummary());
    assertFalse(e.isFill());
  }

  @Test
  void everyBikeTemplateBuildsWithNoRowCutShort() {
    // a row silently drops an element past its limit, so count what each template asked for
    assertEquals(18, SignTemplates.count());
    for (int i = 6; i < SignTemplates.count(); i++) {
      GuideSignData data = SignTemplates.get(i);
      assertNotNull(data, SignTemplates.getName(i));
      for (GuideSignPanel p : data.getPanels()) {
        for (GuideSignRow r : p.getRows()) {
          assertTrue(r.getElements().size() <= 5, SignTemplates.getName(i));
        }
      }
    }
    // D1-1b: <- bike Campus; D1-1c: bike Stadium fill 6 ->
    assertEquals(3, firstRow(6, 0).getElements().size());
    assertEquals(5, firstRow(7, 0).getElements().size());
    // D1-2b: two panels, the second bike Waterfront fill ->; D1-2c: <- bike University fill 5
    assertEquals(2, SignTemplates.get(8).getPanels().size());
    assertEquals(4, firstRow(8, 1).getElements().size());
    assertEquals(5, firstRow(9, 0).getElements().size());
    assertEquals(3, SignTemplates.get(10).getPanels().size());
    // D2-3a: the bicycle over three destination rows, on one panel
    GuideSignPanel d23a = SignTemplates.get(14).getPanels().get(0);
    assertEquals(4, d23a.getRows().size());
    assertEquals(GuideSignElement.TYPE_SYMBOL,
        d23a.getRows().get(0).getElements().get(0).getType());
    assertEquals(3, d23a.getRows().get(3).getElements().size());
    // D2-3: the same list with no bicycle
    GuideSignPanel d23 = SignTemplates.get(17).getPanels().get(0);
    assertEquals(3, d23.getRows().size());
    assertTrue(d23.getRows().get(0).getElements().get(1).isFill());
  }

  private static GuideSignRow firstRow(int template, int panel) {
    return SignTemplates.get(template).getPanels().get(panel).getRows().get(0);
  }
}

package com.micatechnologies.minecraft.csm.trafficaccessories.guidesign;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficaccessories.packets.DynamicGuideSignUpdatePacket;
import com.micatechnologies.minecraft.csm.trafficaccessories.streetsign.StreetSignData;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * A sign's document arrives in a packet or from a command and is drawn by every client in sight,
 * so whatever it says, what is read from it must be safe to draw.
 */
class GuideSignHostileJsonTest {

  private static String repeat(String part, int times) {
    return String.join(",", Collections.nCopies(times, part));
  }

  private static GuideSignElement firstElement(GuideSignData data) {
    return data.getPanels().get(0).getRows().get(0).getElements().get(0);
  }

  @Test
  void missingEntriesAreDropped() {
    GuideSignData data = GuideSignData.fromJson("{\"panels\":[null,{\"rows\":[null,"
        + "{\"elements\":[null,{\"type\":0,\"text\":\"MAIN\"}]},{\"elements\":null}]}]}");
    assertEquals(1, data.getPanels().size());
    assertEquals(2, data.getPanels().get(0).getRows().size());
    assertEquals(1, data.getPanels().get(0).getRows().get(0).getElements().size());
    assertEquals("MAIN", firstElement(data).getText());
    assertTrue(data.getPanels().get(0).getRows().get(1).getElements().isEmpty());
  }

  @Test
  void listsAreCutToWhatTheEditorAllows() {
    String row = "{\"elements\":[" + repeat("{\"type\":0}", 50) + "]}";
    String panel = "{\"rows\":[" + repeat(row, 50) + "]}";
    GuideSignData data = GuideSignData.fromJson("{\"panels\":[" + repeat(panel, 50) + "]}");
    assertEquals(4, data.getPanels().size());
    assertEquals(6, data.getPanels().get(3).getRows().size());
    assertEquals(6, data.getPanels().get(3).getRows().get(5).getElements().size());
  }

  @Test
  void numbersAreHeldToTheEditorsRange() {
    GuideSignData data = GuideSignData.fromJson("{\"minWidth\":2000000000,"
        + "\"minHeight\":2000000000,\"borderWidth\":2000000000,\"panels\":[{"
        + "\"aplLanes\":2000000000,\"aplExitLanes\":2000000000,\"rows\":[{"
        + "\"verticalSpacing\":2000000000,\"elements\":[{\"textScale\":1.0e30,"
        + "\"spacingWidth\":2000000000}]}]}]}");
    GuideSignPanel panel = data.getPanels().get(0);
    assertEquals(GuideSignData.MAX_MIN_WIDTH, data.getMinWidth());
    assertEquals(GuideSignData.MAX_MIN_HEIGHT, data.getMinHeight());
    assertEquals(3, data.getBorderWidth());
    assertEquals(GuideSignPanel.MAX_APL_LANES, panel.getAplLanes());
    assertEquals(GuideSignPanel.MAX_APL_LANES, panel.getAplExitLanes());
    assertEquals(16, panel.getRows().get(0).getVerticalSpacing());
    assertEquals(6.0f, firstElement(data).getTextScale());
    assertEquals(32, firstElement(data).getSpacingWidth());
  }

  @Test
  void notANumberScalesAreReplacedAndCanBeWrittenBack() {
    GuideSignData data = GuideSignData.fromJson(
        "{\"panels\":[{\"rows\":[{\"elements\":[{\"textScale\":NaN}]}]}]}");
    assertEquals(1.0f, firstElement(data).getTextScale());
    assertTrue(data.toJson().contains("\"textScale\":1.0"));
    assertEquals(1.0f, StreetSignData.fromJson("{\"textScale\":NaN}").getTextScale());
  }

  @Test
  void missingAndEndlessLegendsAreRepaired() {
    String endless = String.join("", Collections.nCopies(5000, "A"));
    GuideSignData data = GuideSignData.fromJson("{\"panels\":[{\"exitTab\":{\"text\":null,"
        + "\"position\":-7},\"rows\":[{\"elements\":[{\"text\":\"" + endless
        + "\",\"routeNumber\":null}]}]}]}");
    assertEquals(GuideSignElement.MAX_LEGEND_LENGTH, firstElement(data).getText().length());
    assertEquals("", firstElement(data).getRouteNumber());
    assertEquals("", data.getPanels().get(0).getExitTab().getText());
    assertEquals(ExitTabData.POS_LEFT, data.getPanels().get(0).getExitTab().getPosition());
  }

  @Test
  void anElementTypeFromALaterVersionIsKept() {
    GuideSignData data = GuideSignData.fromJson(
        "{\"panels\":[{\"rows\":[{\"elements\":[{\"type\":40}]}]}]}");
    assertEquals(40, firstElement(data).getType());
  }

  @Test
  void aStreetSignBorderIsHeldToItsRange() {
    assertEquals(StreetSignData.MAX_BORDER_WIDTH,
        StreetSignData.fromJson("{\"borderWidth\":2000000000}").getBorderWidth());
  }

  /** The largest sign the editor can build has to reach the server whole. */
  @Test
  void aFullSignFitsThePacket() {
    GuideSignData full = new GuideSignData();
    full.getPanels().clear();
    while (full.canAddPanel()) {
      GuideSignPanel panel = new GuideSignPanel();
      panel.enableExitTab();
      while (panel.canAddRow()) {
        GuideSignRow row = new GuideSignRow();
        while (row.canAddElement()) {
          row.addElement(GuideSignElement.createText("ABCDEFGHIJKLMNOPQRSTUVWX", 1.25f));
        }
        panel.addRow(row);
      }
      full.getPanels().add(panel);
    }
    String json = full.toJson();
    assertTrue(json.getBytes(StandardCharsets.UTF_8).length
        <= DynamicGuideSignUpdatePacket.MAX_JSON_BYTES);

    ByteBuf buf = Unpooled.buffer();
    new DynamicGuideSignUpdatePacket(new BlockPos(1, 2, 3), json).toBytes(buf);
    DynamicGuideSignUpdatePacket read = new DynamicGuideSignUpdatePacket();
    read.fromBytes(buf);
    assertEquals(new BlockPos(1, 2, 3), read.getPos());
    assertEquals(json, read.getSignDataJson());
    assertEquals(json, GuideSignData.fromJson(read.getSignDataJson()).toJson());
  }
}

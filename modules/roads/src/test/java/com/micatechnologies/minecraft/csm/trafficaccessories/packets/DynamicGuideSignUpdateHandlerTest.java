package com.micatechnologies.minecraft.csm.trafficaccessories.packets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.GuideSignData;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** A sign that grows past what can be saved, once written back out, is refused. */
class DynamicGuideSignUpdateHandlerTest {

  @Test
  void aSignThatGrowsWhenWrittenIsRefused() {
    StringBuilder legend = new StringBuilder();
    for (int i = 0; i < 256; i++) {
      legend.append('<');
    }
    String element = "{\"type\":0,\"text\":\"" + legend + "\"}";
    String row = "{\"elements\":[" + element + "," + element + "," + element + "," + element
        + "," + element + "," + element + "]}";
    String panel = "{\"rows\":[" + row + "," + row + "," + row + "," + row + "]}";
    String json = "{\"panels\":[" + panel + "," + panel + "," + panel + "," + panel + "]}";
    assertTrue(json.getBytes(StandardCharsets.UTF_8).length
        <= DynamicGuideSignUpdatePacket.MAX_JSON_BYTES);
    assertFalse(DynamicGuideSignUpdateHandler.fitsStorage(GuideSignData.fromJson(json)));
  }

  @Test
  void anOrdinarySignIsKept() {
    assertTrue(DynamicGuideSignUpdateHandler.fitsStorage(new GuideSignData()));
  }
}

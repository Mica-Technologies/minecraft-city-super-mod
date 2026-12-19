package com.micatechnologies.minecraft.csm.signage.flag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The shipped flag catalogue: what the sheet's generator wrote is what the game can use. */
class FlagCatalogueTest {

  @Test
  void theShippedCatalogueHoldsEveryUnMemberAndTheLiveries() {
    FlagCatalogue catalogue = FlagCatalogue.get();
    assertTrue(catalogue.all().size() >= 193 + 4, "flags: " + catalogue.all().size());
    for (String id : new String[] {"us", "gb", "jp", "br", "za", "un", "eu", "gb-sct",
        "airline_kestrel", "airline_lantern", "airline_willow", "airline_saxton"}) {
      assertNotNull(catalogue.find(id), id);
    }
    assertNotNull(catalogue.find(FlagCatalogue.DEFAULT));
    assertNull(catalogue.find("atlantis"));
    assertEquals(FlagCatalogue.DEFAULT, catalogue.orDefault("atlantis").id);
    assertEquals("jp", catalogue.find("JP").id);
  }

  @Test
  void everyFlagHasItsOwnCellInsideTheSheet() {
    FlagCatalogue catalogue = FlagCatalogue.get();
    Set<Integer> cells = new HashSet<>();
    Set<String> ids = new HashSet<>();
    for (FlagCatalogue.Flag flag : catalogue.all()) {
      assertTrue(cells.add(flag.cell), "cell used twice: " + flag.id);
      assertTrue(ids.add(flag.id), "id used twice: " + flag.id);
      assertTrue(flag.id.matches("[a-z0-9_-]{2,32}"), flag.id);
      assertFalse(flag.name.isEmpty());
      float[] uv = catalogue.uv(flag.cell);
      assertTrue(uv[0] >= 0 && uv[1] >= 0 && uv[2] <= 1 && uv[3] <= 1 && uv[0] < uv[2]
          && uv[1] < uv[3], flag.id);
      // 3 wide to 5 high
      assertEquals(0.6f, (uv[2] - uv[0]) / (uv[3] - uv[1]), 1e-4f);
    }
    assertFalse(cells.contains(catalogue.whiteCell()));
  }

  @Test
  void searchFindsByNameAndPutsAnExactIdFirst() {
    FlagCatalogue catalogue = FlagCatalogue.get();
    List<FlagCatalogue.Flag> found = catalogue.search("united");
    assertTrue(found.size() >= 4, "united: " + found.size());
    assertEquals("in", catalogue.search("in").get(0).id);
    assertEquals(catalogue.all().size(), catalogue.search("  ").size());
    assertTrue(catalogue.search("zzzz").isEmpty());
  }
}

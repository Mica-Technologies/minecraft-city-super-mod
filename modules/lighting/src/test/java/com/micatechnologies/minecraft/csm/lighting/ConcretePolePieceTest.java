package com.micatechnologies.minecraft.csm.lighting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.micatechnologies.minecraft.csm.codeutils.CsmBlockSettings;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.init.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What each legacy concrete pole piece retires into. */
class ConcretePolePieceTest {

  @BeforeAll
  static void bootstrap() {
    Bootstrap.register();
  }

  private static final Map<String, BlockConcretePolePiece> PIECES = new HashMap<>();

  /** The piece of this name, made once: a block registers its name when it is made. */
  private static BlockConcretePolePiece piece(String name) {
    return PIECES.computeIfAbsent(name, n -> new BlockConcretePolePiece(n,
        CsmBlockSettings.of(Material.ROCK, SoundType.STONE, "pickaxe", 1, 1F, 10F)));
  }

  @Test
  void octagonPiecesBecomeTheOctagonPole() {
    for (String name : new String[]{"ocpb", "ocpm", "ocpt"}) {
      assertEquals("trafficpoleverticalconcreteoctagon", piece(name).getReplacementBlockId(), name);
    }
  }

  @Test
  void roundPiecesBecomeTheRoundPole() {
    for (String name : new String[]{"rcpb", "rcpb2", "rcpm", "rcpt"}) {
      assertEquals("trafficpoleverticalconcrete", piece(name).getReplacementBlockId(), name);
    }
  }

  @Test
  void middlesStayBareAndTopsKeepTheirFinial() {
    for (String pole : new String[]{"ocp", "rcp"}) {
      assertNull(piece(pole + "b").getReplacementProperties());
      assertEquals(Collections.singletonMap("base", "none"),
          piece(pole + "m").getReplacementProperties());
      assertEquals(Collections.singletonMap("top", "finial"),
          piece(pole + "t").getReplacementProperties());
    }
    assertNull(piece("rcpb2").getReplacementProperties());
  }
}

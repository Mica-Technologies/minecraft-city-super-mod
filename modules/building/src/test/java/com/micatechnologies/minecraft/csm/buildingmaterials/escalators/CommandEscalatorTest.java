package com.micatechnologies.minecraft.csm.buildingmaterials.escalators;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.micatechnologies.minecraft.csm.buildingmaterials.escalators.EscalatorPlanner.Space;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** {@code /csmescalator}, as far as it needs no world: its options, and what it says is wrong. */
class CommandEscalatorTest {

  private static final EnumFacing EAST = EnumFacing.EAST;

  private static EscalatorOptions parse(String... words) {
    return EscalatorOptionText.parse(EscalatorOptions.DEFAULT, Arrays.asList(words), EAST);
  }

  private static String refusal(String... words) {
    return assertThrows(IllegalArgumentException.class, () -> parse(words)).getMessage();
  }

  /** What {@code info} prints is what {@code build} takes, for every run there can be. */
  @Test
  void everyRunsOptionsReadBackAsTheyWerePrinted() {
    int runs = 0;
    for (int packed = 0; packed < 1 << 15; packed++) {
      EscalatorOptions o = EscalatorOptions.unpack(packed);
      if (o == null) {
        continue;
      }
      runs++;
      for (EnumFacing facing : EnumFacing.HORIZONTALS) {
        List<String> words = Arrays.asList(EscalatorOptionText.describe(o, facing).split(" "));
        assertEquals(EscalatorOptionText.OPTIONS.size(), words.size());
        assertEquals(o, EscalatorOptionText.parse(EscalatorOptions.DEFAULT, words, facing));
      }
    }
    assertTrue(runs > 1000);
  }

  @Test
  void theSecondLaneMayBeGivenByCompassSide() {
    assertTrue(parse("lane2=north").laneLeft());
    assertFalse(parse("lane2=south").laneLeft());
    assertTrue(parse("lane2=left").laneLeft());
    assertTrue(refusal("lane2=west").contains("north (left) or south (right)"));
  }

  @Test
  void whatIsLeftOutStaysAsItWas() {
    EscalatorOptions built = parse("speed=fast", "handrail=red", "lane2=left");
    EscalatorOptions wide =
        EscalatorOptionText.parse(built, Collections.singletonList("width=2"), EAST);
    assertEquals(built.withTwoLanes(true), wide);
  }

  @Test
  void aWordItDoesNotKnowIsRefused() {
    assertTrue(refusal("colour=red").contains("not an option"));
    assertTrue(refusal("width=3").contains("1, 2"));
    assertTrue(refusal("width").contains("width=value"));
    assertTrue(refusal("width=1", "width=2").contains("twice"));
    assertTrue(refusal("type=walkway", "slope=steep").contains("steep"));
    assertTrue(refusal("speed=express").contains("express"));
    assertEquals(EscalatorOptions.Speed.EXPRESS, parse("speed=express", "type=ramp").speed());
  }

  @Test
  void theLowerLandingIsTheFirstWhicheverIsGivenFirst() {
    BlockPos low = new BlockPos(0, 64, 0);
    BlockPos high = new BlockPos(11, 68, 0);
    assertEquals(EAST, CommandEscalator.facing(low, high));
    assertEquals(EAST, CommandEscalator.facing(high, low));
    assertEquals(null, CommandEscalator.facing(low, new BlockPos(11, 68, 1)));
  }

  @Test
  void everyBlockingPlaceIsNamed() {
    RunPlan plan = EscalatorPlanner.plan(new BlockPos(0, 64, 0), new BlockPos(11, 68, 0),
        EscalatorOptions.DEFAULT);
    Set<BlockPos> bad = new HashSet<>(Arrays.asList(plan.cells().get(3).pos,
        plan.cells().get(5).pos, plan.low().up(1)));
    EscalatorPlanner.Probe probe = new EscalatorPlanner.Probe() {
      @Override
      public Space space(BlockPos pos) {
        return bad.contains(pos) ? Space.BLOCKED
            : pos.equals(plan.low()) || pos.equals(plan.high()) ? Space.FLOOR : Space.CLEAR;
      }

      @Override
      public boolean mayEdit(BlockPos pos) {
        return true;
      }
    };
    List<RunPlan.Problem> all = EscalatorPlanner.problems(plan, probe, Integer.MAX_VALUE);
    Set<BlockPos> named = new HashSet<>();
    all.forEach(p -> named.add(p.pos));
    assertTrue(named.containsAll(bad));
    assertEquals(all.get(0).pos, EscalatorPlanner.check(plan, probe).pos);
    assertTrue(CommandEscalator.describe(all).contains("0 65 0"));
  }

  @Test
  void aProblemWithTheLandingsIsSaidInWords() {
    BlockPos low = new BlockPos(0, 64, 0);
    for (BlockPos other : Arrays.asList(low, low.add(5, 3, 5), low.add(9, 0, 0),
        low.add(200, 90, 0), low.add(3, 4, 0), low.add(200, 4, 0))) {
      RunPlan plan = EscalatorPlanner.plan(low, other, EscalatorOptions.DEFAULT);
      assertFalse(plan.ok());
      assertFalse(CommandEscalator.message(plan.error()).contains("csm."), plan.error().key);
    }
    assertFalse(CommandEscalator.message(EscalatorPlanner.plan(low, low.add(9, 1, 0),
        parse("type=walkway")).error()).contains("csm."));
  }

  @Test
  void tabCompletionOffersWhatIsLeft() {
    List<String> names = CommandEscalator.optionWords(Arrays.asList("width=2", ""));
    assertFalse(names.contains("width="));
    assertTrue(names.contains("speed="));
    assertEquals(Arrays.asList("redstone=stop", "redstone=reverse"),
        CommandEscalator.optionWords(Collections.singletonList("redstone=")));
  }
}

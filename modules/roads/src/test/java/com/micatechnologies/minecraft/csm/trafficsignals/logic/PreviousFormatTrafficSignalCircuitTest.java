package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** Reading a circuit saved in the format before the present one. */
class PreviousFormatTrafficSignalCircuitTest {

  private static final BlockPos A = new BlockPos(1, 64, -3);
  private static final BlockPos B = new BlockPos(-200, 70, 45);

  @Test
  void readsEveryListInItsPlace() {
    String saved = A.toLong() + ";" + B.toLong() + "/" + A.toLong() + "/" + B.toLong() + "/"
        + A.toLong() + ";/" + B.toLong() + "//" + A.toLong() + "/1234";
    PreviousFormatTrafficSignalCircuit circuit = new PreviousFormatTrafficSignalCircuit(saved);
    assertEquals(Arrays.asList(A, B), circuit.getHybridLeftSignals());
    assertEquals(Collections.singletonList(A), circuit.getLeftSignals());
    assertEquals(Collections.singletonList(B), circuit.getAheadSignals());
    assertEquals(Collections.singletonList(A), circuit.getRightSignals());
    assertEquals(Collections.singletonList(B), circuit.getPedestrianSignals());
    assertTrue(circuit.getProtectedSignals().isEmpty());
    assertEquals(Collections.singletonList(A), circuit.getSensors());
  }

  @Test
  void refusesADamagedCircuit() {
    assertThrows(NumberFormatException.class,
        () -> new PreviousFormatTrafficSignalCircuit("nonsense"));
    assertThrows(NumberFormatException.class,
        () -> new PreviousFormatTrafficSignalCircuit("///////nonsense"));
  }
}

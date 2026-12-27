package com.micatechnologies.minecraft.csm.trafficsignals.logic;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link TrafficSignalControllerCircuits} NBT serialization, circuit management,
 * device linking, and forAllSignals iteration.
 */
class TrafficSignalControllerCircuitsTest {

  // region: NBT round-trip with multiple circuits

  @Test
  void multipleCircuitsNbtRoundTrip() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    c1.linkThroughSignal(new BlockPos(1, 2, 3));
    c1.linkLeftSignal(new BlockPos(4, 5, 6));

    TrafficSignalControllerCircuit c2 = new TrafficSignalControllerCircuit();
    c2.linkRightSignal(new BlockPos(10, 20, 30));
    c2.linkSensor(new BlockPos(40, 50, 60));

    circuits.addCircuit(c1);
    circuits.addCircuit(c2);

    NBTTagCompound nbt = circuits.toNBT();
    TrafficSignalControllerCircuits deserialized = TrafficSignalControllerCircuits.fromNBT(nbt);

    assertEquals(2, deserialized.getCircuitCount());
    assertEquals(circuits, deserialized);
  }

  // endregion

  // region: Empty round-trip

  @Test
  void emptyCircuitsNbtRoundTrip() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

    NBTTagCompound nbt = circuits.toNBT();
    TrafficSignalControllerCircuits deserialized = TrafficSignalControllerCircuits.fromNBT(nbt);

    assertEquals(0, deserialized.getCircuitCount());
    assertTrue(deserialized.getCircuits().isEmpty());
  }

  // endregion

  // region: gapped and stray keys

  @Test
  void gappedKeysLoadAtTheirOwnIndex() {
    TrafficSignalControllerCircuits source = new TrafficSignalControllerCircuits();
    for (int i = 0; i < 14; i++) {
      TrafficSignalControllerCircuit c = new TrafficSignalControllerCircuit();
      c.linkThroughSignal(new BlockPos(i, 64, 0));
      source.addCircuit(c);
    }
    NBTTagCompound full = source.toNBT();
    NBTTagCompound gapped = new NBTTagCompound();
    for (int i : new int[] {0, 1, 2, 3, 4, 5, 12, 13}) {
      gapped.setTag(String.valueOf(i), full.getCompoundTag(String.valueOf(i)));
    }

    TrafficSignalControllerCircuits loaded = TrafficSignalControllerCircuits.fromNBT(gapped);

    assertEquals(14, loaded.getCircuitCount());
    for (int i = 0; i < 14; i++) {
      if (i >= 6 && i <= 11) {
        assertEquals(0, loaded.getCircuit(i).getSize(), "circuit " + i + " pads the gap");
      } else {
        assertEquals(source.getCircuit(i), loaded.getCircuit(i), "circuit " + i);
      }
    }

    // Saved again the keys are contiguous, and the list reads back the same.
    NBTTagCompound saved = loaded.toNBT();
    assertEquals(14, saved.getSize());
    for (int i = 0; i < 14; i++) {
      assertTrue(saved.hasKey(String.valueOf(i)), "key " + i);
    }
    assertEquals(loaded, TrafficSignalControllerCircuits.fromNBT(saved));
  }

  @Test
  void keysThatAreNotCircuitIndicesAreSkipped() {
    TrafficSignalControllerCircuits source = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuit c = new TrafficSignalControllerCircuit();
    c.linkThroughSignal(new BlockPos(1, 2, 3));
    source.addCircuit(c);
    NBTTagCompound nbt = source.toNBT();
    NBTTagCompound one = nbt.getCompoundTag("0");
    for (String stray : new String[] {"-1", "abc", "01", "+2", "1.5", "",
        String.valueOf(TrafficSignalControllerCircuits.MAX_CIRCUIT_INDEX + 1), "99999999999"}) {
      nbt.setTag(stray, one.copy());
    }
    nbt.setTag(String.valueOf(TrafficSignalControllerCircuits.MAX_CIRCUIT_INDEX), one.copy());

    TrafficSignalControllerCircuits loaded = TrafficSignalControllerCircuits.fromNBT(nbt);

    assertEquals(TrafficSignalControllerCircuits.MAX_CIRCUIT_INDEX + 1, loaded.getCircuitCount());
    assertEquals(c, loaded.getCircuit(0));
    assertEquals(c, loaded.getCircuit(TrafficSignalControllerCircuits.MAX_CIRCUIT_INDEX));
    assertEquals(0, loaded.getCircuit(1).getSize());
  }

  // endregion

  // region: fromNBT null throws

  @Test
  void fromNbtNullThrows() {
    assertThrows(IllegalArgumentException.class,
        () -> TrafficSignalControllerCircuits.fromNBT(null));
  }

  // endregion

  // region: getCircuit valid index

  @Test
  void getCircuitValidIndex() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    c1.linkThroughSignal(new BlockPos(1, 1, 1));
    circuits.addCircuit(c1);

    TrafficSignalControllerCircuit result = circuits.getCircuit(0);
    assertSame(c1, result);
  }

  // endregion

  // region: getCircuit out-of-bounds

  @Test
  void getCircuitOutOfBoundsChangesNothing() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    assertNotNull(circuits.getCircuit(5));
    assertNotNull(circuits.getCircuit(-1));
    assertEquals(0, circuits.getCircuitCount(), "reading a circuit must not add one");
  }

  @Test
  void getOrAddCircuitAddsTheNextOne() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuit first = circuits.getOrAddCircuit(0);
    assertSame(first, circuits.getOrAddCircuit(0));
    assertEquals(2, circuits.resolveCircuitNumber(7), "a number past the end makes the next one");
    TrafficSignalControllerCircuit second = circuits.getOrAddCircuit(6);
    assertEquals(2, circuits.getCircuitCount());
    assertSame(second, circuits.getCircuit(1));
    assertEquals(2, circuits.resolveCircuitNumber(2));
    assertEquals(1, circuits.resolveCircuitNumber(1));
  }

  // endregion

  // region: getCircuits

  @Test
  void getCircuitsReturnsAllCircuits() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    TrafficSignalControllerCircuit c2 = new TrafficSignalControllerCircuit();
    TrafficSignalControllerCircuit c3 = new TrafficSignalControllerCircuit();
    circuits.addCircuit(c1);
    circuits.addCircuit(c2);
    circuits.addCircuit(c3);

    assertEquals(3, circuits.getCircuits().size());
    assertSame(c1, circuits.getCircuits().get(0));
    assertSame(c2, circuits.getCircuits().get(1));
    assertSame(c3, circuits.getCircuits().get(2));
  }

  // endregion

  // region: removeCircuit

  @Test
  void removeCircuit() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    circuits.addCircuit(c1);
    assertEquals(1, circuits.getCircuitCount());

    assertTrue(circuits.removeCircuit(c1));
    assertEquals(0, circuits.getCircuitCount());
  }

  @Test
  void removeCircuitNotPresent() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    assertFalse(circuits.removeCircuit(c1));
  }

  // endregion

  // region: isDeviceLinked across circuits

  @Test
  void isDeviceLinkedAcrossCircuits() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    c1.linkThroughSignal(new BlockPos(1, 1, 1));
    circuits.addCircuit(c1);

    TrafficSignalControllerCircuit c2 = new TrafficSignalControllerCircuit();
    c2.linkSensor(new BlockPos(2, 2, 2));
    circuits.addCircuit(c2);

    assertTrue(circuits.isDeviceLinked(new BlockPos(1, 1, 1)));
    assertTrue(circuits.isDeviceLinked(new BlockPos(2, 2, 2)));
    assertFalse(circuits.isDeviceLinked(new BlockPos(99, 99, 99)));
  }

  // endregion

  // region: unlinkDevice across circuits

  @Test
  void unlinkDeviceAcrossCircuits() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    BlockPos pos = new BlockPos(5, 5, 5);
    c1.linkLeftSignal(pos);
    circuits.addCircuit(c1);

    assertTrue(circuits.unlinkDevice(pos));
    assertFalse(circuits.isDeviceLinked(pos));
  }

  @Test
  void unlinkDeviceNotLinked() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();
    assertFalse(circuits.unlinkDevice(new BlockPos(99, 99, 99)));
  }

  // endregion

  // region: forAllSignals across circuits

  @Test
  void forAllSignalsAcrossCircuits() {
    TrafficSignalControllerCircuits circuits = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit c1 = new TrafficSignalControllerCircuit();
    c1.linkThroughSignal(new BlockPos(1, 0, 0));

    TrafficSignalControllerCircuit c2 = new TrafficSignalControllerCircuit();
    c2.linkLeftSignal(new BlockPos(2, 0, 0));

    circuits.addCircuit(c1);
    circuits.addCircuit(c2);

    List<BlockPos> visited = new ArrayList<>();
    circuits.forAllSignals(visited::add);

    assertEquals(2, visited.size());
    assertTrue(visited.contains(new BlockPos(1, 0, 0)));
    assertTrue(visited.contains(new BlockPos(2, 0, 0)));
  }

  // endregion

  // region: equals and hashCode

  @Test
  void equalsAndHashCodeConsistent() {
    TrafficSignalControllerCircuits c1 = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuits c2 = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit circuit = new TrafficSignalControllerCircuit();
    circuit.linkThroughSignal(new BlockPos(1, 2, 3));

    // Create identical circuit for c2
    TrafficSignalControllerCircuit circuit2 = new TrafficSignalControllerCircuit();
    circuit2.linkThroughSignal(new BlockPos(1, 2, 3));

    c1.addCircuit(circuit);
    c2.addCircuit(circuit2);

    assertEquals(c1, c2);
    assertEquals(c1.hashCode(), c2.hashCode());
  }

  @Test
  void notEqualsDifferentCircuits() {
    TrafficSignalControllerCircuits c1 = new TrafficSignalControllerCircuits();
    TrafficSignalControllerCircuits c2 = new TrafficSignalControllerCircuits();

    TrafficSignalControllerCircuit circuit1 = new TrafficSignalControllerCircuit();
    circuit1.linkThroughSignal(new BlockPos(1, 2, 3));

    TrafficSignalControllerCircuit circuit2 = new TrafficSignalControllerCircuit();
    circuit2.linkThroughSignal(new BlockPos(4, 5, 6));

    c1.addCircuit(circuit1);
    c2.addCircuit(circuit2);

    assertNotEquals(c1, c2);
  }

  // endregion
}

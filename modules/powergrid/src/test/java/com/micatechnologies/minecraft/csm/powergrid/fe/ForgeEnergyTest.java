package com.micatechnologies.minecraft.csm.powergrid.fe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import org.junit.jupiter.api.Test;

class ForgeEnergyTest {

  @Test
  void askingWhatWouldFitStoresNothing() {
    TileEntityForgeEnergyConsumer consumer = new TileEntityForgeEnergyConsumer();
    assertEquals(10, consumer.receiveEnergy(10, true));
    assertEquals(0, consumer.getEnergyStored());
    assertEquals(10, consumer.receiveEnergy(10, false));
    assertEquals(10, consumer.getEnergyStored());
  }

  @Test
  void theConsumerFillsUpAndIsNeverDrained() {
    TileEntityForgeEnergyConsumer consumer = new TileEntityForgeEnergyConsumer();
    assertEquals(24, consumer.receiveEnergy(10_000, false));
    assertEquals(0, consumer.receiveEnergy(1, false));
    assertEquals(0, consumer.receiveEnergy(-5, false));
    assertEquals(0, consumer.extractEnergy(5, false));
    assertEquals(consumer.getMaxEnergyStored(), consumer.getEnergyStored());
    assertTrue(consumer.consumeEnergy(24));
    assertFalse(consumer.consumeEnergy(1));
  }

  @Test
  void theConsumersEnergyIsSaved() {
    TileEntityForgeEnergyConsumer consumer = new TileEntityForgeEnergyConsumer();
    consumer.receiveEnergy(13, false);
    TileEntityForgeEnergyConsumer loaded = new TileEntityForgeEnergyConsumer();
    loaded.readNBT(consumer.writeNBT(new NBTTagCompound()));
    assertEquals(13, loaded.getEnergyStored());
    assertEquals(24, loaded.getMaxEnergyStored());
    assertEquals(40, loaded.getTickRate());
  }

  @Test
  void theProducerGivesNothingWithoutASignal() {
    assertEquals(0, TileEntityForgeEnergyProducer.offer(500, false));
    assertEquals(500, TileEntityForgeEnergyProducer.offer(500, true));
    assertEquals(10_000, TileEntityForgeEnergyProducer.offer(Integer.MAX_VALUE, true));
    assertEquals(0, TileEntityForgeEnergyProducer.offer(-500, true));
    assertEquals(0, new TileEntityForgeEnergyProducer().receiveEnergy(500, false));
  }

  @Test
  void theProducersRateIsSaved() {
    TileEntityForgeEnergyProducer producer = new TileEntityForgeEnergyProducer();
    NBTTagCompound tag = new NBTTagCompound();
    tag.setInteger("tickRate", 30);
    producer.readNBT(tag);
    assertEquals(30, producer.writeNBT(new NBTTagCompound()).getInteger("tickRate"));
    producer.readNBT(new NBTTagCompound());
    assertEquals(1, producer.getTickRate());
  }
}

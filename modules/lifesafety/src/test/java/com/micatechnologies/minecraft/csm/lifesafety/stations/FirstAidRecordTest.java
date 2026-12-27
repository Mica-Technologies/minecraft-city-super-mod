package com.micatechnologies.minecraft.csm.lifesafety.stations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** One kit a day from each cabinet, with nothing left behind from the days before. */
class FirstAidRecordTest {

  private static final BlockPos CABINET = new BlockPos(5, 64, -9);
  private static final long DAY = FirstAidRecord.TICKS_PER_DAY;

  @Test
  void oneKitADayFromEachCabinet() {
    NBTTagCompound data = new NBTTagCompound();
    assertTrue(FirstAidRecord.take(data, 10, 0, CABINET));
    assertFalse(FirstAidRecord.take(data, DAY - 1, 0, CABINET));
    assertTrue(FirstAidRecord.take(data, 20, 0, CABINET.up()), "another cabinet");
    assertTrue(FirstAidRecord.take(data, 20, -1, CABINET), "the same place in the Nether");
    assertTrue(FirstAidRecord.take(data, DAY, 0, CABINET), "the next day");
    assertFalse(FirstAidRecord.take(data, DAY + 1, 0, CABINET));
  }

  @Test
  void theRecordDoesNotGrow() {
    NBTTagCompound data = new NBTTagCompound();
    data.setLong("csmFirstAid12345", 3);
    data.setInteger("other", 1);
    for (int day = 0; day < 50; day++) {
      assertTrue(FirstAidRecord.take(data, day * DAY, 0, CABINET.east(day)));
    }
    assertFalse(data.hasKey("csmFirstAid12345"));
    assertEquals(1, data.getInteger("other"));
    NBTTagCompound record = data.getCompoundTag("PlayerPersisted").getCompoundTag("csmFirstAid");
    assertEquals(1, record.getCompoundTag("taken").getSize());
  }
}

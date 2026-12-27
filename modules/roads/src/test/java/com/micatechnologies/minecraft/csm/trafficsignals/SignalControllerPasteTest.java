package com.micatechnologies.minecraft.csm.trafficsignals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerMode;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalControllerNBTKeys;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/** Pasting settings onto a controller, and the pairs of settings that must stay in order. */
class SignalControllerPasteTest {

  /** Counts the ticks its resets force, and does nothing in them. */
  private static final class CountingController extends TileEntityTrafficSignalController {

    int forcedTicks = 0;

    @Override
    public void onTick() {
      forcedTicks++;
    }
  }

  private static CountingController controller() {
    NBTTagCompound nbt = new NBTTagCompound();
    nbt.setInteger(TrafficSignalControllerNBTKeys.MODE, TrafficSignalControllerMode.FLASH.toNBT());
    nbt.setInteger(TrafficSignalControllerNBTKeys.OPERATING_MODE,
        TrafficSignalControllerMode.FLASH.toNBT());
    nbt.setString(TrafficSignalControllerNBTKeys.CURRENT_FAULT_MESSAGE, "");
    nbt.setTag(TrafficSignalControllerNBTKeys.CIRCUITS, new NBTTagCompound());
    nbt.setTag(TrafficSignalControllerNBTKeys.OVERLAPS, new NBTTagCompound());
    nbt.setTag(TrafficSignalControllerNBTKeys.CACHED_PHASES, new NBTTagCompound());
    CountingController te = new CountingController();
    te.readNBT(nbt);
    te.setMinGreenTime(200);
    te.setMaxGreenTime(500);
    te.setMinGreenTimeSecondary(200);
    te.setMaxGreenTimeSecondary(500);
    te.forcedTicks = 0;
    return te;
  }

  @Test
  void aPasteSurvivesTheWire() {
    SignalControllerPastePacket sent = new SignalControllerPastePacket(new BlockPos(-5, 70, 9));
    sent.add("yellowTime", 85);
    sent.add("minGreenTime", 505);
    ByteBuf buf = Unpooled.buffer();
    sent.toBytes(buf);

    SignalControllerPastePacket received = new SignalControllerPastePacket();
    received.fromBytes(buf);
    assertEquals(new BlockPos(-5, 70, 9), received.getPos());
    assertEquals(2, received.getSettings().size());
    assertEquals("yellowTime", received.getSettings().get(0).paramKey);
    assertEquals(85, received.getSettings().get(0).value);
    assertEquals("minGreenTime", received.getSettings().get(1).paramKey);
    assertEquals(505, received.getSettings().get(1).value);
    assertFalse(buf.isReadable());
  }

  @Test
  void aPasteRestartsTheControllerOnce() {
    CountingController te = controller();
    SignalControllerPastePacket paste = new SignalControllerPastePacket(BlockPos.ORIGIN);
    paste.add("minGreenTime", 600);
    paste.add("maxGreenTime", 900);
    paste.add("minGreenSecondary", 120);
    paste.add("maxGreenSecondary", 400);
    paste.add("mode", TrafficSignalControllerMode.FLASH.toNBT());
    SignalControllerPastePacketHandler.paste(te, paste.getSettings());

    assertEquals(600, te.getMinGreenTime());
    assertEquals(900, te.getMaxGreenTime());
    assertEquals(120, te.getMinGreenTimeSecondary());
    assertEquals(400, te.getMaxGreenTimeSecondary());
    assertEquals(1, te.forcedTicks);
  }

  @Test
  void aPasteThatChangesNothingDoesNotRestartTheController() {
    CountingController te = controller();
    SignalControllerPastePacket paste = new SignalControllerPastePacket(BlockPos.ORIGIN);
    paste.add("minGreenTime", 200);
    paste.add("maxGreenTime", 500);
    paste.add("mode", TrafficSignalControllerMode.FLASH.toNBT());
    paste.add("clearCircuit", 0);
    SignalControllerPastePacketHandler.paste(te, paste.getSettings());
    assertEquals(0, te.forcedTicks);
  }

  @Test
  void minimumGreenNeverEndsUpAboveMaximumGreen() {
    CountingController te = controller();
    te.setMinGreenTime(600);
    assertEquals(600, te.getMaxGreenTime(), "raising the minimum takes the maximum with it");
    te.setMaxGreenTime(400);
    assertEquals(400, te.getMinGreenTime(), "lowering the maximum takes the minimum with it");

    te.setMinGreenTimeSecondary(600);
    assertEquals(600, te.getMaxGreenTimeSecondary());
    te.setMaxGreenTimeSecondary(400);
    assertEquals(400, te.getMinGreenTimeSecondary());
    assertEquals(4, te.forcedTicks, "each edit restarts the controller once");
  }

  @Test
  void anOverlapNeedsBothSignalsLinked() {
    CountingController te = controller();
    assertFalse(te.createOverlap(new BlockPos(1, 64, 1), new BlockPos(2, 64, 1)));
    assertFalse(te.removeOverlap(new BlockPos(1, 64, 1), new BlockPos(2, 64, 1)));
  }
}

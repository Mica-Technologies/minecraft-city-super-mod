package com.micatechnologies.minecraft.csm.tts;

import static org.junit.jupiter.api.Assertions.*;

import com.micatechnologies.minecraft.csm.codeutils.CsmRedstoneEdge;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

class TileEntityRedstoneTTSNbtTest {

  @Test
  void legacyKeysAreMigrated() {
    NBTTagCompound legacy = new NBTTagCompound();
    legacy.setString("ttsString", "Hello world");
    legacy.setDouble("ttsRadius", 24.0);

    TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
    te.readNBT(legacy);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertEquals("Hello world", output.getString("tts"));
    assertEquals(24.0, output.getDouble("ttR"), 0.01);

    assertFalse(output.hasKey("ttsString"));
    assertFalse(output.hasKey("ttsRadius"));
  }

  @Test
  void shortKeyRoundTrip() {
    NBTTagCompound input = new NBTTagCompound();
    input.setString("tts", "Test message");
    input.setDouble("ttR", 16.5);
    input.setString("ttV", "cmu-rms-hsmm");

    TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
    te.readNBT(input);

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertEquals("Test message", output.getString("tts"));
    assertEquals(16.5, output.getDouble("ttR"), 0.01);
    assertEquals("cmu-rms-hsmm", output.getString("ttV"));
  }

  @Test
  void emptyCompoundProducesDefaults() {
    TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
    te.readNBT(new NBTTagCompound());

    NBTTagCompound output = te.writeNBT(new NBTTagCompound());

    assertTrue(output.hasKey("tts"));
    assertTrue(output.hasKey("ttR"));
    assertEquals("cmu-slt-hsmm", output.getString("ttV"));
  }

  private static String repeat(String s, int times) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < times; i++) {
      out.append(s);
    }
    return out.toString();
  }

  private static int bytes(String s) {
    return s.getBytes(StandardCharsets.UTF_8).length;
  }

  /** Text too long for the packets used to disconnect everybody who heard it. */
  @Test
  void tooLongATextSavedBeforeIsCutOnLoading() {
    NBTTagCompound input = new NBTTagCompound();
    input.setString("tts", repeat("\u00e9\u6f22", 2000));
    input.setString("ttV", repeat("v", 200));

    TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
    te.readNBT(input);

    assertTrue(bytes(te.getTtsString()) <= TileEntityRedstoneTTS.MAX_TEXT_BYTES);
    assertTrue(bytes(te.getTtsString()) > TileEntityRedstoneTTS.MAX_TEXT_BYTES - 4);
    assertEquals(TileEntityRedstoneTTS.MAX_VOICE_BYTES, te.getTtsVoice().length());
  }

  @Test
  void aRadiusThatIsNoDistanceIsTheUsualOne() {
    for (double bad : new double[]{Double.NaN, -1.0}) {
      NBTTagCompound input = new NBTTagCompound();
      input.setDouble("ttR", bad);
      TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
      te.readNBT(input);
      assertEquals(32.0, te.writeNBT(new NBTTagCompound()).getDouble("ttR"), 0.01);
    }
  }

  @Test
  void settingTextIsCutAndSaysWhetherAnythingChanged() {
    TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
    assertTrue(te.applyConfig(repeat("x", 9000), "cmu-rms-hsmm"));
    assertEquals(TileEntityRedstoneTTS.MAX_TEXT_BYTES, te.getTtsString().length());
    assertFalse(te.applyConfig(repeat("x", 9000), "cmu-rms-hsmm"));
    assertTrue(te.applyConfig(repeat("x", 9000), "cmu-slt-hsmm"));
  }

  @Test
  void bothPacketsCarryTheLongestTextAndCutALongerOne() {
    String text = repeat("\u6f22", 3000);
    ByteBuf buf = Unpooled.buffer();
    new TileEntityRedstoneTTSInvokePacket(text, "v").toBytes(buf);
    TileEntityRedstoneTTSInvokePacket heard = new TileEntityRedstoneTTSInvokePacket();
    heard.fromBytes(buf);
    assertEquals(repeat("\u6f22", TileEntityRedstoneTTS.MAX_TEXT_BYTES / 3), heard.getTtsString());
    assertEquals("v", heard.getTtsVoice());

    buf = Unpooled.buffer();
    BlockPos pos = new BlockPos(1, 64, -3);
    new TileEntityRedstoneTTSUpdatePacket(pos, text, "v").toBytes(buf);
    TileEntityRedstoneTTSUpdatePacket set = new TileEntityRedstoneTTSUpdatePacket();
    set.fromBytes(buf);
    assertEquals(pos, set.getPos());
    assertEquals(heard.getTtsString(), set.getTtsString());
    assertEquals("v", set.getTtsVoice());
    assertEquals(0, buf.readableBytes());
  }

  @Test
  void thePowerLastSeenIsSaved() {
    NBTTagCompound input = new NBTTagCompound();
    assertFalse(saved(input).isKnown(), "a module from before it was kept");
    input.setBoolean("pw", true);
    CsmRedstoneEdge power = saved(input);
    assertEquals(CsmRedstoneEdge.Change.NONE, power.update(true, true));
    assertEquals(CsmRedstoneEdge.Change.FALLING, power.update(false, true));
    assertEquals(CsmRedstoneEdge.Change.RISING, power.update(true, true));
  }

  /** The power a module gives back after being loaded from a tag. */
  private static CsmRedstoneEdge saved(NBTTagCompound input) {
    TileEntityRedstoneTTS te = new TileEntityRedstoneTTS();
    te.readNBT(input);
    CsmRedstoneEdge power = new CsmRedstoneEdge();
    power.readFromNBT(te.writeNBT(new NBTTagCompound()), "pw");
    return power;
  }
}

package com.micatechnologies.minecraft.csm.lifesafety;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * A NAC booster follows its panel: the registry says whether it sounds, the panel's tile entity
 * how. And its links survive a save.
 */
class NacBoosterStateTest {

  private static NacBoosterState.PanelView panel(boolean alarm, boolean storm, boolean silenced,
      int zones) {
    return new NacBoosterState.PanelView(alarm, storm, silenced, zones, "csm:mills_firealarm",
        true);
  }

  @Test
  void quietWhenTheRegistryListsNothing() {
    // even a panel whose tile entity still says alarm: it has left the registry (reset, broken,
    // unloaded), so its booster stops
    assertSame(NacBoosterState.QUIET, NacBoosterState.resolve(false, false,
        panel(true, false, false, FireAlarmZones.ALL)));
    assertSame(NacBoosterState.QUIET, NacBoosterState.resolve(false, false, null));
  }

  @Test
  void followsTheLoadedPanelsDetail() {
    NacBoosterState s = NacBoosterState.resolve(true, false, panel(true, false, true, 0b110));
    assertTrue(s.alarm);
    assertFalse(s.storm);
    assertTrue(s.silenced);
    assertEquals(0b110, s.zones);
    assertEquals("csm:mills_firealarm", s.voiceSound);
    assertTrue(s.glitchy);
  }

  @Test
  void anUnreadablePanelSoundsEveryZoneUnsilenced() {
    NacBoosterState s = NacBoosterState.resolve(true, false, null);
    assertTrue(s.alarm);
    assertFalse(s.silenced);
    assertEquals(FireAlarmZones.ALL, s.zones);
    assertEquals(new TileEntityFireAlarmControlPanel().getCurrentSoundResourceName(),
        s.voiceSound, "the booster's fallback message is the panel's first");
  }

  @Test
  void stormFollowsWithoutZones() {
    NacBoosterState s = NacBoosterState.resolve(false, true, panel(false, true, false, 0));
    assertFalse(s.alarm);
    assertTrue(s.storm);
    assertEquals(0, s.zones);
    assertFalse(s.silenced, "silence is a fire alarm's, not the storm warning's");
    assertTrue(NacBoosterState.resolve(false, true, null).storm);
  }

  @Test
  void registryAndPanelMustAgree() {
    // the registry still lists the panel for a moment after a reset the tile entity has taken
    assertSame(NacBoosterState.QUIET, NacBoosterState.resolve(true, false,
        panel(false, false, false, 0)));
  }

  @Test
  void boosterLinksSurviveASave() {
    NBTTagCompound in = new NBTTagCompound();
    in.setIntArray("lp", new int[] {5, 64, 5});
    in.setIntArray("apps", new int[] {1, 2, 3, 4, 5, 6, 1, 2, 3});
    in.setIntArray("apZ", new int[] {4, 5, 6, 3, 9, 9, 9, 2});
    TileEntityFireAlarmNacBooster booster = new TileEntityFireAlarmNacBooster();
    booster.readNBT(in);

    assertEquals(new BlockPos(5, 64, 5), booster.getLinkedPanelPos());
    assertEquals(2, booster.getConnectedAppliances().size(), "a duplicate is dropped");
    assertEquals(3, booster.getApplianceZone(new BlockPos(4, 5, 6)));
    assertEquals(FireAlarmZones.GENERAL, booster.getApplianceZone(new BlockPos(1, 2, 3)));
    assertEquals(FireAlarmZones.GENERAL, booster.getApplianceZone(new BlockPos(9, 9, 9)),
        "a zone for an appliance not on the booster is dropped");

    NBTTagCompound out = booster.writeNBT(new NBTTagCompound());
    assertArrayEquals(new int[] {5, 64, 5}, out.getIntArray("lp"));
    assertArrayEquals(new int[] {1, 2, 3, 4, 5, 6}, out.getIntArray("apps"));
    assertArrayEquals(new int[] {4, 5, 6, 3}, out.getIntArray("apZ"));

    TileEntityFireAlarmNacBooster unlinked = new TileEntityFireAlarmNacBooster();
    unlinked.readNBT(new NBTTagCompound());
    assertNull(unlinked.getLinkedPanelPos());
    assertTrue(unlinked.isInTrouble(), "a booster with no panel is in trouble");
    assertFalse(unlinked.writeNBT(new NBTTagCompound()).hasKey("lp"));
  }

  @Test
  void panelIndexesItsBoosters() {
    NBTTagCompound in = new NBTTagCompound();
    TileEntityFireAlarmControlPanel panel = new TileEntityFireAlarmControlPanel();
    panel.readNBT(in);
    assertTrue(panel.addLinkedBooster(new BlockPos(1, 2, 3)));
    assertFalse(panel.addLinkedBooster(new BlockPos(1, 2, 3)));
    NBTTagCompound out = panel.writeNBT(new NBTTagCompound());
    TileEntityFireAlarmControlPanel again = new TileEntityFireAlarmControlPanel();
    again.readNBT(out);
    assertEquals(1, again.getLinkedBoosters().size());
    assertEquals(new BlockPos(1, 2, 3), again.getLinkedBoosters().get(0));
  }
}

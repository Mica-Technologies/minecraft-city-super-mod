package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.ICsmTileEntityProvider;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * Factory for horn strobes offering a CHOICE OF TWO tones, kept in the block's own metadata.
 * Everything but the strobe is {@link BlockFireAlarmSounderMetaSoundFactory}'s. A horn strobe with
 * more tones is a {@link BlockFireAlarmSoundIndexStrobeFactory}, and one with a fixed sound a
 * {@link BlockFireAlarmSounderStrobeFactory}.
 */
public class BlockFireAlarmSounderStrobeMetaSoundFactory
    extends BlockFireAlarmSounderMetaSoundFactory implements ICsmTileEntityProvider, IStrobeBlock {

  private final float[] strobeLensFrom;
  private final float[] strobeLensTo;
  private final boolean redSlowToggle;

  public BlockFireAlarmSounderStrobeMetaSoundFactory(String registryName, AxisAlignedBB boundingBox,
      float[] strobeLensFrom, float[] strobeLensTo, String[] soundResourceNames,
      String[] soundDisplayNames) {
    this(registryName, boundingBox, strobeLensFrom, strobeLensTo, soundResourceNames,
        soundDisplayNames, ALARM_HORN_SOUND, false);
  }

  /**
   * As above, for an appliance that is not a plain white-strobe horn: what its message calls the
   * sound, and whether its light is a red lamp that toggles slowly.
   */
  public BlockFireAlarmSounderStrobeMetaSoundFactory(String registryName, AxisAlignedBB boundingBox,
      float[] strobeLensFrom, float[] strobeLensTo, String[] soundResourceNames,
      String[] soundDisplayNames, String soundNoun, boolean redSlowToggle) {
    super(registryName, boundingBox, soundResourceNames, soundDisplayNames, soundNoun);
    this.strobeLensFrom = strobeLensFrom;
    this.strobeLensTo = strobeLensTo;
    this.redSlowToggle = redSlowToggle;
  }

  @Override
  public float[] getStrobeLensFrom() {
    return strobeLensFrom;
  }

  @Override
  public float[] getStrobeLensTo() {
    return strobeLensTo;
  }

  @Override
  public boolean isRedSlowToggleStrobe() {
    return redSlowToggle;
  }

  @Override
  public Class<? extends TileEntity> getTileEntityClass() {
    return TileEntityFireAlarmStrobe.class;
  }

  @Override
  public String getTileEntityName() {
    return "tileentityfirealarmstrobe";
  }

  @Override
  public TileEntity createNewTileEntity(World worldIn, int meta) {
    return new TileEntityFireAlarmStrobe();
  }
}

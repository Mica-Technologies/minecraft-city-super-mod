package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import com.micatechnologies.minecraft.csm.lifesafety.TileEntityFireAlarmSensor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * The remote annunciator's tile entity (#403): a fire alarm sensor's, which keeps the panel link,
 * with its own class so the face renderer is bound to annunciators alone and not to every pull
 * station and detector.
 *
 * <p>An annunciator placed before #403 loads on the server with the plain
 * {@link TileEntityFireAlarmSensor} its save names, which carries the status as well; the client
 * always builds this class from the block, so the face renders either way.</p>
 *
 * @since 2026.12
 */
public class TileEntityRemoteAnnunciator extends TileEntityFireAlarmSensor {

  /** How far off the LCD and LEDs are drawn: text this small is unreadable further away. */
  private static final double RENDER_DISTANCE_SQUARED = 32.0 * 32.0;

  private NBTTagCompound parsedFrom;
  private AnnunciatorStatus parsed;
  private AxisAlignedBB renderBox;

  // The face renderer's text, worked out once per status and clock minute rather than per frame
  AnnunciatorStatus faceFor;
  int faceMinute = -1;
  String[] faceText;

  /**
   * The status the panel last reported, parsed once per change.
   *
   * @return the status; an unlinked one before the first report
   */
  public AnnunciatorStatus getStatus() {
    NBTTagCompound tag = getAnnunciatorStatus();
    if (tag == null) {
      if (parsed == null || parsedFrom != null) {
        parsed = AnnunciatorStatus.unlinked(false);
        parsedFrom = null;
      }
      return parsed;
    }
    if (tag != parsedFrom) {
      parsed = AnnunciatorStatus.fromNbt(tag);
      parsedFrom = tag;
    }
    return parsed;
  }

  /** Nothing baked reads this tile entity: a sync never needs the chunk section rebuilt. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  @Override
  public double getMaxRenderDistanceSquared() {
    return RENDER_DISTANCE_SQUARED;
  }

  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    if (renderBox == null) {
      renderBox = new AxisAlignedBB(getPos());
    }
    return renderBox;
  }
}

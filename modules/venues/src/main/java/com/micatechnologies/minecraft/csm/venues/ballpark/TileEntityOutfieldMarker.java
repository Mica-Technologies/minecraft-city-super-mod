package com.micatechnologies.minecraft.csm.venues.ballpark;

import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.CsmText;
import com.micatechnologies.minecraft.csm.venues.av.AbstractVenueBoardTile;
import com.micatechnologies.minecraft.csm.venues.av.IVenueTextHolder;
import com.micatechnologies.minecraft.csm.venues.av.VenueColours;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * An outfield distance marker's number: {@code txt} (up to five characters, default 400) and
 * {@code fc}, its colour ({@link VenueColours}, default white). It does not tick; the number is
 * {@link TileEntityOutfieldMarkerRenderer}'s.
 *
 * @since 2026.10
 */
public class TileEntityOutfieldMarker extends AbstractVenueBoardTile implements IVenueTextHolder {

  static final int MAX = 5;

  private String text = "400";
  private int ink = VenueColours.WHITE;

  public String getText() {
    return text;
  }

  public int getInk() {
    return ink;
  }

  /** The way the wall faces, and whether it is the 45 degree one. */
  boolean diagonal() {
    if (world != null) {
      IBlockState s = world.getBlockState(pos);
      if (s.getBlock() instanceof BlockOutfieldWallMarker) {
        return s.getValue(BlockOutfieldWall.DIAGONAL);
      }
    }
    return false;
  }

  // --- IVenueTextHolder ----------------------------------------------------------------------

  @Override
  public int lineCount() {
    return 1;
  }

  @Override
  public int maxLength(int i) {
    return MAX;
  }

  @Override
  public String getLine(int i) {
    return text;
  }

  @Override
  public String lineCaption(int i) {
    return "gui.csm.venue_text.marker.0";
  }

  @Override
  public int choiceCount() {
    return 1;
  }

  @Override
  public int choiceRange(int i) {
    return VenueColours.COUNT;
  }

  @Override
  public int getChoice(int i) {
    return ink;
  }

  @Override
  public String choiceCaption(int i) {
    return "gui.csm.venue_text.choice.text";
  }

  @Override
  public String choiceValueKey(int i, int v) {
    return VenueColours.key(v);
  }

  @Override
  public void applyText(String[] lines, int[] choices) {
    if (IVenueTextHolder.given(lines, 0)) {
      text = CsmText.cleanAscii(lines[0], MAX);
    }
    if (IVenueTextHolder.given(choices, 0)) {
      ink = VenueColours.clamp(choices[0]);
    }
    sync();
  }

  // --- NBT -----------------------------------------------------------------------------------

  @Override
  public void readNBT(NBTTagCompound c) {
    String old = text + '\u0000' + ink;
    if (c.hasKey("txt")) {
      text = CsmText.cleanAscii(c.getString("txt"), MAX);
    }
    if (c.hasKey("fc")) {
      ink = VenueColours.clamp(c.getInteger("fc"));
    }
    if (!old.equals(text + '\u0000' + ink)) {
      textChanged();
    }
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound c) {
    c.setString("txt", text);
    c.setInteger("fc", ink);
    return c;
  }

  // --- rendering -----------------------------------------------------------------------------

  @Override
  public AxisAlignedBB getRenderBoundingBox() {
    return new AxisAlignedBB(pos.add(-2, 0, -2), pos.add(3, 2, 3));
  }

  @Override
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(192.0 * 192.0);
  }

  @Override
  protected void releaseLists() {
    TileEntityOutfieldMarkerRenderer.release(pos);
  }
}

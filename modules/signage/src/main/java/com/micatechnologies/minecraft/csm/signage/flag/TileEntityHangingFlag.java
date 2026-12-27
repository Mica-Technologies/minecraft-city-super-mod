package com.micatechnologies.minecraft.csm.signage.flag;

import com.micatechnologies.minecraft.csm.codeutils.AbstractTileEntity;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * What a hanging flag shows: a preset from {@link FlagCatalogue} ({@code preset}), or a custom
 * {@link FlagDesign} ({@code custom}), which wins when it is set. Both are plain strings in the
 * NBT, so a build script gives a flag its country with
 * {@code /blockdata x y z {preset:"jp"}} or {@code /csm flag set}.
 *
 * @since 2026.12
 */
public class TileEntityHangingFlag extends AbstractTileEntity {

  private static final String PRESET_KEY = "preset";
  private static final String CUSTOM_KEY = "custom";

  private String preset = FlagCatalogue.DEFAULT;
  private String custom = "";

  // The renderer's own notes. Plain fields, not @SideOnly ones: a stripped field with an
  // initialiser leaves the constructor writing to nothing on a dedicated server.
  /** Client: the design {@link #custom} parses to, and the text it was parsed from. */
  transient FlagDesign clientDesign;
  transient String clientDesignText;
  /** Client: the open cells between the rod and the ceiling, and the tick that was counted. */
  transient int clientDrop;
  transient long clientDropTick = -1L;

  @Override
  public void readNBT(NBTTagCompound compound) {
    String name = compound.getString(PRESET_KEY);
    preset = FlagCatalogue.get().find(name) != null ? name.toLowerCase(java.util.Locale.ROOT)
        : FlagCatalogue.DEFAULT;
    FlagDesign design = FlagDesign.parse(compound.getString(CUSTOM_KEY));
    custom = design == null ? "" : design.text();
  }

  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    compound.setString(PRESET_KEY, preset);
    compound.setString(CUSTOM_KEY, custom);
    return compound;
  }

  /** The preset's id; always one the catalogue has. */
  public String getPreset() {
    return preset;
  }

  /** The custom design's text, or empty when the flag shows its preset. */
  public String getCustom() {
    return custom;
  }

  /**
   * Sets what the flag shows. A preset the catalogue does not have, or a design that does not
   * parse, leaves that half as it was.
   *
   * @param newPreset a preset's id, or null to keep the one it has
   * @param newCustom a design, empty for none, or null to keep the one it has
   */
  public void set(String newPreset, String newCustom) {
    apply(newPreset, newCustom);
    if (world != null) {
      markDirtySync(world, pos, true);
    }
  }

  /**
   * Gives a flag placed this same tick its preset. It goes to the clients behind the block itself;
   * sent at once, as {@link #set} does, it would reach them first and be dropped with an error.
   *
   * @param newPreset a preset's id
   */
  void setAsPlaced(String newPreset) {
    apply(newPreset, "");
    if (world != null) {
      markDirtyQueueSync(world, pos);
    }
  }

  private void apply(String newPreset, String newCustom) {
    if (newPreset != null && FlagCatalogue.get().find(newPreset) != null) {
      preset = newPreset.toLowerCase(java.util.Locale.ROOT);
    }
    if (newCustom != null) {
      if (newCustom.trim().isEmpty()) {
        custom = "";
      } else {
        FlagDesign design = FlagDesign.parse(newCustom);
        if (design != null) {
          custom = design.text();
        }
      }
    }
  }

  /** Only the rod is baked, and nothing here changes it. */
  @Override
  protected long getBakedModelKey() {
    return 0L;
  }

  /** Whether this is the large flag; the small one otherwise. */
  public boolean isLarge() {
    Block block = world == null ? null : world.getBlockState(pos).getBlock();
    return !(block instanceof BlockHangingFlag) || ((BlockHangingFlag) block).isLarge();
  }

  @Override
  @SideOnly(Side.CLIENT)
  public AxisAlignedBB getRenderBoundingBox() {
    // the cloth hangs below the mount and reaches a block and a half to each side
    return new AxisAlignedBB(pos.getX() - 1.5, pos.getY() - 4.2, pos.getZ() - 1.5,
        pos.getX() + 2.5, pos.getY() + 1.0 + TileEntityHangingFlagRenderer.MAX_DROP,
        pos.getZ() + 2.5);
  }

  @Override
  @SideOnly(Side.CLIENT)
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(128.0 * 128.0);
  }
}

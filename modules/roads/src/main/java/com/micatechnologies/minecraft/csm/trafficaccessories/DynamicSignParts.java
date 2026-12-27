package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.CornerStyle;
import com.micatechnologies.minecraft.csm.trafficaccessories.guidesign.SignLightMode;
import java.util.List;
import net.minecraft.world.EnumSkyBlock;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** What the renderers of the dynamic guide and street signs have in common. */
@SideOnly(Side.CLIENT)
final class DynamicSignParts {

  /** Per-step chamfer for ROUND corners. Two stair steps approximate a small radius. */
  private static final float CORNER_STEP = 0.6f;

  /**
   * Effective sky light (0-15) at or below which {@link SignLightMode#NIGHT} lights a sign. 8 is
   * vanilla's own darkness threshold, which lands the switch-on at dusk.
   */
  private static final int LIGHT_NIGHT_SKY_THRESHOLD = 8;

  private DynamicSignParts() {
  }

  /**
   * Adds a plate, its corners notched for a rounded style: a horizontal and a vertical strip that
   * overlap in the middle and leave a {@link #CORNER_STEP} square gap at each outer corner. One
   * box when the style is SHARP or the plate is too small to notch.
   */
  static void addRectBoxes(List<RenderHelper.Box> boxes, float l, float b, float r, float t,
      float z1, float z2, CornerStyle style) {
    boolean canNotch = style == CornerStyle.ROUND
        && (r - l) > 2 * CORNER_STEP
        && (t - b) > 2 * CORNER_STEP;
    if (!canNotch) {
      boxes.add(new RenderHelper.Box(new float[]{l, b, z1}, new float[]{r, t, z2}));
      return;
    }
    float s = CORNER_STEP;
    boxes.add(new RenderHelper.Box(new float[]{l, b + s, z1}, new float[]{r, t - s, z2}));
    boxes.add(new RenderHelper.Box(new float[]{l + s, b, z1}, new float[]{r - s, t, z2}));
  }

  /**
   * Whether a sign that has lighting is lit right now.
   *
   * <p>NIGHT is a photocell: it reads the sky light actually reaching the sign, minus the
   * world's current skylight subtraction, so the lights come on at dusk, in a storm, and
   * inside a tunnel -- and stay off at noon in the open. A dimension with no sky (the
   * Nether) reads 0 and the lights simply stay on.</p>
   */
  static boolean isLit(SignLightMode mode, AbstractDynamicSignTileEntity<?> te) {
    if (mode == SignLightMode.ON) {
      return true;
    }
    if (mode == SignLightMode.REDSTONE) {
      return te.isPowered();
    }
    if (mode == SignLightMode.NIGHT) {
      // calculateSkylightSubtracted, NOT getSkylightSubtracted: the cached field behind the
      // getter is written once in the WorldClient constructor and never updated again, so on
      // the client it forever reports the sky as it was when the player joined. The
      // calculating call derives it from the celestial angle and the weather every time.
      int skyLevel = te.getWorld().getLightFor(EnumSkyBlock.SKY, te.getPos())
          - te.getWorld().calculateSkylightSubtracted(1.0f);
      return skyLevel <= LIGHT_NIGHT_SKY_THRESHOLD;
    }
    return false;
  }
}

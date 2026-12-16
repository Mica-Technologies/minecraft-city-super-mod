package com.micatechnologies.minecraft.csm.lifesafety;

import com.micatechnologies.minecraft.csm.codeutils.AbstractBlockRotatableNSEWUD;
import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderToggles;
import com.micatechnologies.minecraft.csm.codeutils.CsmRenderUtils;
import java.lang.reflect.Field;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;

/**
 * Lights the room when a fire alarm strobe fires, the way lightning lights the sky.
 *
 * <p>Everything {@link TileEntityFireAlarmStrobeRenderer} draws is an additive white quad. On a
 * wall that is already lit that reads as a flash; on an unlit one it only adds grey to black, and
 * the wall itself never shows. What a real strobe does to a dark room is show you the room, and
 * the only thing in this game that decides how bright a dark surface is drawn is the lightmap: the
 * 16x16 texture every block, entity and held item is multiplied by, indexed by its sky and block
 * light. So for the frames a strobe near the camera is firing, this lifts that texture's dark end
 * towards the flash's colour, and everything in view is drawn in its own texture, brighter.</p>
 *
 * <p>Vanilla lightning does the same thing but only to the sky column, so it does nothing under a
 * roof, and vanilla recomputes the texture once a tick, which is too coarse for a 75 ms flash. So
 * this works per frame: after vanilla has brought the texture up to date for the frame it rewrites
 * the colours, uploads them, and marks the texture stale so vanilla restores it on the next frame.
 * Nothing is left changed once the flash is over.</p>
 *
 * <p>The lightmap is one texture for the whole screen, so the lift cannot be local to a room. It
 * is made to behave as if it were by taking its strength from the camera: {@link #measure} runs a
 * few times a second and adds up, for the flashing strobes around the camera, how much of each
 * one's light would reach it, by distance and by whether anything solid stands between them. A
 * strobe behind a wall or a closed door lifts nothing. Surfaces that are already bright have
 * nowhere to go, so a strobe seen in daylight lights nothing either.</p>
 *
 * <p>The texture's rows are sky light, which is the one thing it knows about where a surface is:
 * under a roof or out in the open. A strobe in a room lifts the rows a room has and only a little
 * of the open-sky rows, so the street outside a window does not flash to the horizon with it.</p>
 *
 * <p>A shader pack that does its own lighting usually ignores this texture; under one the flash is
 * just what it was before.</p>
 */
@SideOnly(Side.CLIENT)
public final class StrobeRoomFlash {

  /** Past this many blocks a strobe adds nothing to the room the camera is in. */
  private static final double RANGE = 24.0;

  /** Distance at which a strobe lights the camera's surroundings at half strength. */
  private static final double HALF_STRENGTH_DISTANCE = 9.0;

  /** Ticks between measurements. The camera does not get far in a tenth of a second. */
  private static final int MEASURE_INTERVAL_TICKS = 2;

  /** How many of the nearest strobes get a line-of-sight test per measurement. */
  private static final int MAX_TRACED = 12;

  /** Step of the line-of-sight walk, in blocks. */
  private static final double TRACE_STEP = 0.25;

  /**
   * How much of the lift a strobe gives when its lens is hidden but the air a block in front of it
   * is not: the light is in the room, the camera just cannot see the appliance.
   */
  private static final float INDIRECT_SHARE = 0.6f;

  /**
   * The older red strobes are a lamp behind a red lens that stays on for half a second, not a
   * xenon tube. Lit at the strength of a flash the room would be red half the time.
   */
  private static final float RED_GLOW_SHARE = 0.3f;

  /** How long that lamp takes to come up and to die away, in milliseconds. */
  private static final long RED_RAMP_MS = 80L;

  /**
   * How many levels of sky light above the strobes' own still count as the same space: a room
   * with windows runs from the 14 at the glass down to nothing at the back wall.
   */
  private static final int SKY_ROWS_SHARED = 8;

  /** Over how many levels more the lift falls away to {@link #OPEN_SKY_SHARE}. */
  private static final int SKY_ROWS_FADE = 6;

  /**
   * What is left of the lift on surfaces far more open to the sky than the strobes are. Some of a
   * flash does get out of a window.
   */
  private static final float OPEN_SKY_SHARE = 0.25f;

  private static final float[] WHITE = {1.0f, 1.0f, 1.0f};

  // What the last measurement found, as red, green and blue from 0 to 1: the light reaching the
  // camera from the strobes that flash, and from the ones that glow.
  private static final float[] flashLight = new float[3];
  private static final float[] glowLight = new float[3];
  private static boolean anyLight;

  /** The lift each sky row of the lightmap takes, 0 to 1, for the strobes last measured. */
  private static final float[] skyRowShare = new float[16];

  private static final BlockPos[] nearest = new BlockPos[MAX_TRACED];
  private static final double[] nearestDistSq = new double[MAX_TRACED];
  private static final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

  private static int ticksUntilMeasure;

  // EntityRenderer's own lightmap, which it keeps private
  private static Field colorsField;
  private static Field textureField;
  private static Field staleField;
  private static boolean lookedUp;
  private static boolean unavailable;

  private StrobeRoomFlash() {}

  /** Forgets what was measured. Called when the strobe registry is cleared on disconnect. */
  public static void clear() {
    anyLight = false;
    ticksUntilMeasure = 0;
  }

  /** The Forge event handlers. Registered by the Life Safety client proxy. */
  public static final class Events {

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
        return;
      }
      if (ActiveStrobeRegistry.isEmpty()) {
        anyLight = false;
        return;
      }
      if (--ticksUntilMeasure > 0) {
        return;
      }
      ticksUntilMeasure = MEASURE_INTERVAL_TICKS;
      measure();
    }

    /**
     * The fog colour is worked out once at the start of each world pass, after the lightmap has
     * been brought up to date and before anything is drawn with it, and Forge has no event nearer
     * the lightmap than that.
     */
    @SubscribeEvent
    public void onFogColors(EntityViewRenderEvent.FogColors event) {
      if (!anyLight || unavailable) {
        return;
      }
      apply(event.getRenderer());
    }
  }

  /** Adds up the light reaching the camera from the strobes flashing around it. */
  private static void measure() {
    anyLight = false;
    Minecraft mc = Minecraft.getMinecraft();
    World world = mc.world;
    Entity camera = mc.getRenderViewEntity();
    if (world == null || camera == null || CsmPerformance.strobeRoomFlashStrength() <= 0.0f) {
      return;
    }
    Vec3d eye = camera.getPositionEyes(1.0f);

    // The nearest few, kept in order of distance. A building has hundreds of strobes flashing at
    // once and only the ones about the camera can matter, so the rest cost one subtraction each.
    int found = 0;
    for (BlockPos pos : ActiveStrobeRegistry.activePositions()) {
      double dx = pos.getX() + 0.5 - eye.x;
      double dy = pos.getY() + 0.5 - eye.y;
      double dz = pos.getZ() + 0.5 - eye.z;
      double distSq = dx * dx + dy * dy + dz * dz;
      if (distSq >= RANGE * RANGE) {
        continue;
      }
      if (found < MAX_TRACED) {
        found++;
      } else if (distSq >= nearestDistSq[MAX_TRACED - 1]) {
        continue;
      }
      // Into the last place, which is either free or the farthest kept, then up to its own
      int slot = found - 1;
      while (slot > 0 && nearestDistSq[slot - 1] > distSq) {
        nearest[slot] = nearest[slot - 1];
        nearestDistSq[slot] = nearestDistSq[slot - 1];
        slot--;
      }
      nearest[slot] = pos;
      nearestDistSq[slot] = distSq;
    }

    flashLight[0] = flashLight[1] = flashLight[2] = 0.0f;
    glowLight[0] = glowLight[1] = glowLight[2] = 0.0f;
    int skyAtStrobes = 0;
    for (int i = 0; i < found; i++) {
      BlockPos pos = nearest[i];
      nearest[i] = null;
      if (!world.isBlockLoaded(pos)) {
        continue;
      }
      IBlockState state = world.getBlockState(pos);
      Block block = state.getBlock();
      if (!(block instanceof IStrobeBlock)) {
        continue;
      }
      float reach = reach(world, eye, pos, state, Math.sqrt(nearestDistSq[i]));
      if (reach <= 0.0f) {
        continue;
      }
      skyAtStrobes = Math.max(skyAtStrobes, world.getLightFor(EnumSkyBlock.SKY, pos));
      IStrobeBlock strobe = (IStrobeBlock) block;
      float[] color = strobe.getStrobeColor();
      if (color == null || color.length < 3) {
        color = WHITE;
      }
      float[] into = strobe.isRedSlowToggleStrobe() ? glowLight : flashLight;
      into[0] += color[0] * reach;
      into[1] += color[1] * reach;
      into[2] += color[2] * reach;
    }
    for (int c = 0; c < 3; c++) {
      flashLight[c] = Math.min(flashLight[c], 1.0f);
      glowLight[c] = Math.min(glowLight[c], 1.0f);
      if (flashLight[c] > 0.004f || glowLight[c] > 0.004f) {
        anyLight = true;
      }
    }
    for (int row = 0; row < 16; row++) {
      float past = (float) (row - skyAtStrobes - SKY_ROWS_SHARED) / SKY_ROWS_FADE;
      skyRowShare[row] = 1.0f - (1.0f - OPEN_SKY_SHARE) * MathHelper.clamp(past, 0.0f, 1.0f);
    }
  }

  /** How much of one strobe's light reaches the camera, 0 to 1. */
  private static float reach(World world, Vec3d eye, BlockPos pos, IBlockState state,
      double distance) {
    double ratio = distance / HALF_STRENGTH_DISTANCE;
    // The inverse square a real light has, brought to nothing at the edge of the range so a strobe
    // walking out of range fades instead of switching off
    float falloff = (float) ((1.0 / (1.0 + ratio * ratio)) * Math.min(1.0,
        (RANGE - distance) / (RANGE * 0.25)));
    if (falloff <= 0.004f) {
      return 0.0f;
    }
    double cx = pos.getX() + 0.5;
    double cy = pos.getY() + 0.5;
    double cz = pos.getZ() + 0.5;
    if (clear(world, eye, cx, cy, cz, pos)) {
      return falloff;
    }
    if (state.getPropertyKeys().contains(AbstractBlockRotatableNSEWUD.FACING)) {
      EnumFacing facing = state.getValue(AbstractBlockRotatableNSEWUD.FACING);
      if (clear(world, eye, cx + facing.getXOffset(), cy + facing.getYOffset(),
          cz + facing.getZOffset(), pos)) {
        return falloff * INDIRECT_SHARE;
      }
    }
    return 0.0f;
  }

  /**
   * Whether light gets from a point to the camera. A full opaque cube stops it. So does the shape
   * of a block made of something solid, where the line crosses that shape: a closed door, a
   * partition, a slab. Glass and the like never do, which is why this is not a collision ray.
   */
  private static boolean clear(World world, Vec3d eye, double x, double y, double z,
      BlockPos self) {
    double dx = x - eye.x;
    double dy = y - eye.y;
    double dz = z - eye.z;
    double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
    int steps = (int) (length / TRACE_STEP);
    if (steps <= 0) {
      return true;
    }
    dx /= steps;
    dy /= steps;
    dz /= steps;
    Vec3d target = null;
    int lastX = Integer.MIN_VALUE;
    int lastY = 0;
    int lastZ = 0;
    for (int i = 1; i < steps; i++) {
      int bx = MathHelper.floor(eye.x + dx * i);
      int by = MathHelper.floor(eye.y + dy * i);
      int bz = MathHelper.floor(eye.z + dz * i);
      if (bx == lastX && by == lastY && bz == lastZ) {
        continue;
      }
      lastX = bx;
      lastY = by;
      lastZ = bz;
      if (bx == self.getX() && by == self.getY() && bz == self.getZ()) {
        continue;
      }
      probe.setPos(bx, by, bz);
      IBlockState state = world.getBlockState(probe);
      if (state.isOpaqueCube()) {
        return false;
      }
      // Glass by what it is made of, or by how it is drawn: a glazed door is iron with a pane in it
      if (!state.getMaterial().isOpaque()
          || state.getBlock().getRenderLayer() == BlockRenderLayer.TRANSLUCENT) {
        continue;
      }
      if (target == null) {
        target = new Vec3d(x, y, z);
      }
      RayTraceResult hit = state.collisionRayTrace(world, probe.toImmutable(), eye, target);
      if (hit != null) {
        return false;
      }
    }
    return true;
  }

  /** Lifts the lightmap for this frame, if a strobe near the camera is lit in it. */
  private static void apply(EntityRenderer renderer) {
    float strength = CsmPerformance.strobeRoomFlashStrength();
    if (strength <= 0.0f || CsmRenderToggles.skipStrobeRoomFlash) {
      return;
    }
    long t = CsmRenderUtils.gameMillis(null) % TileEntityFireAlarmStrobeRenderer.STROBE_CYCLE_MS;

    // The same 75 ms at full strength and 75 ms of fade the lens is drawn with
    float flash;
    if (CsmRenderToggles.strobeRoomFlashHold
        || t < TileEntityFireAlarmStrobeRenderer.STROBE_FLASH_MS) {
      flash = 1.0f;
    } else if (t < TileEntityFireAlarmStrobeRenderer.STROBE_FLASH_MS
        + TileEntityFireAlarmStrobeRenderer.STROBE_FADE_MS) {
      flash = 1.0f - (float) (t - TileEntityFireAlarmStrobeRenderer.STROBE_FLASH_MS)
          / TileEntityFireAlarmStrobeRenderer.STROBE_FADE_MS;
    } else {
      flash = 0.0f;
    }
    // The lens of a red strobe switches; the room it lights comes up and dies away with the lamp
    float glow;
    long redOn = TileEntityFireAlarmStrobeRenderer.STROBE_RED_ON_MS;
    if (CsmRenderToggles.strobeRoomFlashHold) {
      glow = 1.0f;
    } else if (t >= redOn) {
      glow = 0.0f;
    } else {
      glow = Math.min(1.0f, Math.min((float) t / RED_RAMP_MS, (float) (redOn - t) / RED_RAMP_MS));
    }
    glow *= RED_GLOW_SHARE;

    float liftR = Math.min(1.0f, flashLight[0] * flash + glowLight[0] * glow) * strength;
    float liftG = Math.min(1.0f, flashLight[1] * flash + glowLight[1] * glow) * strength;
    float liftB = Math.min(1.0f, flashLight[2] * flash + glowLight[2] * glow) * strength;
    if (liftR <= 0.004f && liftG <= 0.004f && liftB <= 0.004f) {
      return;
    }

    if (!lookedUp) {
      lookUp();
    }
    if (unavailable) {
      return;
    }
    try {
      // Stale means vanilla has not recomputed the colours since this last changed them: a second
      // world pass in the same frame. Lifting them again would compound.
      if (staleField.getBoolean(renderer)) {
        return;
      }
      int[] colors = (int[]) colorsField.get(renderer);
      DynamicTexture texture = (DynamicTexture) textureField.get(renderer);
      if (colors == null || texture == null) {
        return;
      }
      for (int i = 0; i < colors.length; i++) {
        int color = colors[i];
        // The texture is 16 rows of sky light by 16 columns of block light
        float share = skyRowShare[i >> 4 & 15];
        // Each channel moves part of the way to full, so a texel that is already bright barely
        // changes and one that is black takes the whole lift
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        r += (int) ((255 - r) * liftR * share);
        g += (int) ((255 - g) * liftG * share);
        b += (int) ((255 - b) * liftB * share);
        colors[i] = color & 0xFF000000 | r << 16 | g << 8 | b;
      }
      texture.updateDynamicTexture();
      // Have vanilla put it back on the next frame, whether or not this lifts it again then
      staleField.setBoolean(renderer, true);
    } catch (IllegalAccessException | RuntimeException e) {
      unavailable = true;
      LogManager.getLogger("csm").warn(
          "Fire alarm strobes will not light the room: the lightmap could not be changed", e);
    }
  }

  private static void lookUp() {
    lookedUp = true;
    try {
      // lightmapColors, lightmapTexture, lightmapUpdateNeeded
      colorsField = ObfuscationReflectionHelper.findField(EntityRenderer.class, "field_78504_Q");
      textureField = ObfuscationReflectionHelper.findField(EntityRenderer.class, "field_78513_d");
      staleField = ObfuscationReflectionHelper.findField(EntityRenderer.class, "field_78536_aa");
    } catch (RuntimeException e) {
      unavailable = true;
      LogManager.getLogger("csm").warn(
          "Fire alarm strobes will not light the room: the lightmap could not be found", e);
    }
  }
}

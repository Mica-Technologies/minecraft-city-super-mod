package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.Csm;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Keeps an animated emissive companion on the same frame as the texture it glows over.
 *
 * <p>A flashing sign's texture and its {@code _e} companion are two sprites with the same
 * {@code .mcmeta}. Vanilla ticks every sprite every tick, so the two stay in step by themselves.
 * A renderer that only animates the sprites it drew (Celeritas, and any other "smart
 * animations") does not: each sprite advances on the ticks it was marked visible, and the two
 * are not marked alike. The block's item in a hand, a hotbar or a recipe viewer draws the base
 * texture alone, and one long frame can lose a tick for one sprite and not the other. From then
 * on the LEDs light at world brightness on one tick and their glow fires on another, which reads
 * as two glow layers fighting each other.</p>
 *
 * <p>After the atlas has ticked, each companion is set to its base's place in the animation, and
 * its frame is uploaded if that changed what it shows. The base is the clock; a companion never
 * runs by itself.</p>
 */
@SideOnly(Side.CLIENT)
public final class CsmEmissiveAnimationSync {

  /** A base sprite and its companion, both animated on the same timing. */
  private static final class Pair {

    final TextureAtlasSprite base;
    final TextureAtlasSprite glow;
    final AnimationMetadataSection glowTiming;

    Pair(TextureAtlasSprite base, TextureAtlasSprite glow, AnimationMetadataSection glowTiming) {
      this.base = base;
      this.glow = glow;
      this.glowTiming = glowTiming;
    }
  }

  private static volatile List<Pair> pairs = new ArrayList<>();

  private static Field frameCounter;
  private static Field tickCounter;
  private static Field animationMetadata;
  /** False once the sprite fields could not be reached or a sync threw: nothing is forced. */
  private static boolean usable = true;

  private CsmEmissiveAnimationSync() {
  }

  /** Forgets the pairs of the atlas being replaced. */
  static void clear() {
    pairs = new ArrayList<>();
  }

  /**
   * Takes the animated pairs out of the stitched companions.
   *
   * @param companions each base sprite's companion
   */
  static void collect(Map<TextureAtlasSprite, TextureAtlasSprite> companions) {
    List<Pair> found = new ArrayList<>();
    if (usable && fields()) {
      for (Map.Entry<TextureAtlasSprite, TextureAtlasSprite> entry : companions.entrySet()) {
        TextureAtlasSprite base = entry.getKey();
        TextureAtlasSprite glow = entry.getValue();
        if (!base.hasAnimationMetadata() || !glow.hasAnimationMetadata()) {
          continue;
        }
        try {
          AnimationMetadataSection baseTiming =
              (AnimationMetadataSection) animationMetadata.get(base);
          AnimationMetadataSection glowTiming =
              (AnimationMetadataSection) animationMetadata.get(glow);
          if (sameTiming(baseTiming, base.getFrameCount(), glowTiming, glow.getFrameCount())) {
            found.add(new Pair(base, glow, glowTiming));
          }
        } catch (IllegalAccessException | RuntimeException e) {
          disable(e);
          break;
        }
      }
    }
    pairs = found;
    Csm.getLogger().info("Emissive overlays: " + found.size()
        + " animated companions follow their base texture's frame");
  }

  /**
   * Whether two sprites step through their frames alike, so that one's place in the animation is
   * a valid place in the other's.
   */
  static boolean sameTiming(AnimationMetadataSection a, int aFrames, AnimationMetadataSection b,
      int bFrames) {
    if (a == null || b == null || a.isInterpolate() || b.isInterpolate()) {
      return false;
    }
    int aSteps = a.getFrameCount() == 0 ? aFrames : a.getFrameCount();
    int bSteps = b.getFrameCount() == 0 ? bFrames : b.getFrameCount();
    if (aSteps != bSteps || aSteps < 2) {
      return false;
    }
    if (a.getFrameCount() == 0 || b.getFrameCount() == 0) {
      // No frame list: every frame in order, each for the default time.
      return a.getFrameCount() == b.getFrameCount() && a.getFrameTime() == b.getFrameTime();
    }
    for (int i = 0; i < aSteps; i++) {
      if (a.getFrameIndex(i) != b.getFrameIndex(i)
          || a.getFrameTimeSingle(i) != b.getFrameTimeSingle(i)) {
        return false;
      }
    }
    return true;
  }

  /** Runs after the atlas has ticked its sprites. */
  @SubscribeEvent
  public static void onClientTick(TickEvent.ClientTickEvent event) {
    List<Pair> current = pairs;
    if (event.phase != TickEvent.Phase.END || current.isEmpty() || !usable) {
      return;
    }
    try {
      boolean bound = false;
      for (Pair pair : current) {
        int frame = frameCounter.getInt(pair.base);
        int tick = tickCounter.getInt(pair.base);
        int glowFrame = frameCounter.getInt(pair.glow);
        if (glowFrame == frame && tickCounter.getInt(pair.glow) == tick) {
          continue;
        }
        frameCounter.setInt(pair.glow, frame);
        tickCounter.setInt(pair.glow, tick);
        if (glowFrame == frame) {
          continue;
        }
        int shown = shownFrame(pair, glowFrame);
        int wanted = shownFrame(pair, frame);
        if (wanted == shown || wanted < 0 || wanted >= pair.glow.getFrameCount()) {
          continue;
        }
        int[][] data = pair.glow.getFrameTextureData(wanted);
        if (data == null) {
          continue;
        }
        if (!bound) {
          Minecraft.getMinecraft().getTextureManager()
              .bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
          bound = true;
        }
        TextureUtil.uploadTextureMipmap(data, pair.glow.getIconWidth(), pair.glow.getIconHeight(),
            pair.glow.getOriginX(), pair.glow.getOriginY(), false, false);
      }
    } catch (IllegalAccessException | RuntimeException e) {
      disable(e);
    }
  }

  private static int shownFrame(Pair pair, int step) {
    return pair.glowTiming.getFrameCount() == 0 ? step : pair.glowTiming.getFrameIndex(step);
  }

  private static boolean fields() {
    if (frameCounter != null) {
      return true;
    }
    try {
      frameCounter = field("field_110973_g", "frameCounter");
      tickCounter = field("field_110983_h", "tickCounter");
      animationMetadata = field("field_110982_k", "animationMetadata");
      return true;
    } catch (ReflectiveOperationException | RuntimeException e) {
      disable(e);
      return false;
    }
  }

  private static Field field(String srg, String mcp) throws NoSuchFieldException {
    try {
      return ObfuscationReflectionHelper.findField(TextureAtlasSprite.class, srg);
    } catch (RuntimeException srgFailed) {
      Field f = TextureAtlasSprite.class.getDeclaredField(mcp);
      f.setAccessible(true);
      return f;
    }
  }

  private static void disable(Throwable cause) {
    usable = false;
    pairs = new ArrayList<>();
    Csm.getLogger().warn("Emissive overlays: animated companions are left to run by themselves ("
        + cause + ")");
  }
}

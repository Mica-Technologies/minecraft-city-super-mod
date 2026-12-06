package com.micatechnologies.minecraft.csm.lifesafety.fireprotection;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Lights a remote annunciator's face (#403): the backlit 4 x 20 LCD with the top event and its
 * "1/N" counter (or SYSTEM NORMAL and the time), and the five LEDs, flashing where the panel has
 * something not yet acknowledged. The keypad itself is the baked model; this draws only what
 * changes, in a few immediate-mode quads and at most five strings, so nothing is cached in a
 * display list. The text is worked out once per status change and clock minute, not per frame.
 *
 * <p>Positions are those of {@code gen_fire_protection.py}'s ANN_* face layout, in pixels of the
 * model facing north: x = 14 - fx / 8, y = 13 - fy / 8 for a face texel (fx, fy).</p>
 *
 * @since 2026.12
 */
@SideOnly(Side.CLIENT)
public class TileEntityRemoteAnnunciatorRenderer
    extends TileEntitySpecialRenderer<TileEntityRemoteAnnunciator> {

  private static final float PX = 1f / 16f;
  /** The front of the keypad, and the layers drawn just off it toward the viewer. */
  private static final float FACE_Z = 14 * PX;
  private static final float BACKLIGHT_Z = FACE_Z - 0.0015f;
  private static final float LED_Z = FACE_Z - 0.0020f;
  private static final float TEXT_Z = FACE_Z - 0.0025f;

  /** The LCD window: left and top as seen, in pixels. */
  private static final float LCD_LEFT = 13.25f;
  private static final float LCD_RIGHT = 5.75f;
  private static final float LCD_TOP = 11.75f;
  private static final float LCD_BOTTOM = 9.0f;
  private static final float LCD_PAD = 0.15f;

  /** The LEDs' centres, top to bottom: AC power, alarm, supervisory, trouble, silenced. */
  private static final float LED_X = 4.5f;
  private static final float[] LED_Y = {11.6875f, 10.9375f, 10.1875f, 9.4375f, 8.6875f};
  private static final float LED_HALF = 0.2f;
  private static final int[] LED_COLOURS = {0x3CE03C, 0xFF3020, 0xFFC020, 0xFFC020, 0xFFC020};

  private static final int BACKLIGHT = 0xA8C860;
  private static final int BACKLIGHT_UNLINKED = 0x6E8048;
  private static final int TEXT = 0x1A2410;

  /** Font units across the 20 columns: 6 a character. */
  private static final float TEXT_UNITS = AnnunciatorStatus.LCD_COLUMNS * 6f;
  /** Font units down the 4 lines: 9 a line, less the last line's spacing. */
  private static final float TEXT_ROWS_UNITS = AnnunciatorStatus.LCD_ROWS * 9f - 1f;

  @Override
  public void render(TileEntityRemoteAnnunciator te, double x, double y, double z,
      float partialTicks, int destroyStage, float alpha) {
    World world = te.getWorld();
    if (world == null) {
      return;
    }
    IBlockState state = world.getBlockState(te.getPos());
    if (!(state.getBlock() instanceof BlockRemoteAnnunciator)) {
      return;
    }
    AnnunciatorStatus status = te.getStatus();
    boolean flashOn = (world.getTotalWorldTime() / 10) % 2 == 0;

    float lastX = OpenGlHelper.lastBrightnessX;
    float lastY = OpenGlHelper.lastBrightnessY;
    GlStateManager.pushMatrix();
    GlStateManager.translate(x + 0.5, y, z + 0.5);
    GlStateManager.rotate(-yRotation(state.getValue(BlockRemoteAnnunciator.FACING)), 0F, 1F, 0F);
    GlStateManager.translate(-0.5, 0, -0.5);
    GlStateManager.disableLighting();
    GlStateManager.disableCull();
    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240f, 240f);

    // The backlight and the lit LEDs
    GlStateManager.disableTexture2D();
    Tessellator tessellator = Tessellator.getInstance();
    BufferBuilder buffer = tessellator.getBuffer();
    buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
    quad(buffer, LCD_RIGHT * PX, LCD_BOTTOM * PX, LCD_LEFT * PX, LCD_TOP * PX, BACKLIGHT_Z,
        status.canOperate() ? BACKLIGHT : BACKLIGHT_UNLINKED);
    int[] leds = {status.powerLed(), status.alarmLed(), status.supervisoryLed(),
        status.troubleLed(), status.silencedLed()};
    for (int i = 0; i < leds.length; i++) {
      boolean lit = leds[i] == AnnunciatorStatus.LED_ON
          || (leds[i] == AnnunciatorStatus.LED_FLASH && flashOn);
      if (lit) {
        quad(buffer, (LED_X - LED_HALF) * PX, (LED_Y[i] - LED_HALF) * PX,
            (LED_X + LED_HALF) * PX, (LED_Y[i] + LED_HALF) * PX, LED_Z, LED_COLOURS[i]);
      }
    }
    tessellator.draw();
    GlStateManager.enableTexture2D();

    // The four lines of the LCD, and the counter or clock at the right of the first
    String[] text = faceText(te, status, world);
    FontRenderer font = Minecraft.getMinecraft().fontRenderer;
    float scale = ((LCD_LEFT - LCD_RIGHT - 2 * LCD_PAD) * PX) / TEXT_UNITS;
    float scaleY = ((LCD_TOP - LCD_BOTTOM - 2 * LCD_PAD) * PX) / TEXT_ROWS_UNITS;
    GlStateManager.pushMatrix();
    GlStateManager.translate((LCD_LEFT - LCD_PAD) * PX, (LCD_TOP - LCD_PAD) * PX, TEXT_Z);
    GlStateManager.rotate(180F, 0F, 1F, 0F);
    GlStateManager.scale(scale, -scaleY, scale);
    GlStateManager.depthMask(false);
    for (int row = 0; row < AnnunciatorStatus.LCD_ROWS; row++) {
      if (!text[row].isEmpty()) {
        font.drawString(text[row], 0, row * 9, TEXT);
      }
    }
    String corner = text[AnnunciatorStatus.LCD_ROWS];
    if (!corner.isEmpty()) {
      font.drawString(corner, (int) TEXT_UNITS - font.getStringWidth(corner), 0, TEXT);
    }
    GlStateManager.depthMask(true);
    GlStateManager.popMatrix();

    OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    GlStateManager.enableCull();
    GlStateManager.enableLighting();
    GlStateManager.color(1f, 1f, 1f, 1f);
    GlStateManager.popMatrix();
  }

  /**
   * The LCD's four lines and then the corner text at the right of the first: the top event, with
   * "1/N" when there are more; or SYSTEM NORMAL, the panel's model and the time of day.
   */
  private static String[] faceText(TileEntityRemoteAnnunciator te, AnnunciatorStatus status,
      World world) {
    int minute = status.isNormal() ? (int) ((world.getWorldTime() % 24000L) * 60 / 1000) : -1;
    if (te.faceText != null && te.faceFor == status && te.faceMinute == minute) {
      return te.faceText;
    }
    List<AnnunciatorStatus.Event> events = status.events(
        TileEntityRemoteAnnunciatorRenderer::deviceName);
    AnnunciatorStatus.Event top = events.get(0);
    String[] text = new String[AnnunciatorStatus.LCD_ROWS + 1];
    for (int row = 0; row < AnnunciatorStatus.LCD_ROWS; row++) {
      text[row] = top.line(row);
    }
    text[AnnunciatorStatus.LCD_ROWS] = status.isNormal() ? clock(minute)
        : AnnunciatorStatus.counter(1, events.size());
    te.faceText = text;
    te.faceFor = status;
    te.faceMinute = minute;
    return text;
  }

  /** A minute of the Minecraft day as a 12-hour clock: tick 0 is 6:00 AM. */
  static String clock(int minuteOfDay) {
    int total = (minuteOfDay + 6 * 60) % (24 * 60);
    int hour = total / 60;
    int minute = total % 60;
    int h12 = hour % 12 == 0 ? 12 : hour % 12;
    return h12 + ":" + (minute < 10 ? "0" : "") + minute + (hour < 12 ? "A" : "P");
  }

  /** A device's localised name from its registry name, or empty if it is not a block. */
  static String deviceName(String registryName) {
    Block block = Block.getBlockFromName(registryName);
    return block == null ? "" : block.getLocalizedName();
  }

  private static void quad(BufferBuilder buffer, float x0, float y0, float x1, float y1, float z,
      int rgb) {
    int r = (rgb >> 16) & 0xFF;
    int g = (rgb >> 8) & 0xFF;
    int b = rgb & 0xFF;
    buffer.pos(x0, y0, z).color(r, g, b, 255).endVertex();
    buffer.pos(x1, y0, z).color(r, g, b, 255).endVertex();
    buffer.pos(x1, y1, z).color(r, g, b, 255).endVertex();
    buffer.pos(x0, y1, z).color(r, g, b, 255).endVertex();
  }

  private static float yRotation(EnumFacing facing) {
    switch (facing) {
      case EAST:
        return 90f;
      case SOUTH:
        return 180f;
      case WEST:
        return 270f;
      default:
        return 0f;
    }
  }

  @Override
  public boolean isGlobalRenderer(TileEntityRemoteAnnunciator te) {
    return false;
  }
}

package com.micatechnologies.minecraft.csm.codeutils;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Shared helpers for safe network packet decoding and server-side validation of
 * client-to-server packets.
 *
 * <p>Decode helpers ({@link #readBoundedBytes}, {@link #readBoundedString},
 * {@link #readBoundedCount}) guard against allocation attacks: a length-prefixed payload's
 * claimed length is attacker-controlled, so it must be validated against both a caller-supplied
 * maximum and the bytes actually available in the buffer <em>before</em> any allocation.
 * Throwing {@link IndexOutOfBoundsException} from {@code fromBytes} is the correct failure
 * mode — netty/FML treats the packet as malformed and disconnects the sender.</p>
 *
 * <p>Validation helpers ({@link #canPlayerReach}, {@link #isPlayerWithin}, {@link #mayEdit},
 * {@link #isOperatorOrCreative}) implement the standard server-side checks every client-to-server
 * block-targeting packet handler must run before mutating world state. See the security review in
 * {@code assets/docs/agent_progress/PERFORMANCE_IMPROVEMENT_PLAN.md} (§16).</p>
 *
 * @author Mica Technologies
 * @since 2026.6
 */
public final class CsmPacketUtils {

  /**
   * Squared maximum distance (8 blocks) a player may be from a block to edit it via a packet.
   * Matches vanilla container interaction distance.
   */
  private static final double MAX_REACH_DISTANCE_SQ = 64.0;

  private CsmPacketUtils() {
  }

  /**
   * Reads an int-prefixed byte array, rejecting negative, oversized, or lying length prefixes
   * before allocating.
   *
   * @param buf    the buffer to read from
   * @param maxLen the maximum acceptable length in bytes
   *
   * @return the decoded bytes
   *
   * @throws IndexOutOfBoundsException if the claimed length is negative, exceeds {@code maxLen},
   *                                   or exceeds the bytes actually remaining in the buffer
   */
  public static byte[] readBoundedBytes(ByteBuf buf, int maxLen) {
    int len = buf.readInt();
    if (len < 0 || len > maxLen || len > buf.readableBytes()) {
      throw new IndexOutOfBoundsException(
          "Bad byte array length " + len + " (max " + maxLen + ", readable "
              + buf.readableBytes() + ")");
    }
    byte[] bytes = new byte[len];
    buf.readBytes(bytes);
    return bytes;
  }

  /**
   * Reads an int-prefixed UTF-8 string, rejecting negative, oversized, or lying length prefixes
   * before allocating.
   *
   * @param buf    the buffer to read from
   * @param maxLen the maximum acceptable length in bytes
   *
   * @return the decoded string
   *
   * @throws IndexOutOfBoundsException if the claimed length is invalid (see
   *                                   {@link #readBoundedBytes})
   */
  public static String readBoundedString(ByteBuf buf, int maxLen) {
    return new String(readBoundedBytes(buf, maxLen), StandardCharsets.UTF_8);
  }

  /**
   * Writes a string the way {@link #readBoundedString} reads it: an int byte count, then the UTF-8
   * bytes. Text over the limit is cut as {@link #truncateUtf8} does, so a reader with the same
   * limit always accepts it.
   *
   * @param buf      the buffer to write to
   * @param value    the text; {@code null} is written as an empty string
   * @param maxBytes the limit the reader uses, in bytes
   */
  public static void writeBoundedString(ByteBuf buf, @Nullable String value, int maxBytes) {
    writeBytes(buf, truncateUtf8(value, maxBytes).getBytes(StandardCharsets.UTF_8));
  }

  /**
   * Writes bytes the way {@link #readBoundedBytes} reads them: an int count, then the bytes. The
   * caller keeps them within the reader's limit; over it, the other end drops the connection.
   *
   * @param buf   the buffer to write to
   * @param bytes the bytes
   */
  public static void writeBytes(ByteBuf buf, byte[] bytes) {
    buf.writeInt(bytes.length);
    buf.writeBytes(bytes);
  }

  /**
   * The constant a packet's ordinal stands for.
   *
   * @param values  the enum's {@code values()}
   * @param ordinal the ordinal as received
   *
   * @return the constant, or {@code null} if there is none of that ordinal
   */
  @Nullable
  public static <E extends Enum<E>> E enumAt(E[] values, int ordinal) {
    return ordinal >= 0 && ordinal < values.length ? values[ordinal] : null;
  }

  /**
   * Cuts a string to at most {@code maxBytes} of UTF-8, always between whole characters.
   *
   * @param value    the text; {@code null} gives an empty string
   * @param maxBytes the most bytes the result may take when encoded as UTF-8
   *
   * @return {@code value} itself if it fits, otherwise its longest start that does
   */
  public static String truncateUtf8(@Nullable String value, int maxBytes) {
    if (value == null) {
      return "";
    }
    int bytes = 0;
    int end = 0;
    while (end < value.length()) {
      int codePoint = value.codePointAt(end);
      bytes += utf8Length(codePoint);
      if (bytes > maxBytes) {
        return value.substring(0, end);
      }
      end += Character.charCount(codePoint);
    }
    return value;
  }

  private static int utf8Length(int codePoint) {
    if (codePoint < 0x80) {
      return 1;
    }
    if (codePoint < 0x800) {
      return 2;
    }
    if (codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE) {
      return 1; // half a pair on its own is encoded as '?'
    }
    return codePoint < 0x10000 ? 3 : 4;
  }

  /**
   * Reads an int element count for a length-prefixed list, rejecting negative, oversized, or
   * lying counts before the caller allocates a collection sized to it.
   *
   * @param buf             the buffer to read from
   * @param maxCount        the maximum acceptable element count
   * @param bytesPerElement the minimum encoded size of one element, used to reject counts that
   *                        could not possibly fit in the remaining buffer
   *
   * @return the validated element count
   *
   * @throws IndexOutOfBoundsException if the claimed count is negative, exceeds
   *                                   {@code maxCount}, or implies more payload than remains in
   *                                   the buffer
   */
  public static int readBoundedCount(ByteBuf buf, int maxCount, int bytesPerElement) {
    int count = buf.readInt();
    if (count < 0 || count > maxCount
        || (long) count * bytesPerElement > buf.readableBytes()) {
      throw new IndexOutOfBoundsException(
          "Bad element count " + count + " (max " + maxCount + ", readable "
              + buf.readableBytes() + ")");
    }
    return count;
  }

  /**
   * Checks whether the player may edit the block at {@code pos} via a packet: the chunk must
   * already be loaded (a client packet must never force-load chunks) and the player must be
   * within standard interaction reach (8 blocks).
   *
   * @param player the sending player
   * @param pos    the targeted block position
   *
   * @return true if the handler may proceed
   */
  public static boolean canPlayerReach(EntityPlayerMP player, BlockPos pos) {
    if (player == null || pos == null) {
      return false;
    }
    World world = player.world;
    if (world == null || !world.isBlockLoaded(pos)) {
      return false;
    }
    return player.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
        <= MAX_REACH_DISTANCE_SQ;
  }

  /**
   * Checks whether the player is within a distance of their own of a block whose chunk is loaded,
   * for a machine that has to be stood at. The distance is to the block's lowest corner, as
   * {@code Entity.getDistanceSq(BlockPos)} has it, not to its middle.
   *
   * @param player the sending player
   * @param pos    the targeted block position
   * @param blocks the greatest distance, in blocks
   *
   * @return true if the player is that near
   */
  public static boolean isPlayerWithin(EntityPlayerMP player, BlockPos pos, double blocks) {
    return player.world.isBlockLoaded(pos) && player.getDistanceSq(pos) <= blocks * blocks;
  }

  /**
   * Checks whether the player may change the block at {@code pos} via a packet: everything
   * {@link #canPlayerReach} asks, and also that the player is not a spectator, may build (which
   * adventure mode does not allow), and that the position is outside spawn protection and inside
   * the world border. Use this for packets that change a block's settings, and
   * {@link #canPlayerReach} for things any visitor may use, such as paying at a machine.
   *
   * <p>It posts no Forge events, so it does not ask claim mods.</p>
   *
   * @param player the sending player
   * @param pos    the targeted block position
   *
   * @return true if the handler may change the block
   */
  public static boolean mayEdit(EntityPlayerMP player, BlockPos pos) {
    return canPlayerReach(player, pos) && !player.isSpectator()
        && player.capabilities.allowEdit && player.world.isBlockModifiable(player, pos);
  }

  /**
   * Checks whether the player is a level-2 operator or in creative mode. Used to gate
   * infrastructure configuration packets whose GUIs are op/creative-gated in-world, and the clicks
   * and tools that change the same settings.
   *
   * @param player the player
   *
   * @return true if the player is an operator or in creative mode
   */
  public static boolean isOperatorOrCreative(EntityPlayer player) {
    return player != null && (player.canUseCommand(2, "") || player.isCreative());
  }
}

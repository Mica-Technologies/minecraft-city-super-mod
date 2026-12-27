package com.micatechnologies.minecraft.csm.novelties;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Plays and stops the old record players' tracks on the client. It keeps the sound each one
 * started, so that it, and no other record player's, can be stopped.
 *
 * @version 1.0
 * @since 2026.12
 */
public class RecordPlayerPacketHandler implements IMessageHandler<RecordPlayerPacket, IMessage> {

  /**
   * The track each record player last started, by position. Not marked client-only: the server
   * loads this class to register the packet, and would run the initializer of a field that had
   * been stripped.
   */
  private static final Map<BlockPos, ISound> PLAYING = new HashMap<>();

  @Override
  public IMessage onMessage(RecordPlayerPacket message, MessageContext ctx) {
    Minecraft.getMinecraft().addScheduledTask(() -> handle(message));
    return null;
  }

  @SideOnly(Side.CLIENT)
  private static void handle(RecordPlayerPacket message) {
    BlockPos pos = message.getPos();
    ISound before = PLAYING.remove(pos);
    if (before != null) {
      Minecraft.getMinecraft().getSoundHandler().stopSound(before);
    }
    if (message.getTrack() == RecordPlayerPacket.STOPPED) {
      return;
    }
    SoundEvent event = message.getTrack() == RecordPlayerPacket.TRACK_TWO
        ? FurnishingsSounds.OLDRECORDPLAYER2.getSoundEvent()
        : FurnishingsSounds.OLDRECORDPLAYER.getSoundEvent();
    if (event != null) {
      ISound sound = new PositionedSoundRecord(event, SoundCategory.BLOCKS, 1.0F, 1.0F, pos);
      PLAYING.put(pos, sound);
      Minecraft.getMinecraft().getSoundHandler().playSound(sound);
    }
  }

  /** Forgets every track; the game itself silences them on leaving a world. */
  @SideOnly(Side.CLIENT)
  public static void clear() {
    PLAYING.clear();
  }
}

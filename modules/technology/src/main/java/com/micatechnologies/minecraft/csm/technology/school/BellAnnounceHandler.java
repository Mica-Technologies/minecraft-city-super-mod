package com.micatechnologies.minecraft.csm.technology.school;

import com.micatechnologies.minecraft.csm.codeutils.CsmTts;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Client side of {@link BellAnnouncePacket}: speaks the text through {@link CsmTts} (the Text to
 * Speech module's voice when it is installed, the system narrator when not), which limits how
 * often a server may speak ({@link CsmTts#sayFromServer}).
 *
 * @since 2026.10
 */
public class BellAnnounceHandler implements IMessageHandler<BellAnnouncePacket, IMessage> {

  @Override
  public IMessage onMessage(BellAnnouncePacket message, MessageContext ctx) {
    Minecraft.getMinecraft().addScheduledTask(() -> speak(message.getText()));
    return null;
  }

  @SideOnly(Side.CLIENT)
  private static void speak(String text) {
    if (text == null || text.isEmpty()) {
      return;
    }
    CsmTts.sayFromServer(text, CsmTts.getDefaultVoice());
  }
}

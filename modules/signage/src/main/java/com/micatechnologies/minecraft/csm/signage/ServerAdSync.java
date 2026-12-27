package com.micatechnologies.minecraft.csm.signage;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The server's side of sending its ads: the catalogue to every player as they join, and an ad's
 * file, in chunks, to a player who asks for it.
 *
 * <p>A request is the one thing here a hostile client controls, so it is answered only when the
 * index is in the catalogue, not sooner than {@link #MIN_GAP_MILLIS} after the player's last, and
 * while the player has been sent less than twice the whole catalogue this session -- an honest
 * client downloads each ad once and caches it. Anything else gets an empty, refusing chunk, so
 * the client stops waiting.</p>
 *
 * <p>A file is sent a few chunks a tick, and only while the player's connection keeps up. Queued
 * whole, a large ad on a slow line held up everything behind it, the keep-alive included, and the
 * player was timed out.</p>
 */
public final class ServerAdSync {

  /** The shortest time between two requests from one player. */
  static final long MIN_GAP_MILLIS = 250;

  /** The most chunks sent to one player in a tick. */
  private static final int CHUNKS_PER_TICK = 4;

  /** What a player has asked for and been sent this session. */
  private static final class Session {

    long lastRequest;
    long sentBytes;
    /** The ad on its way, or {@code null}, its index and how much of it has gone. */
    @Nullable
    ServerAds.Ad sending;
    int index;
    int offset;
  }

  private static final Map<UUID, Session> PLAYERS = new ConcurrentHashMap<>();

  /** The event handler; an instance, since the bus wants one for non-static methods. */
  public static final class Events {

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
      if (event.player instanceof EntityPlayerMP) {
        CsmSignage.NETWORK.sendTo(new ServerAdPackets.Catalogue(ServerAds.catalogue()),
            (EntityPlayerMP) event.player);
      }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
      if (event.phase == TickEvent.Phase.END) {
        sendMore();
      }
    }
  }

  private ServerAdSync() {
  }

  /** Forgets a player who has left. */
  static void forget(UUID player) {
    PLAYERS.remove(player);
  }

  /** Answers a player's request for ad {@code index}. On the server thread. */
  static void serve(EntityPlayerMP player, int index) {
    List<ServerAds.Ad> ads = ServerAds.catalogue();
    long now = System.currentTimeMillis();
    Session session = PLAYERS.computeIfAbsent(player.getUniqueID(), id -> new Session());
    long budget = 2L * totalBytes(ads);
    boolean ok = SignageConfig.isServerAdsAllowed() && index < ads.size()
        && now - session.lastRequest >= MIN_GAP_MILLIS && session.sentBytes < budget;
    if (!ok) {
      // Not counted as a request: a client only a little early would otherwise be put back again.
      CsmSignage.NETWORK.sendTo(new ServerAdPackets.Chunk(index, 0, 0, new byte[0]), player);
      return;
    }
    session.lastRequest = now;
    session.sending = ads.get(index);
    session.index = index;
    session.offset = 0;
    send(player, session);
  }

  /** Sends the next chunks of every ad on its way. */
  private static void sendMore() {
    for (Map.Entry<UUID, Session> e : PLAYERS.entrySet()) {
      Session session = e.getValue();
      if (session.sending == null) {
        continue;
      }
      MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
      EntityPlayerMP player = server == null ? null
          : server.getPlayerList().getPlayerByUUID(e.getKey());
      if (player == null) {
        session.sending = null;
      } else {
        send(player, session);
      }
    }
  }

  private static void send(EntityPlayerMP player, Session session) {
    byte[] bytes = session.sending.bytes;
    for (int i = 0; i < CHUNKS_PER_TICK; i++) {
      if (!player.connection.netManager.channel().isWritable()) {
        return;
      }
      int end = Math.min(bytes.length, session.offset + ServerAds.CHUNK);
      CsmSignage.NETWORK.sendTo(new ServerAdPackets.Chunk(session.index, session.offset,
          bytes.length, Arrays.copyOfRange(bytes, session.offset, end)), player);
      session.sentBytes += end - session.offset;
      session.offset = end;
      if (end == bytes.length) {
        session.sending = null;
        return;
      }
    }
  }

  private static long totalBytes(List<ServerAds.Ad> ads) {
    long total = 0;
    for (ServerAds.Ad ad : ads) {
      total += ad.length;
    }
    return total;
  }
}

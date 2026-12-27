package com.micatechnologies.minecraft.csm.signage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The client's side of a server's ads: the catalogue it was sent, which ads it holds as textures,
 * and the one download it may have in flight.
 *
 * <p>An ad is fetched only when a board on screen needs it ({@link #shown}), from the disk cache
 * ({@code csm_ad_cache/<sha256>.png} in the game folder) if a verified copy is there, else from the
 * server. Every image is checked twice before it is decoded -- its SHA-256 against the catalogue,
 * and its PNG header against the size limits -- so nothing the server would itself have refused
 * is ever decoded here. Until an ad is ready, the board shows the house ad.</p>
 *
 * <p>A texture that has not been drawn for a while may be freed ({@link AdTextures}); the ad is
 * then read from the disk cache again when a board next shows it.</p>
 *
 * <p>All on the client thread (the packet handlers schedule onto it) but the slow part, reading,
 * checking and decoding a file, which a worker thread does.</p>
 */
@SideOnly(Side.CLIENT)
public final class ServerAdImages {

  private static final Logger LOGGER = LogManager.getLogger("csm_signage");
  /** How long a refused or failed ad is left before it is asked for again. */
  private static final long RETRY_MILLIS = 60_000;

  private static List<ServerAds.Ad> catalogue = new ArrayList<>();
  private static final Map<String, ResourceLocation> READY = new HashMap<>();
  private static final Map<String, Long> FAILED = new HashMap<>();
  /** Each ad's place in the catalogue, by hash. */
  private static final Map<String, Integer> INDEX = new HashMap<>();
  private static final AdDownloadQueue QUEUE = new AdDownloadQueue();
  /** Ads whose disk cache has been looked at, so a missing file is not looked for every frame. */
  private static final Set<String> CACHE_CHECKED = new HashSet<>();
  /** Ads the worker has now. */
  private static final Set<String> DECODING = new HashSet<>();
  /** Files that could not be cached on disk, kept here instead. */
  private static final Map<String, byte[]> UNCACHED = new HashMap<>();

  private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
    Thread thread = new Thread(task, "CSM server ad decoder");
    thread.setDaemon(true);
    return thread;
  });

  /** Counts catalogues, so work finished for the last server's is dropped. */
  private static int session;

  private ServerAdImages() {
  }

  /**
   * The ad a board should draw for {@code ad}: the ad itself if it ships in the jar or is ready,
   * otherwise the house ad -- and the missing ad asked for.
   */
  public static AdEntry shown(AdEntry ad) {
    if (!ad.isServer()) {
      return ad;
    }
    ResourceLocation ready = READY.get(ad.getServerHex());
    if (ready != null) {
      // Before it is drawn, or it could be freed between here and there.
      AdTextures.touch(ready);
      return ad;
    }
    want(ad);
    return AdLibrary.get().resolve(AdLibrary.HOUSE_AD);
  }

  private static void want(AdEntry ad) {
    String hex = ad.getServerHex();
    if (!SignageConfig.isServerAdsAccepted() || DECODING.contains(hex)) {
      return;
    }
    Long failedAt = FAILED.get(hex);
    if (failedAt != null && System.currentTimeMillis() - failedAt < RETRY_MILLIS) {
      return;
    }
    Integer index = INDEX.get(hex);
    if (index == null) {
      return;
    }
    if (CACHE_CHECKED.add(hex)) {
      decode(catalogue.get(index), UNCACHED.get(hex));
      return;
    }
    QUEUE.want(index);
    // Called every frame a board waits, which is what sends a request held back for its time.
    pump();
  }

  /** Asks for the next wanted ad, if it is time. */
  private static void pump() {
    int next = QUEUE.next(System.currentTimeMillis());
    if (next >= 0) {
      CsmSignage.NETWORK.sendToServer(new ServerAdPackets.Request(next));
    }
  }

  /** A new server's catalogue: forget the last one's, keep only what is well formed. */
  static void onCatalogue(List<ServerAds.Ad> sent) {
    clear();
    List<ServerAds.Ad> kept = new ArrayList<>();
    for (ServerAds.Ad ad : sent) {
      if (ServerAds.validId(ad.id) && ad.width >= 1 && ad.height >= 1
          && ad.width <= ServerAds.MAX_SIDE && ad.height <= ServerAds.MAX_SIDE
          && ad.length > 0 && ad.length <= ServerAds.MAX_BYTES && kept.size() < ServerAds.MAX_ADS) {
        kept.add(ad);
      }
    }
    catalogue = kept;
    for (int i = 0; i < kept.size(); i++) {
      INDEX.putIfAbsent(kept.get(i).hex(), i);
    }
    AdLibrary.get().setServerAds(ServerAds.entries(kept));
  }

  /** A piece of the ad in flight. Anything out of order ends the download. */
  static void onChunk(int index, int offset, int total, byte[] bytes) {
    if (index >= catalogue.size()) {
      return;
    }
    ServerAds.Ad ad = catalogue.get(index);
    switch (QUEUE.chunk(index, offset, total, bytes, ad.length, System.currentTimeMillis())) {
      case GIVEN_UP:
        fail(ad, "refused by the server");
        break;
      case BROKEN:
        fail(ad, "arrived out of order");
        break;
      case DONE:
        decode(ad, QUEUE.take());
        break;
      default:
        break;
    }
    pump();
  }

  private static void fail(ServerAds.Ad ad, String why) {
    LOGGER.warn("Server ad {} {}", ad.id, why);
    FAILED.put(ad.hex(), System.currentTimeMillis());
  }

  /**
   * Has the worker check and decode an ad, then makes it a texture.
   *
   * @param file the ad's file, or {@code null} to read it from the disk cache
   */
  private static void decode(ServerAds.Ad ad, @Nullable byte[] file) {
    int mine = session;
    File cached = cacheFile(ad);
    DECODING.add(ad.hex());
    WORKER.execute(() -> {
      byte[] bytes = file != null ? file : AdImageCache.read(cached, ad.length);
      BufferedImage image = bytes == null ? null : check(ad, bytes);
      boolean kept = file == null || image == null || writeCache(ad, cached, bytes);
      Minecraft.getMinecraft().addScheduledTask(() -> {
        if (mine != session) {
          return;
        }
        DECODING.remove(ad.hex());
        if (image != null) {
          install(ad, image);
          if (!kept) {
            UNCACHED.put(ad.hex(), bytes);
          }
        } else if (file != null) {
          fail(ad, "failed its checks");
        }
        // A file missing from the cache is downloaded when a board next asks for the ad.
      });
    });
  }

  private static void install(ServerAds.Ad ad, BufferedImage image) {
    // The one location the ad's library entry names, whatever the shape.
    ResourceLocation location = AdEntry.server(ad).texture(AdShape.SQUARE);
    AdTextures.add(location, new UploadedTexture(image), image.getWidth(), image.getHeight());
    READY.put(ad.hex(), location);
  }

  /**
   * An image on the graphics card only. A {@code DynamicTexture} would keep its pixels in memory
   * for as long as it lives, 4 MB for the largest ad.
   */
  private static final class UploadedTexture extends AbstractTexture {

    UploadedTexture(BufferedImage image) {
      TextureUtil.uploadTextureImageAllocate(getGlTextureId(), image, false, false);
    }

    @Override
    public void loadTexture(IResourceManager resourceManager) {
      // Uploaded already, and not from a resource pack.
    }
  }

  /** Called when an ad's texture has been freed to save memory: it is loaded again if shown. */
  static void released(ResourceLocation location) {
    if (READY.values().remove(location)) {
      String path = location.getPath();
      CACHE_CHECKED.remove(path.substring(path.lastIndexOf('/') + 1));
    }
  }

  /** The image, if the file is the one the catalogue promised. */
  @Nullable
  private static BufferedImage check(ServerAds.Ad ad, byte[] file) {
    if (!Arrays.equals(ServerAds.sha256(file), ad.hash) || ServerAds.pngSize(file) == null) {
      return null;
    }
    try {
      return ImageIO.read(new ByteArrayInputStream(file));
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  // --- the disk cache ---------------------------------------------------------------------------

  private static File cacheFile(ServerAds.Ad ad) {
    return new File(new File(Minecraft.getMinecraft().gameDir, "csm_ad_cache"), ad.hex() + ".png");
  }

  private static boolean writeCache(ServerAds.Ad ad, File target, byte[] file) {
    try {
      AdImageCache.write(target, file);
      return true;
    } catch (IOException | RuntimeException e) {
      LOGGER.warn("Could not cache server ad {}", ad.id, e);
      return false;
    }
  }

  /** Forgets the server's ads and frees their textures: on leaving a server. */
  public static void clear() {
    for (ResourceLocation location : READY.values()) {
      AdTextures.release(location);
    }
    session++;
    READY.clear();
    FAILED.clear();
    INDEX.clear();
    QUEUE.clear();
    DECODING.clear();
    UNCACHED.clear();
    CACHE_CHECKED.clear();
    catalogue = new ArrayList<>();
    AdLibrary.get().setServerAds(new ArrayList<>());
  }
}

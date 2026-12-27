package com.micatechnologies.minecraft.csm.trafficsignals;

import com.micatechnologies.minecraft.csm.codeutils.CsmPerformance;
import com.micatechnologies.minecraft.csm.roads.CsmRoads;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.AbstractBlockTrafficSignalAPS;
import com.micatechnologies.minecraft.csm.trafficsignals.logic.TrafficSignalAPSSoundScheme;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Tile entity class for an APS (accessible pedestrian signal) button. This class assists in
 * tracking and managing the APS' configured sounds and requests.
 *
 * @author Mica Technologies
 * @version 2.0
 * @since 2022.1
 */
public class TileEntityTrafficSignalAPS extends TileEntityTrafficSignalTickableRequester {

  private static final Logger LOGGER = LogManager.getLogger(TileEntityTrafficSignalAPS.class);

  /**
   * The NBT key used to store the current crosswalk sound index. Reads fall back to
   * {@link #LEGACY_CROSSWALK_SOUND_INDEX_NBT_KEY} for worlds saved before the short-key
   * optimization.
   *
   * @since 1.0
   */
  private static final String CROSSWALK_SOUND_INDEX_NBT_KEY = "cwSi";

  /** Legacy long-form counterpart of {@link #CROSSWALK_SOUND_INDEX_NBT_KEY}. Read-only. */
  private static final String LEGACY_CROSSWALK_SOUND_INDEX_NBT_KEY = "CrosswalkSoundIndex";

  /**
   * The NBT key used to store the current crosswalk sound last played time.
   *
   * @since 1.0
   */
  private static final String CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY = "cwSL";

  /** Legacy long-form counterpart of {@link #CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY}. Read-only. */
  private static final String LEGACY_CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY =
      "CrosswalkSoundLastPlayTime";

  /**
   * The NBT key used to store the current crosswalk last pressed time.
   *
   * @since 1.0
   */
  private static final String CROSSWALK_LAST_PRESS_TIME_NBT_KEY = "cwPr";

  /** Legacy long-form counterpart of {@link #CROSSWALK_LAST_PRESS_TIME_NBT_KEY}. Read-only. */
  private static final String LEGACY_CROSSWALK_LAST_PRESS_TIME_NBT_KEY = "CrosswalkLastPressTime";

  /**
   * The NBT key used to store the current crosswalk arrow orientation.
   *
   * @since 1.1
   */
  private static final String CROSSWALK_ARROW_ORIENTATION_NBT_KEY = "cwAo";

  /** Legacy long-form counterpart of {@link #CROSSWALK_ARROW_ORIENTATION_NBT_KEY}. Read-only. */
  private static final String LEGACY_CROSSWALK_ARROW_ORIENTATION_NBT_KEY =
      "CrosswalkArrowOrientation";

  /** The NBT key of the sign plate the button carries ({@link PushButtonPlate#ordinal()}). */
  private static final String PLATE_NBT_KEY = "cwPl";

  /** The NBT key of the street name a street-name plate shows; written only when set. */
  private static final String STREET_NAME_NBT_KEY = "cwSn";

  /** The longest street name a plate takes, in characters, after cleaning. */
  public static final int MAX_STREET_NAME_LENGTH = 24;

  /**
   * How far away, in blocks, a street name is drawn: the letters are a third of a model pixel
   * tall, and the performance mode's sign detail distance can bring it nearer still.
   */
  private static final double STREET_NAME_DISTANCE = 32.0;

  /**
   * The minimum value for the crosswalk arrow orientation.
   *
   * @since 1.1
   */
  public static final int CROSSWALK_ARROW_ORIENTATION_MIN = 0;

  /**
   * The maximum value for the crosswalk arrow orientation. (0, 1, 2, 3; aka left, right, both,
   * none)
   *
   * @since 1.1
   */
  public static final int CROSSWALK_ARROW_ORIENTATION_MAX = 3;

  /**
   * The possible/available sound schemes for the APS.
   *
   * @since 2.0
   */
  private final TrafficSignalAPSSoundScheme[] soundSchemes;

  /**
   * The current crosswalk sound index.
   *
   * @since 1.0
   */
  private int crosswalkSoundIndex = 0;

  /** The sign plate the button carries. */
  private PushButtonPlate plate = PushButtonPlate.ORIGINAL;

  /**
   * The street name a street-name plate shows, cleaned ({@link #cleanStreetName}); empty when
   * unset. Kept whatever the plate, so cycling past the street-name plates keeps it.
   */
  private String streetName = "";

  /**
   * The street name's width at a cap height of 1, measured by the renderer the first time it
   * draws the name and forgotten whenever the name changes; negative until then. Client only.
   */
  private float streetNameUnitWidth = -1f;

  /** The box the renderer is culled by, made on first use. Client only. */
  private AxisAlignedBB renderBox;

  /**
   * The current crosswalk sound last played time.
   *
   * @since 1.0
   */
  private long crosswalkSoundLastPlayedTime = 0;

  /**
   * The current crosswalk last pressed time.
   *
   * @since 1.0
   */
  private long crosswalkLastPressTime = 0;

  /**
   * The current crosswalk arrow orientation.
   *
   * @since 1.1
   */
  private int crosswalkArrowOrientation = 0;

  /**
   * Tracks the last color state for which a sound was started, so we only send start/stop
   * packets on state changes rather than every tick. -1 means no sound is active.
   */
  private int lastSoundColorState = -1;

  /**
   * The walk sound resource currently playing on this channel, or null if no walk sound active.
   */
  private String currentWalkSound = null;

  /**
   * The cycle length (in ticks) for the current walk sound. The server resends the start
   * packet at this interval, giving precise loop timing independent of audio file duration.
   */
  private int currentWalkSoundLen = 0;

  /**
   * The world time the walk (or clearance) sound was started, which its repeats are counted from.
   * Not saved: a button that loads mid-phase starts the sound again.
   */
  private long walkCycleStart = 0L;

  /**
   * Whether the locate tone is currently active (sent per-interval for sync).
   */
  private boolean locateToneActive = false;

  /**
   * Constructor for a {@link TileEntityTrafficSignalAPS} with the specified sound schemes.
   *
   * @param soundSchemes the sound schemes for the APS
   *
   * @since 2.0
   */
  public TileEntityTrafficSignalAPS(TrafficSignalAPSSoundScheme[] soundSchemes) {
    this.soundSchemes = soundSchemes;
  }

  /**
   * Writes to the NBT tag compound with the tile entity's NBT data and returns the compound.
   *
   * @param compound the NBT tag compound to write the tile entity's NBT data to
   *
   * @return the NBT tag compound with the tile entity's NBT data
   *
   * @since 1.0
   */
  @Override
  public NBTTagCompound writeNBT(NBTTagCompound compound) {
    // Write crosswalk sound to NBT
    compound.setInteger(CROSSWALK_SOUND_INDEX_NBT_KEY, crosswalkSoundIndex);

    // Write crosswalk sound last played time to NBT
    compound.setLong(CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY, crosswalkSoundLastPlayedTime);

    // Write crosswalk last pressed time to NBT
    compound.setLong(CROSSWALK_LAST_PRESS_TIME_NBT_KEY, crosswalkLastPressTime);

    // Write crosswalk arrow orientation to NBT
    compound.setInteger(CROSSWALK_ARROW_ORIENTATION_NBT_KEY, crosswalkArrowOrientation);

    // The sign plate; a button that still has the original one writes nothing
    if (plate != PushButtonPlate.ORIGINAL) {
      compound.setByte(PLATE_NBT_KEY, (byte) plate.ordinal());
    }

    // The street name; a button with none writes nothing
    if (!streetName.isEmpty()) {
      compound.setString(STREET_NAME_NBT_KEY, streetName);
    }

    // Return the NBT tag compound
    return compound;
  }

  /**
   * Processes the reading of the tile entity's NBT data from the supplied NBT tag compound.
   *
   * @param compound the NBT tag compound to read the tile entity's NBT data from
   *
   * @since 1.0
   */
  @Override
  public void readNBT(NBTTagCompound compound) {
    // Read crosswalk sound from NBT and check validity
    String soundIndexKey = pickKey(compound, CROSSWALK_SOUND_INDEX_NBT_KEY,
        LEGACY_CROSSWALK_SOUND_INDEX_NBT_KEY);
    if (soundIndexKey != null) {
      int storedCrosswalkSoundIndex = compound.getInteger(soundIndexKey);
      if (storedCrosswalkSoundIndex >= 0 && storedCrosswalkSoundIndex < soundSchemes.length) {
        crosswalkSoundIndex = storedCrosswalkSoundIndex;
      } else {
        LOGGER.error("Invalid crosswalk sound index: " + storedCrosswalkSoundIndex
            + " for crosswalk button tile entity " + "at [X: " + pos.getX() + ", Y: " + pos.getY()
            + ", Z: " + pos.getZ() + "]. Reverting to default (0).");
        crosswalkSoundIndex = 0;
      }
    }

    // Read crosswalk sound last played time from NBT and check validity
    String lastPlayKey = pickKey(compound, CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY,
        LEGACY_CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY);
    if (lastPlayKey != null) {
      long storedCrosswalkSoundLastPlayedTime = compound.getLong(lastPlayKey);
      if (storedCrosswalkSoundLastPlayedTime >= 0) {
        crosswalkSoundLastPlayedTime = storedCrosswalkSoundLastPlayedTime;
      } else {
        LOGGER.error(
            "Invalid crosswalk sound last played time: " + storedCrosswalkSoundLastPlayedTime
                + " for crosswalk button tile entity " + "at [X: " + pos.getX() + ", Y: "
                + pos.getY() + ", Z: " + pos.getZ() + "]. Reverting to default (0).");
        crosswalkSoundLastPlayedTime = 0;
      }
    }

    // Read crosswalk last pressed time from NBT and check validity
    String lastPressKey = pickKey(compound, CROSSWALK_LAST_PRESS_TIME_NBT_KEY,
        LEGACY_CROSSWALK_LAST_PRESS_TIME_NBT_KEY);
    if (lastPressKey != null) {
      long storedCrosswalkLastPressTime = compound.getLong(lastPressKey);
      if (storedCrosswalkLastPressTime >= 0) {
        crosswalkLastPressTime = storedCrosswalkLastPressTime;
      } else {
        LOGGER.error("Invalid crosswalk last pressed time: " + storedCrosswalkLastPressTime
            + " for crosswalk button tile entity " + "at [X: " + pos.getX() + ", Y: " + pos.getY()
            + ", Z: " + pos.getZ() + "]. Reverting to default (0).");
        crosswalkLastPressTime = 0;
      }
    }

    // Read crosswalk arrow orientation from NBT and check validity
    String arrowKey = pickKey(compound, CROSSWALK_ARROW_ORIENTATION_NBT_KEY,
        LEGACY_CROSSWALK_ARROW_ORIENTATION_NBT_KEY);
    if (arrowKey != null) {
      int storedCrosswalkArrowOrientation = compound.getInteger(arrowKey);
      if (storedCrosswalkArrowOrientation >= CROSSWALK_ARROW_ORIENTATION_MIN
          && storedCrosswalkArrowOrientation <= CROSSWALK_ARROW_ORIENTATION_MAX) {
        crosswalkArrowOrientation = storedCrosswalkArrowOrientation;
      } else {
        LOGGER.error("Invalid crosswalk arrow orientation: " + storedCrosswalkArrowOrientation
            + " for crosswalk button tile entity " + "at [X: " + pos.getX() + ", Y: " + pos.getY()
            + ", Z: " + pos.getZ() + "]. Reverting to default (0).");
        crosswalkArrowOrientation = 0;
      }
    }

    // The sign plate; a button saved before plates could be changed keeps the original one
    plate = PushButtonPlate.byIndex(compound.getByte(PLATE_NBT_KEY));

    // The street name, cleaned again: the compound may come from a hand-edited save or a command
    String readName = cleanStreetName(compound.getString(STREET_NAME_NBT_KEY));
    if (!readName.equals(streetName)) {
      streetName = readName;
      streetNameUnitWidth = -1f;
    }

    // Strip legacy long-form keys so the next save produces only short-form output
    compound.removeTag(LEGACY_CROSSWALK_SOUND_INDEX_NBT_KEY);
    compound.removeTag(LEGACY_CROSSWALK_SOUND_LAST_PLAY_TIME_NBT_KEY);
    compound.removeTag(LEGACY_CROSSWALK_LAST_PRESS_TIME_NBT_KEY);
    compound.removeTag(LEGACY_CROSSWALK_ARROW_ORIENTATION_NBT_KEY);
  }

  /**
   * Returns the short key if present in the compound, else the legacy key if present, else
   * {@code null}. Used by {@link #readNBT(NBTTagCompound)} to migrate worlds saved before the
   * APS NBT key shortening pass.
   */
  private static String pickKey(NBTTagCompound compound, String shortKey, String legacyKey) {
    if (compound.hasKey(shortKey)) {
      return shortKey;
    }
    if (compound.hasKey(legacyKey)) {
      return legacyKey;
    }
    return null;
  }

  /**
   * Switches the crosswalk sound to the next sound in the list and returns the new sound name.
   *
   * @return The name of the new crosswalk sound.
   *
   * @since 1.0
   */
  public String switchSound() {
    // Increment crosswalk sound index and check validity
    crosswalkSoundIndex++;
    if (crosswalkSoundIndex >= soundSchemes.length) {
      crosswalkSoundIndex = 0;
    }

    // Stop any currently playing sound and reset state so the next tick
    // immediately starts the new scheme's sound for the current signal phase
    if (currentWalkSound != null) {
      stopSoundViaPacket();
      currentWalkSound = null;
      currentWalkSoundLen = 0;
    }
    lastSoundColorState = -1;

    // Mark the tile entity as dirty
    markDirtySync(world, pos, true);

    // Return the new crosswalk sound name
    return getCrosswalkSound().getName();
  }

  /**
   * Gets the current crosswalk sound.
   *
   * @return The current crosswalk sound.
   *
   * @since 1.0
   */
  public TrafficSignalAPSSoundScheme getCrosswalkSound() {
    return soundSchemes[crosswalkSoundIndex];
  }

  /**
   * Gets the current crosswalk arrow orientation.
   *
   * @return The current crosswalk arrow orientation.
   *
   * @since 1.1
   */
  public int getCrosswalkArrowOrientation() {
    return crosswalkArrowOrientation;
  }

  /** The sign plate the button carries. */
  public PushButtonPlate getPlate() {
    return plate;
  }

  /**
   * Moves the button on to its next sign plate, after the last back to the original, and returns
   * the new one.
   */
  public PushButtonPlate cyclePlate(IBlockState state) {
    plate = plate.next();
    markDirtySync(world, pos, state, true);
    return plate;
  }

  /** The street name a street-name plate shows, or an empty string when none is set. */
  public String getStreetName() {
    return streetName;
  }

  /**
   * Sets the street name, cleaned ({@link #cleanStreetName}), and syncs it to the clients if it
   * changed. An empty name clears it.
   */
  public void setStreetName(String name) {
    String cleaned = cleanStreetName(name);
    if (cleaned.equals(streetName)) {
      return;
    }
    streetName = cleaned;
    streetNameUnitWidth = -1f;
    markDirtySync(world, pos, true);
  }

  /**
   * A typed street name made safe to keep and draw: formatting codes (a section sign and the
   * character after it) and control characters removed, any run of white space made one space,
   * trimmed, and cut to {@link #MAX_STREET_NAME_LENGTH} characters. {@code null} gives an empty
   * string. The GUI, the server's packet handler and the NBT reader all clean through here.
   */
  public static String cleanStreetName(String text) {
    if (text == null || text.isEmpty()) {
      return "";
    }
    StringBuilder out = new StringBuilder(Math.min(text.length(), MAX_STREET_NAME_LENGTH + 8));
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '§') {
        i++;                            // a formatting code: drop its letter too
        continue;
      }
      if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
        if (out.length() > 0 && out.charAt(out.length() - 1) != ' ') {
          out.append(' ');
        }
        continue;
      }
      if (Character.isISOControl(c) || Character.isSurrogate(c)
          || Character.getType(c) == Character.FORMAT) {
        continue;
      }
      out.append(c);
    }
    String cleaned = out.toString().trim();
    if (cleaned.length() > MAX_STREET_NAME_LENGTH) {
      cleaned = cleaned.substring(0, MAX_STREET_NAME_LENGTH).trim();
    }
    return cleaned;
  }

  /**
   * Whether the button's renderer has a street name to draw: only a street-name plate with a
   * name set. Every other button, the great majority, is skipped before the frustum test.
   */
  public boolean hasStreetNameToDraw() {
    return plate.isStreetName() && !streetName.isEmpty();
  }

  /** The street name's measured width at a cap height of 1, or negative if not measured yet. */
  public float getStreetNameUnitWidth() {
    return streetNameUnitWidth;
  }

  /** Keeps the street name's measured width at a cap height of 1 (the renderer's). */
  public void setStreetNameUnitWidth(float width) {
    streetNameUnitWidth = width;
  }

  /**
   * Only a button with a street name to draw renders at all, so the thousands of other buttons
   * cost the renderer nothing: Forge asks this before the frustum test and the dispatcher.
   */
  @Override
  public boolean shouldRenderInPass(int pass) {
    return pass == 0 && hasStreetNameToDraw();
  }

  @Override
  @SideOnly(Side.CLIENT)
  public AxisAlignedBB getRenderBoundingBox() {
    AxisAlignedBB box = renderBox;
    if (box == null) {
      box = new AxisAlignedBB(getPos());
      renderBox = box;
    }
    return box;
  }

  @Override
  @SideOnly(Side.CLIENT)
  public double getMaxRenderDistanceSquared() {
    return CsmPerformance.capRenderDistanceSq(STREET_NAME_DISTANCE * STREET_NAME_DISTANCE);
  }

  /**
   * Increments the current crosswalk arrow orientation and returns the new orientation.
   *
   * @return The new crosswalk arrow orientation.
   *
   * @since 1.1
   */
  public int incrementCrosswalkArrowOrientation(IBlockState state) {
    int oldCrosswalkArrowOrientation = crosswalkArrowOrientation;
    crosswalkArrowOrientation++;
    if (crosswalkArrowOrientation > CROSSWALK_ARROW_ORIENTATION_MAX) {
      crosswalkArrowOrientation = CROSSWALK_ARROW_ORIENTATION_MIN;
    }

    // Mark the tile entity as dirty
    markDirtySync(world, pos, state, true);

    return crosswalkArrowOrientation;
  }

  /**
   * The hearing range for APS sounds in blocks. Determines the maximum distance at which
   * the sound is audible, with volume attenuating linearly as the player moves away.
   */
  private static final float APS_HEARING_RANGE = 16.0f;

  /**
   * Returns a boolean indicating if the tile entity should also tick on the client side.
   * Sound is now handled via network packets and client-side MovingSound, so client ticking
   * is no longer needed.
   *
   * @return false — sound is managed server-side via packets.
   *
   * @since 2.0
   */
  @Override
  public boolean doClientTick() {
    return false;
  }

  /**
   * Gets a unique channel name for this APS button based on its position.
   */
  private String getChannel() {
    return "aps_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ();
  }

  /**
   * Gets a separate channel for press/wait sounds so they don't conflict with the
   * locate tone that fires every 20 ticks on the main channel.
   */
  private String getPressChannel() {
    return "aps_press_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ();
  }

  /**
   * Sends an APS sound packet to all clients to start a sound with distance-based volume.
   *
   * @param channel       the channel to play on
   * @param soundResource the sound resource to play
   * @param repeat        true for looping sounds (walk), false for one-shot (locate tone)
   */
  private void playSoundOnChannel(String channel, String soundResource, boolean repeat) {
    if (world != null && !world.isRemote && soundResource != null) {
      CsmRoads.NETWORK.sendToAllAround(APSSoundPacket.start(
          channel, soundResource, APS_HEARING_RANGE, repeat, pos),
          new NetworkRegistry.TargetPoint(
              world.provider.getDimension(), pos.getX(), pos.getY(), pos.getZ(),
              APS_HEARING_RANGE));
    }
  }

  /**
   * Sends an APS sound packet to stop the current sound on the main channel.
   */
  private void stopSoundViaPacket() {
    if (world != null && !world.isRemote) {
      CsmRoads.NETWORK.sendToAllAround(APSSoundPacket.stop(getChannel()),
          new NetworkRegistry.TargetPoint(
              world.provider.getDimension(), pos.getX(), pos.getY(), pos.getZ(),
              APS_HEARING_RANGE));
    }
  }

  /**
   * Returns a boolean indicating if the tile entity ticking should be paused. If the tile entity is
   * paused, the tick event will not be called. This implementation always returns false as the tile
   * entity should always tick.
   *
   * @return a boolean indicating if the tile entity ticking should be paused. This implementation
   *     always returns false as the tile entity should always tick.
   *
   * @since 1.0
   */
  @Override
  public boolean pauseTicking() {
    return false;
  }

  /**
   * Returns the tick rate of the tile entity.
   *
   * @return the tick rate of the tile entity
   *
   * @since 1.0
   */
  @Override
  public long getTickRate() {
    return 1; // Tick every game tick for responsive state change detection
  }

  /**
   * Handles the tick event of the crosswalk button. Sends start/stop packets only on
   * state changes. Sounds loop on the client with silence baked into the audio files.
   *
   * @since 2.0
   */
  /**
   * The global tick interval for locate tone playback. All APS buttons send their locate
   * tone beep at worldTime % this value == 0, ensuring perfect sync across devices.
   */
  private static final long LOCATE_TONE_INTERVAL = 20L;

  @Override
  public void onTick() {
    if (world == null || world.isRemote) return;

    // The tile entity can be found on a block that is not (or is no longer) a button with COLOR;
    // reading it there throws and takes the server tick down with it.
    IBlockState blockState = world.getBlockState(pos);
    if (!blockState.getPropertyKeys().contains(AbstractBlockTrafficSignalAPS.COLOR)) {
      return;
    }
    int blockColor = blockState.getValue(AbstractBlockTrafficSignalAPS.COLOR);

    // Detect state changes for walk sound management
    if (blockColor != lastSoundColorState) {
      // Stop any active walk sound when leaving the walk phase
      if (currentWalkSound != null) {
        stopSoundViaPacket();
        currentWalkSound = null;
        currentWalkSoundLen = 0;
      }
      locateToneActive = false;
      lastSoundColorState = blockColor;
      walkCycleStart = world.getTotalWorldTime();

      // Start walk sound on transition to GREEN (one-shot, server controls cycle timing)
      if (blockColor == AbstractBlockTrafficSignalAPS.SIGNAL_GREEN) {
        if (getCrosswalkSound().getWalkSound() != null) {
          currentWalkSound = getCrosswalkSound().getWalkSound().getSoundLocation().toString();
          currentWalkSoundLen = getCrosswalkSound().getLenOfWalkSound();
          playSoundOnChannel(getChannel(), currentWalkSound, false);
        }
      } else if (blockColor == AbstractBlockTrafficSignalAPS.SIGNAL_YELLOW
          && getCrosswalkSound().getClearanceSound() != null) {
        // A scheme with a clearance sound of its own (the Canadian melody's hurried version)
        // loops it through the flashing hand exactly as the walk sound loops, in place of the
        // locator tone
        currentWalkSound =
            getCrosswalkSound().getClearanceSound().getSoundLocation().toString();
        currentWalkSoundLen = getCrosswalkSound().getLenOfClearanceSound();
        playSoundOnChannel(getChannel(), currentWalkSound, false);
      }
    }

    boolean clearanceLoop = blockColor == AbstractBlockTrafficSignalAPS.SIGNAL_YELLOW
        && currentWalkSound != null;

    // Server-controlled walk sound cycling: resend the one-shot start packet at each
    // lenOfWalkSound interval. The client handler stops the old sound (which is in its
    // baked-silence tail by now) and starts a fresh one. Cycles count from the start of the
    // phase, so the first message is never cut off, and buttons whose phase changed together
    // stay together. This gives precise loop timing from the server tick counter, avoids
    // client-side repeat timing drift, and ensures newly loaded clients pick up the sound
    // within one cycle. A clearance sound loops the same way.
    if ((blockColor == AbstractBlockTrafficSignalAPS.SIGNAL_GREEN || clearanceLoop)
        && currentWalkSound != null
        && isWalkRepeatDue(world.getTotalWorldTime(), walkCycleStart, currentWalkSoundLen)) {
      playSoundOnChannel(getChannel(), currentWalkSound, false);
    }

    // Per-interval locate tone: send a one-shot beep at each global 20-tick boundary.
    // All APS buttons with the same interval fire at the same world tick = perfect sync.
    // Uses repeat=false (original 0.1s beep files, no padding). Not while a clearance sound
    // loops in its place.
    if ((blockColor == AbstractBlockTrafficSignalAPS.SIGNAL_YELLOW && !clearanceLoop
        || blockColor == AbstractBlockTrafficSignalAPS.SIGNAL_RED)
        && world.getTotalWorldTime() % LOCATE_TONE_INTERVAL == 0) {
      locateToneActive = true;
      if (getCrosswalkSound().getLocateSound() != null) {
        playSoundOnChannel(getChannel(),
            getCrosswalkSound().getLocateSound().getSoundLocation().toString(), false);
      }
    }
  }

  /**
   * Whether the walk or clearance sound is to be played again on this tick: once every
   * {@code length} ticks after it was started, and not on the tick that started it.
   *
   * @param now    the world time
   * @param start  the world time the sound was started
   * @param length the sound's length in ticks; zero or less never repeats
   *
   * @return {@code true} when a repeat is due
   */
  static boolean isWalkRepeatDue(long now, long start, int length) {
    return length > 0 && now > start && (now - start) % length == 0;
  }

  /**
   * Handles the press event of the crosswalk button. Uses packet-based MovingSound.
   *
   * @since 2.0
   */
  public void onPress() {
    if (world == null || world.isRemote) return;

    boolean isPressSoundAlreadyPlaying =
        (crosswalkLastPressTime + getCrosswalkSound().getLenOfPressSound())
            > world.getTotalWorldTime();
    if (!isPressSoundAlreadyPlaying && getCrosswalkSound().getPressSound() != null) {
      playSoundOnChannel(getPressChannel(),
          getCrosswalkSound().getPressSound().getSoundLocation().toString(), false);
      crosswalkLastPressTime = world.getTotalWorldTime();
    }
  }
}

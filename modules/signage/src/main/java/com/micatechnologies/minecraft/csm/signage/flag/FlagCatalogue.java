package com.micatechnologies.minecraft.csm.signage.flag;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * The preset flags: what {@code gen_hanging_flags.py} put on the flag sheet, read from the
 * {@code assets/csm/flags/flags.json} it wrote beside it. Both sides read it (the server to check
 * a preset's name, the client to find its cell), from the jar, not through the resource manager,
 * so a server has it too and a resource pack cannot make the two disagree.
 *
 * <p>A preset's id is what a world saves ({@code us}, {@code gb-sct}, {@code airline_kestrel}):
 * ids are never renamed. Pure Java, so it is testable without the game.</p>
 *
 * @since 2026.12
 */
public final class FlagCatalogue {

  /** The preset a new flag shows. */
  public static final String DEFAULT = "un";

  /** One preset: its id, its English name, and where it is on the sheet. */
  public static final class Flag {
    public final String id;
    public final String name;
    public final int cell;
    /** The name in lower case, for searching. */
    final String key;

    Flag(String id, String name, int cell) {
      this.id = id;
      this.name = name;
      this.cell = cell;
      this.key = name.toLowerCase(Locale.ROOT);
    }
  }

  private static final String RESOURCE = "/assets/csm/flags/flags.json";

  private static FlagCatalogue instance;

  private final List<Flag> flags;
  private final Map<String, Flag> byId = new HashMap<>();
  private final int sheet;
  private final int cellWidth;
  private final int cellHeight;
  private final int pad;
  private final int columns;
  private final int white;

  private FlagCatalogue(JsonObject root) {
    sheet = root.get("sheet").getAsInt();
    cellWidth = root.get("cellWidth").getAsInt();
    cellHeight = root.get("cellHeight").getAsInt();
    pad = root.get("pad").getAsInt();
    columns = root.get("columns").getAsInt();
    white = root.get("white").getAsInt();
    List<Flag> list = new ArrayList<>();
    JsonArray array = root.getAsJsonArray("flags");
    for (JsonElement e : array) {
      JsonObject o = e.getAsJsonObject();
      Flag flag = new Flag(o.get("id").getAsString(), o.get("name").getAsString(),
          o.get("cell").getAsInt());
      list.add(flag);
      byId.put(flag.id, flag);
    }
    flags = Collections.unmodifiableList(list);
  }

  /** Reads a catalogue; for {@link #get()} and the tests. */
  static FlagCatalogue read(Reader reader) {
    return new FlagCatalogue(new JsonParser().parse(reader).getAsJsonObject());
  }

  /** The catalogue the jar ships. */
  public static synchronized FlagCatalogue get() {
    if (instance == null) {
      try (InputStream in = FlagCatalogue.class.getResourceAsStream(RESOURCE)) {
        if (in == null) {
          throw new IllegalStateException(RESOURCE + " is not in the jar");
        }
        instance = read(new InputStreamReader(in, StandardCharsets.UTF_8));
      } catch (java.io.IOException e) {
        throw new IllegalStateException("Cannot read " + RESOURCE, e);
      }
    }
    return instance;
  }

  /** Every preset, in sheet order: countries by name, then the regions, then the liveries. */
  public List<Flag> all() {
    return flags;
  }

  /** The preset called {@code id}, or null. */
  @Nullable
  public Flag find(@Nullable String id) {
    return id == null ? null : byId.get(id.toLowerCase(Locale.ROOT));
  }

  /** The preset called {@code id}, or the default one when there is none by that name. */
  public Flag orDefault(@Nullable String id) {
    Flag flag = find(id);
    return flag != null ? flag : byId.get(DEFAULT);
  }

  /**
   * The presets whose name or id holds {@code text}, ids that are exactly it first: what the
   * editor's search and the command's list show.
   */
  public List<Flag> search(@Nullable String text) {
    String want = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    if (want.isEmpty()) {
      return flags;
    }
    List<Flag> out = new ArrayList<>();
    for (Flag flag : flags) {
      if (flag.id.equals(want)) {
        out.add(flag);
      }
    }
    for (Flag flag : flags) {
      if (!flag.id.equals(want) && (flag.key.contains(want) || flag.id.contains(want))) {
        out.add(flag);
      }
    }
    return out;
  }

  /** A cell's rectangle on the sheet, as u0, v0, u1, v1 (0..1), inside its gutter. */
  public float[] uv(int cell) {
    float x = (cell % columns) * (cellWidth + 2 * pad) + pad;
    float y = (cell / columns) * (cellHeight + 2 * pad) + pad;
    return new float[] {x / sheet, y / sheet, (x + cellWidth) / sheet, (y + cellHeight) / sheet};
  }

  /** The sheet's plain white cell. */
  public int whiteCell() {
    return white;
  }

  public int cellWidth() {
    return cellWidth;
  }

  public int cellHeight() {
    return cellHeight;
  }

  public int sheetSize() {
    return sheet;
  }
}

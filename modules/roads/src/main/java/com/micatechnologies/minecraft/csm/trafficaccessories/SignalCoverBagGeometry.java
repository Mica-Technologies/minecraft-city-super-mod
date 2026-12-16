package com.micatechnologies.minecraft.csm.trafficaccessories;

import com.micatechnologies.minecraft.csm.codeutils.RenderHelper.Box;
import java.util.ArrayList;
import java.util.List;

/**
 * The boxes of a bagged signal cover ({@link SignalCoverStyle#BAG} and
 * {@link SignalCoverStyle#SECTION_BAGS}), in the cover's own model frame: the head it covers is
 * one block behind, so the head's model z is this frame's z less sixteen.
 *
 * <p>A bag is not a box, and at this scale there is nothing to make cloth from but boxes, so the
 * look comes from three things that a fitted cover does not have. The plastic stands off the head
 * unevenly: it is pushed out where a visor is under it and falls back between them. It is tied,
 * which pulls it in along a line and leaves a gathered tail hanging below. And it catches the
 * light along its creases, which here are thin strips a shade lighter than the rest, placed
 * differently on each of a handful of variants so a row of bagged heads is not a row of copies.</p>
 *
 * <p>Pure geometry with no state, so it can be compiled once per look and shared.</p>
 */
final class SignalCoverBagGeometry {

  /** How many differently creased and tied variants there are; a cover picks one by position. */
  static final int VARIANTS = 4;

  /** How far the plastic stands off the housing. */
  private static final float SLACK = 0.8f;

  /** Where a whole-head bag stops: just short of the housing's rear, open at the back. */
  private static final float BAG_BACK_Z = 31.2f;

  /** How far in front of a visor's mouth the plastic over it sits. */
  private static final float MOUTH_SLACK = 0.6f;

  /** The door plane of a 12-inch head with no push-back, in this frame. */
  private static final float DEFAULT_FACE_Z = 27.0f;

  private SignalCoverBagGeometry() {
  }

  /** The four box lists a bag is drawn from, each in its own shade. */
  static final class Bag {

    /** The slack plastic: the bulk of the bag. */
    final List<Box> body = new ArrayList<>();

    /** Plastic stretched over something under it; a shade lighter. */
    final List<Box> taut = new ArrayList<>();

    /** Creases catching the light. */
    final List<Box> creases = new ArrayList<>();

    /** The ties. */
    final List<Box> ties = new ArrayList<>();
  }

  /**
   * One section of the covered head, in the cover's frame.
   */
  static final class Section {

    final float centreX;
    final float centreY;
    final float size;
    final float visorFrontZ;
    final float faceZ;

    Section(float centreX, float centreY, float size, float visorFrontZ, float faceZ) {
      this.centreX = centreX;
      this.centreY = centreY;
      this.size = size;
      this.visorFrontZ = visorFrontZ;
      this.faceZ = faceZ;
    }
  }

  /**
   * One bag over the whole head: plastic hugging the housing, a lump pushed out by each visor
   * under it, the two corners of the bag standing up at the top, and its mouth gathered and tied
   * below.
   *
   * @param minX     the head's envelope, as the cover's scan gives it
   * @param sections the head's sections, possibly none (a blank-out box has no sections)
   * @param tie      what it is tied with
   * @param variant  which crease and tail arrangement, 0 to {@link #VARIANTS} - 1
   */
  static Bag wholeHead(float minX, float maxX, float minY, float maxY, List<Section> sections,
      SignalCoverStyle.Tie tie, int variant) {
    Bag bag = new Bag();
    float x0 = minX - SLACK;
    float x1 = maxX + SLACK;
    float y0 = minY - SLACK;
    float y1 = maxY + SLACK;

    // The plastic lies on the doors, so the housing's wrap starts just in front of them.
    float front = DEFAULT_FACE_Z - SLACK;
    if (!sections.isEmpty()) {
      front = Float.MAX_VALUE;
      for (Section section : sections) {
        front = Math.min(front, section.faceZ);
      }
      front -= SLACK;
    }
    addLump(bag.body, x0, y0, x1, y1, front, BAG_BACK_Z, 0.9f);

    boolean sideways = (maxX - minX) > (maxY - minY) + 0.01f;
    float depthMid = (front + BAG_BACK_Z) / 2.0f;

    int index = 0;
    for (Section section : sections) {
      float scale = section.size / 12.0f;
      float mouth = section.visorFrontZ - MOUTH_SLACK;
      if (front - mouth > 1.0f) {
        float half = 5.25f * scale;
        // Each visor sags the plastic under it by a different amount.
        float sag = (0.5f + 0.9f * fraction(variant, index, 5)) * scale;
        float bx0 = Math.max(x0, section.centreX - half);
        float bx1 = Math.min(x1, section.centreX + half);
        float by0 = Math.max(y0, section.centreY - half - sag);
        float by1 = Math.min(y1, section.centreY + half);
        addLump(bag.taut, bx0, by0, bx1, by1, mouth, front, 1.1f * scale);
        // Where the plastic is stretched over the visor's rim it shines.
        float rim = mouth + 0.5f * scale;
        float along = 0.18f + 0.5f * fraction(variant, index, 6);
        bag.creases.add(box(bx0 + (bx1 - bx0) * along, by1 - 0.05f, rim,
            bx0 + (bx1 - bx0) * along + 0.3f, by1 + 0.14f, front - 0.6f));
        float up = 0.25f + 0.5f * fraction(variant, index, 7);
        boolean left = ((variant + index) & 1) == 0;
        float sideX = left ? bx0 : bx1;
        bag.creases.add(box(sideX - 0.14f, by0 + (by1 - by0) * up, rim + 1.0f * scale,
            sideX + 0.14f, by0 + (by1 - by0) * up + 0.28f, front - 0.4f));
        // A fold across the stretched front.
        float foldY = by0 + (by1 - by0) * (0.3f + 0.45f * fraction(variant, index, 8));
        float foldFrom = bx0 + (bx1 - bx0) * (0.15f + 0.2f * fraction(variant, index, 9));
        bag.creases.add(box(foldFrom, foldY, mouth - 0.12f,
            foldFrom + (bx1 - bx0) * (0.3f + 0.3f * fraction(variant, index, 10)), foldY + 0.25f,
            mouth + 0.1f));
      }
      index++;
    }

    // The bag's two bottom corners, uppermost now it is pulled on upside down.
    float earHigh = 1.3f + 0.5f * fraction(variant, 3, 3);
    float earLow = 0.7f + 0.4f * fraction(variant, 4, 3);
    boolean leftHigh = (variant & 1) == 0;
    bag.body.add(box(x0 - 0.7f, y1 - 1.2f, depthMid - 1.6f, x0 + 1.4f,
        y1 + (leftHigh ? earHigh : earLow), depthMid + 1.4f));
    bag.body.add(box(x1 - 1.4f, y1 - 1.2f, depthMid - 1.2f, x1 + 0.7f,
        y1 + (leftHigh ? earLow : earHigh), depthMid + 1.8f));

    // Tied where the bag pulls in anyway: between the sections.
    List<Float> seams = seams(sections, sideways);
    for (float seam : seams) {
      addBand(bag.ties, sideways, seam - tie.width / 2.0f, seam + tie.width / 2.0f,
          sideways ? y0 : x0, sideways ? y1 : x1, front, BAG_BACK_Z, tie.proud);
    }

    // The mouth of the bag, gathered under the head and tied off: a neck, the tie round it, and
    // the loose end flaring out below.
    float tailX = (x0 + x1) / 2.0f
        + ((variant & 1) == 0 ? -1.0f : 1.0f) * (variant >= 2 ? 2.2f : 0.6f);
    float tailLength = 3.0f + variant * 0.7f;
    float neck = 1.6f;
    float flare = 2.6f;
    bag.body.add(box(tailX - neck, y0 - 2.2f, depthMid - neck, tailX + neck, y0, depthMid + neck));
    addLump(bag.body, tailX - flare, y0 - 2.2f - tailLength, tailX + flare, y0 - 2.0f,
        depthMid - flare * 0.8f, depthMid + flare * 0.8f, 0.7f);
    bag.creases.add(box(tailX - 0.15f, y0 - 2.0f - tailLength * 0.8f, depthMid - flare * 0.8f - 0.1f,
        tailX + 0.15f, y0 - 2.4f, depthMid - flare * 0.8f + 0.1f));
    addBand(bag.ties, false, y0 - 1.6f, y0 - 1.6f + Math.min(tie.width, 0.9f),
        tailX - neck, tailX + neck, depthMid - neck, depthMid + neck, tie.proud);
    // With nothing to tie between (a single section, a blank-out box) one tie goes round the
    // middle of the bag itself, or it would not look held on at all.
    if (seams.isEmpty()) {
      float middle = sideways ? (x0 + x1) / 2.0f : y0 + (y1 - y0) * 0.22f;
      addBand(bag.ties, sideways, middle - tie.width / 2.0f, middle + tie.width / 2.0f,
          sideways ? y0 : x0, sideways ? y1 : x1, front, BAG_BACK_Z, tie.proud);
    }

    // Creases down the sides of the wrap, a different handful on each variant.
    float height = y1 - y0;
    float depth = BAG_BACK_Z - front;
    for (int i = 0; i < 6; i++) {
      float along = fraction(variant, i, 0);
      float start = fraction(variant, i, 1) * 0.5f;
      float length = 0.3f + fraction(variant, i, 2) * 0.35f;
      float y = y0 + 1.0f + along * (height - 2.0f);
      float z = front + depth * start;
      float zEnd = Math.min(BAG_BACK_Z, z + depth * length);
      if ((i + variant) % 2 == 0) {
        bag.creases.add(box(x0 - 0.16f, y, z, x0 + 0.1f, y + 0.3f, zEnd));
      } else {
        bag.creases.add(box(x1 - 0.1f, y, z, x1 + 0.16f, y + 0.3f, zEnd));
      }
    }
    return bag;
  }

  /**
   * A bag over each section's visor, tied round the visor's base, with the housing left showing
   * between them.
   *
   * @param sections the head's sections; none gives an empty bag, so the caller should fall back
   *                 to {@link #wholeHead}
   */
  static Bag perSection(List<Section> sections, SignalCoverStyle.Tie tie, int variant) {
    Bag bag = new Bag();
    int index = 0;
    for (Section section : sections) {
      float scale = section.size / 12.0f;
      float cx = section.centreX;
      float cy = section.centreY;
      float half = 5.2f * scale;
      float sag = (0.3f + 0.5f * fraction(variant, index, 5)) * scale;
      float base = section.faceZ;
      float mouth = Math.min(section.visorFrontZ - MOUTH_SLACK, base - 3.0f * scale);
      float tieFront = base - 1.9f * scale;
      float tieBack = tieFront + Math.min(tie.width, 1.1f) * scale;
      // Over the visor, stopping at the tie.
      addLump(bag.taut, cx - half, cy - half - sag, cx + half, cy + half, mouth, tieFront,
          1.2f * scale);
      // The tie round the visor's base, pulling the plastic in.
      float waist = half - 0.35f * scale;
      bag.body.add(box(cx - waist, cy - waist, tieFront, cx + waist, cy + waist, tieBack));
      addRing(bag.ties, cx - waist, cx + waist, cy - waist, cy + waist, tieFront, tieBack,
          tie.proud);
      // The mouth of the bag flaring behind the tie, short of the next section's.
      float skirt = Math.min(5.8f * scale, section.size / 2.0f - 0.25f);
      addLump(bag.body, cx - skirt, cy - skirt, cx + skirt, cy + skirt, tieBack,
          base - 0.15f * scale, 1.0f * scale);
      // The corner of the bag left over, hanging under the visor on one side or the other.
      int pick = (variant + index) % VARIANTS;
      float droopX = cx + ((pick & 1) == 0 ? -1.0f : 1.0f) * (1.2f + (pick >> 1) * 1.4f) * scale;
      float droop = (1.2f + pick * 0.3f) * scale;
      bag.body.add(box(droopX - 1.0f * scale, cy - half - sag - droop, mouth + 1.0f * scale,
          droopX + 1.0f * scale, cy - half - sag + 0.3f * scale, mouth + 3.4f * scale));
      // Creases: along the top, and a fold across the stretched front.
      float creaseX = cx - half + 2.0f * half * (0.2f + 0.6f * fraction(variant, index, 0));
      bag.creases.add(box(creaseX, cy + half - 0.05f, mouth + 0.8f * scale, creaseX + 0.3f,
          cy + half + 0.14f, tieFront - 0.3f * scale));
      float foldY = cy - half + 2.0f * half * (0.3f + 0.45f * fraction(variant, index, 8));
      float foldFrom = cx - half + 2.0f * half * (0.15f + 0.2f * fraction(variant, index, 9));
      bag.creases.add(box(foldFrom, foldY, mouth - 0.12f,
          foldFrom + 2.0f * half * (0.3f + 0.3f * fraction(variant, index, 10)), foldY + 0.25f,
          mouth + 0.1f));
      index++;
    }
    return bag;
  }

  /**
   * A lump of plastic: a box with its long edges and its front knocked back, which is as round
   * as boxes get. {@code z0} is the front.
   */
  private static void addLump(List<Box> out, float x0, float y0, float x1, float y1, float z0,
      float z1, float chamfer) {
    float c = Math.min(chamfer, Math.min((x1 - x0), (y1 - y0)) * 0.3f);
    float step = Math.min(c * 0.7f, Math.max(0.0f, (z1 - z0) * 0.4f));
    out.add(box(x0, y0 + c, z0 + step, x1, y1 - c, z1));
    out.add(box(x0 + c, y0, z0 + step, x1 - c, y1, z1));
    out.add(box(x0 + c, y0 + c, z0, x1 - c, y1 - c, z1));
  }

  /** The lines between adjacent sections along the head: the first and the last, at most. */
  private static List<Float> seams(List<Section> sections, boolean sideways) {
    List<Float> all = new ArrayList<>();
    for (int i = 0; i < sections.size(); i++) {
      for (int j = 0; j < sections.size(); j++) {
        Section a = sections.get(i);
        Section b = sections.get(j);
        float from = sideways ? a.centreX : a.centreY;
        float to = sideways ? b.centreX : b.centreY;
        float across = sideways ? Math.abs(a.centreY - b.centreY) : Math.abs(a.centreX - b.centreX);
        float gap = to - from;
        float reach = (a.size + b.size) / 2.0f;
        if (gap > 0.5f && gap <= reach + 0.75f && across < 1.0f) {
          all.add(from + a.size / 2.0f + (gap - reach) / 2.0f);
        }
      }
    }
    if (all.size() <= 2) {
      return all;
    }
    float low = Float.MAX_VALUE;
    float high = -Float.MAX_VALUE;
    for (float seam : all) {
      low = Math.min(low, seam);
      high = Math.max(high, seam);
    }
    List<Float> ends = new ArrayList<>();
    ends.add(low);
    ends.add(high);
    return ends;
  }

  /**
   * A band round the bag: four strips standing proud of its four sides. Round a vertical head it
   * lies level, {@code from}..{@code to} in y; round a sideways one it stands up, those in x.
   */
  private static void addBand(List<Box> out, boolean upright, float from, float to,
      float crossMin, float crossMax, float frontZ, float backZ, float proud) {
    if (upright) {
      out.add(box(from, crossMin - proud, frontZ - proud, to, crossMax + proud, frontZ));
      out.add(box(from, crossMin - proud, backZ, to, crossMax + proud, backZ + proud));
      out.add(box(from, crossMin - proud, frontZ, to, crossMin, backZ));
      out.add(box(from, crossMax, frontZ, to, crossMax + proud, backZ));
    } else {
      out.add(box(crossMin - proud, from, frontZ - proud, crossMax + proud, to, frontZ));
      out.add(box(crossMin - proud, from, backZ, crossMax + proud, to, backZ + proud));
      out.add(box(crossMin - proud, from, frontZ, crossMin, to, backZ));
      out.add(box(crossMax, from, frontZ, crossMax + proud, to, backZ));
    }
  }

  /** A ring facing forward: four strips round an opening, {@code frontZ}..{@code backZ} deep. */
  private static void addRing(List<Box> out, float minX, float maxX, float minY, float maxY,
      float frontZ, float backZ, float proud) {
    out.add(box(minX - proud, maxY, frontZ, maxX + proud, maxY + proud, backZ));
    out.add(box(minX - proud, minY - proud, frontZ, maxX + proud, minY, backZ));
    out.add(box(minX - proud, minY, frontZ, minX, maxY, backZ));
    out.add(box(maxX, minY, frontZ, maxX + proud, maxY, backZ));
  }

  /** A repeatable number in 0..1 for a variant's {@code item} and {@code salt}. */
  private static float fraction(int variant, int item, int salt) {
    int hash = (variant * 73856093) ^ (item * 19349663) ^ (salt * 83492791);
    hash ^= hash >>> 13;
    hash *= 0x5bd1e995;
    hash ^= hash >>> 15;
    return (hash & 0xFFFF) / 65535.0f;
  }

  private static Box box(float x0, float y0, float z0, float x1, float y1, float z1) {
    return new Box(new float[]{Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1)},
        new float[]{Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1)});
  }
}

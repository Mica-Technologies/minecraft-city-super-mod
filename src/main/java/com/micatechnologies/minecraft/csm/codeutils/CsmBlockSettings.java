package com.micatechnologies.minecraft.csm.codeutils;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;

/**
 * Everything about a block that is a constant: what it is made of, its box, how it is drawn.
 * Blocks that differ in nothing else are made by a factory ({@link BlockFactory},
 * {@link BlockRotatableNSEWFactory}, {@link BlockRotatableNSEWUDFactory},
 * {@link BlockSetFactory}) from a name and one of these, in place of a class each.
 *
 * <p>Unless it says otherwise, a block fills its cell but is neither an opaque nor a full cube,
 * gives no light and blocks none, ignores redstone, collides, and draws in the
 * {@code CUTOUT_MIPPED} layer.</p>
 *
 * <p>Settings never change. Each method returns a copy, so one constant may be the start of many
 * blocks:</p>
 *
 * <pre>
 * private static final CsmBlockSettings CHAIR =
 *     CsmBlockSettings.of(Material.WOOD, SoundType.WOOD, "axe", 1, 1F, 5F);
 *
 * initTabBlock(new BlockRotatableNSEWUDFactory("chair", CHAIR.box(2, 0, 2, 14, 16, 14)));
 * </pre>
 *
 * @since 2026.12
 */
public final class CsmBlockSettings implements Cloneable {

  public final Material material;
  public final SoundType soundType;
  public final String harvestTool;
  public final int harvestLevel;
  public final float hardness;
  public final float resistance;
  private float lightLevel;
  private int lightOpacity;
  private AxisAlignedBB box = Block.FULL_BLOCK_AABB;
  private boolean opaqueCube;
  private boolean fullCube;
  private boolean solidCell;
  private boolean connectsRedstone;
  private BlockRenderLayer renderLayer = BlockRenderLayer.CUTOUT_MIPPED;
  private boolean passable;
  private boolean collides = true;

  private CsmBlockSettings(Material material, SoundType soundType, String harvestTool,
      int harvestLevel, float hardness, float resistance) {
    this.material = material;
    this.soundType = soundType;
    this.harvestTool = harvestTool;
    this.harvestLevel = harvestLevel;
    this.hardness = hardness;
    this.resistance = resistance;
  }

  /**
   * Settings for a block of the given stuff, in the order {@link AbstractBlock}'s constructor
   * takes them.
   *
   * @param material     what it is made of
   * @param soundType    how it sounds
   * @param harvestTool  the tool class that harvests it
   * @param harvestLevel the level that tool needs
   * @param hardness     its hardness
   * @param resistance   its resistance to explosions
   *
   * @return the settings
   */
  public static CsmBlockSettings of(Material material, SoundType soundType, String harvestTool,
      int harvestLevel, float hardness, float resistance) {
    return new CsmBlockSettings(material, soundType, harvestTool, harvestLevel, hardness,
        resistance);
  }

  /** How bright it is (0 to 1), and how much light it stops (0 to 255). */
  public CsmBlockSettings light(float level, int opacity) {
    CsmBlockSettings s = copy();
    s.lightLevel = level;
    s.lightOpacity = opacity;
    return s;
  }

  /** Its box, facing north, in blocks. */
  public CsmBlockSettings box(AxisAlignedBB box) {
    CsmBlockSettings s = copy();
    s.box = box;
    return s;
  }

  /** Its box, facing north, in sixteenths of a block as a model file has it. */
  public CsmBlockSettings box(double x0, double y0, double z0, double x1, double y1, double z1) {
    return box(RotationUtils.box16(x0, y0, z0, x1, y1, z1));
  }

  /** An opaque cube: {@code getBlockIsOpaqueCube} is true. */
  public CsmBlockSettings opaqueCube() {
    CsmBlockSettings s = copy();
    s.opaqueCube = true;
    return s;
  }

  /**
   * A full cube: {@code getBlockIsFullCube} is true. One whose box does not fill the cell still
   * leaves room for a player in it ({@link AbstractBlock#leavesRoomInCell}).
   */
  public CsmBlockSettings fullCube() {
    CsmBlockSettings s = copy();
    s.fullCube = true;
    return s;
  }

  /**
   * A full cube that counts as solid although its box does not fill the cell: it pushes a player
   * out and shades the blocks round it.
   */
  public CsmBlockSettings solidCell() {
    CsmBlockSettings s = fullCube();
    s.solidCell = true;
    return s;
  }

  /** Redstone dust joins to it. */
  public CsmBlockSettings connectsRedstone() {
    CsmBlockSettings s = copy();
    s.connectsRedstone = true;
    return s;
  }

  /** The layer it draws in. */
  public CsmBlockSettings layer(BlockRenderLayer layer) {
    CsmBlockSettings s = copy();
    s.renderLayer = layer;
    return s;
  }

  /** Mobs may path through it. */
  public CsmBlockSettings passable() {
    CsmBlockSettings s = copy();
    s.passable = true;
    return s;
  }

  /** It can be walked through. */
  public CsmBlockSettings noCollision() {
    CsmBlockSettings s = copy();
    s.collides = false;
    return s;
  }

  private CsmBlockSettings copy() {
    try {
      return (CsmBlockSettings) clone();
    } catch (CloneNotSupportedException e) {
      throw new AssertionError(e);
    }
  }

  public float getLightLevel() {
    return lightLevel;
  }

  public int getLightOpacity() {
    return lightOpacity;
  }

  public AxisAlignedBB getBox() {
    return box;
  }

  public boolean isOpaqueCube() {
    return opaqueCube;
  }

  public boolean isFullCube() {
    return fullCube;
  }

  /** What {@link AbstractBlock#leavesRoomInCell} answers. */
  public boolean leavesRoomInCell() {
    return !solidCell && !Block.FULL_BLOCK_AABB.equals(box);
  }

  public boolean hasRedstoneConnection() {
    return connectsRedstone;
  }

  public BlockRenderLayer getRenderLayer() {
    return renderLayer;
  }

  public boolean isPassable() {
    return passable;
  }

  public boolean hasCollision() {
    return collides;
  }
}

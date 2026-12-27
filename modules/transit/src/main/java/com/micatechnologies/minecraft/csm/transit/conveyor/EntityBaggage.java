package com.micatechnologies.minecraft.csm.transit.conveyor;

import com.micatechnologies.minecraft.csm.codeutils.CsmEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * A bag lying in the world: a dropped item in every way (it is picked up, despawns, burns and
 * rides belts as one), drawn at bag size by {@code RenderBaggage}. Forge swaps one in for the
 * plain item entity whenever a bag's item enters the world ({@link BlockBagProp}'s item), keeping
 * the original's age, pickup delay, owner and motion. Its box is bigger than an item's, so it
 * sits on a belt as a bag does.
 *
 * <p>Registered by Core as {@code csm:baggage}, network id {@link #NETWORK_ID}.</p>
 *
 * @since 2026.12
 */
public class EntityBaggage extends EntityItem {

  public static final String NAME = "baggage";
  /** Its network id: Core's seat is 0, the Parks zipline trolley 1. */
  public static final int NETWORK_ID = 2;

  /**
   * How tall its box is; it is drawn taller. A bag that climbs a slope from under the hopper that
   * fed it is a quarter of a block up as it clears the hopper, which takes back any item that
   * reaches halfway up its side.
   */
  static final float HEIGHT = 0.27F;
  /** How wide its box is. */
  static final float WIDTH = 0.45F;

  /** The way it last moved, in degrees, for the renderer (client only, not saved). */
  public float facingYaw = Float.NaN;
  /** {@link #facingYaw} a tick ago, to turn it smoothly between ticks (client only). */
  public float prevFacingYaw = Float.NaN;

  public EntityBaggage(World world) {
    super(world);
    setSize(WIDTH, HEIGHT);
  }

  public EntityBaggage(World world, double x, double y, double z, ItemStack stack) {
    super(world, x, y, z, stack);
    setSize(WIDTH, HEIGHT);
    // growing keeps the box's corner, not its middle: a tenth of a block into what is beside it
    setPosition(x, y, z);
  }

  /** The way it faces this frame: between last tick's and this tick's, the short way round. */
  public float facingYaw(float partialTicks) {
    float now = Float.isNaN(facingYaw) ? rotationYaw : facingYaw;
    if (Float.isNaN(prevFacingYaw)) {
      return now;
    }
    return prevFacingYaw + MathHelper.wrapDegrees(now - prevFacingYaw) * partialTicks;
  }

  /** Registers the entity with Core (from Transit's pre-initialization). */
  public static void register() {
    CsmEntities.register(EntityBaggage.class, NAME, NETWORK_ID, 64, 10, true);
  }

  /** The bag that takes the place of a plain item entity as it joins the world. */
  public static EntityBaggage replacing(World world, Entity location, ItemStack stack) {
    EntityBaggage bag = new EntityBaggage(world, location.posX, location.posY, location.posZ,
        stack);
    if (location instanceof EntityItem) {
      NBTTagCompound tag = new NBTTagCompound();
      ((EntityItem) location).writeEntityToNBT(tag);
      bag.readEntityFromNBT(tag);
      bag.getEntityData().merge(location.getEntityData());
    }
    bag.motionX = location.motionX;
    bag.motionY = location.motionY;
    bag.motionZ = location.motionZ;
    bag.rotationYaw = location.rotationYaw;
    return bag;
  }

  @Override
  public void onUpdate() {
    super.onUpdate();
    if (world.isRemote) {
      prevFacingYaw = facingYaw;
      double dx = posX - prevPosX;
      double dz = posZ - prevPosZ;
      if (dx * dx + dz * dz > 1.0E-6) {
        facingYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
      } else if (Float.isNaN(facingYaw)) {
        facingYaw = rotationYaw;
      }
    }
  }
}

package com.micatechnologies.minecraft.csm.codeutils;

import com.micatechnologies.minecraft.csm.CsmConstants;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModel;
import net.minecraftforge.client.model.ModelLoaderRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;

/**
 * The reflection the model memory passes share: the fields worth following in each class, found
 * once, and the walk through Forge's unbaked models.
 */
@SideOnly(Side.CLIENT)
final class CsmModelWalk {

  /** Where Forge keeps its own container models. */
  static final String FORGE_MODELS = "net.minecraftforge.client.model.";

  private final Predicate<Field> wanted;
  private final Map<Class<?>, List<Field>> fields = new HashMap<>();

  /**
   * A walk that follows some fields only.
   *
   * @param wanted which fields; it is never asked of a static or primitive one
   */
  CsmModelWalk(Predicate<Field> wanted) {
    this.wanted = wanted;
  }

  /** A walk through unbaked models: the fields that can hold a model, or a container of them. */
  static CsmModelWalk unbaked() {
    return new CsmModelWalk(f -> {
      Class<?> t = f.getType();
      return IModel.class.isAssignableFrom(t) || Collection.class.isAssignableFrom(t)
          || Map.class.isAssignableFrom(t) || Pair.class.isAssignableFrom(t) || t == Object.class;
    });
  }

  /** The fields to follow in a class and its superclasses, opened. */
  List<Field> fieldsOf(Class<?> type) {
    List<Field> found = fields.get(type);
    if (found != null) {
      return found;
    }
    found = new ArrayList<>();
    for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
      for (Field f : c.getDeclaredFields()) {
        if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || !wanted.test(f)) {
          continue;
        }
        try {
          f.setAccessible(true);
          found.add(f);
        } catch (Throwable ignored) {
          // Skip a field the JVM will not open.
        }
      }
    }
    fields.put(type, found);
    return found;
  }

  /** Lets the field lists go, once a pass is over. */
  void clear() {
    fields.clear();
  }

  /**
   * Walks unbaked models: collections, maps' values and pairs, and the models in them.
   *
   * @param node     where to start
   * @param seen     the models met so far; each is met once
   * @param maxDepth how many steps down to go
   * @param enter    told of each model; whether to look inside it
   */
  void models(Object node, ReferenceOpenHashSet<Object> seen, int maxDepth,
      Predicate<IModel> enter) {
    if (node == null || maxDepth < 0) {
      return;
    }
    if (node instanceof Collection) {
      for (Object o : (Collection<?>) node) {
        models(o, seen, maxDepth - 1, enter);
      }
    } else if (node instanceof Map) {
      for (Object o : ((Map<?, ?>) node).values()) {
        models(o, seen, maxDepth - 1, enter);
      }
    } else if (node instanceof Pair) {
      models(((Pair<?, ?>) node).getLeft(), seen, maxDepth - 1, enter);
      models(((Pair<?, ?>) node).getRight(), seen, maxDepth - 1, enter);
    } else if (node instanceof IModel && seen.add(node) && enter.test((IModel) node)) {
      for (Field f : fieldsOf(node.getClass())) {
        try {
          models(f.get(node), seen, maxDepth - 1, enter);
        } catch (Throwable ignored) {
          // Unreadable field: what it holds is left alone.
        }
      }
    }
  }

  /**
   * Every {@code VanillaModelWrapper} inside the {@code csm:} models of Forge's cache: the copies
   * Forge made to retexture a variant, and the model files themselves.
   */
  static List<Object> csmWrappers(Map<?, ?> cache, Class<?> wrapperClass) {
    CsmModelWalk walk = unbaked();
    ReferenceOpenHashSet<Object> seen = new ReferenceOpenHashSet<>();
    List<Object> wrappers = new ArrayList<>();
    for (Map.Entry<?, ?> e : cache.entrySet()) {
      if (isCsm(e.getKey())) {
        walk.models(e.getValue(), seen, 12, model -> {
          if (wrapperClass.isInstance(model)) {
            wrappers.add(model);
            return false;
          }
          // Forge's container models (weighted variants, multi-part, multipart).
          return model.getClass().getName().startsWith(FORGE_MODELS);
        });
      }
    }
    return wrappers;
  }

  /** The class Forge wraps a JSON model in. */
  static Class<?> wrapperClass() throws ClassNotFoundException {
    return Class.forName(FORGE_MODELS + "ModelLoader$VanillaModelWrapper");
  }

  /** Forge's cache of unbaked models, by location. */
  static Map<?, ?> modelCache() throws ReflectiveOperationException {
    return (Map<?, ?>) open(ModelLoaderRegistry.class, "cache").get(null);
  }

  /** Whether a key is a location of CSM's. */
  static boolean isCsm(Object key) {
    return key instanceof ResourceLocation
        && CsmConstants.MOD_NAMESPACE.equals(((ResourceLocation) key).getNamespace());
  }

  /** A field declared by a class, opened. */
  static Field open(Class<?> type, String name) throws NoSuchFieldException {
    Field f = type.getDeclaredField(name);
    f.setAccessible(true);
    return f;
  }
}

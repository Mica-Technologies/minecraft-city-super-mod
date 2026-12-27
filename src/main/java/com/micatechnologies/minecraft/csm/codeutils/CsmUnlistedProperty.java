package com.micatechnologies.minecraft.csm.codeutils;

import java.util.function.Function;
import net.minecraftforge.common.property.IUnlistedProperty;

/**
 * An unlisted property that takes any value of its type but {@code null}: what a block hands its
 * baked model through {@link CsmExtendedBlockState}.
 *
 * @param <T> the value's type
 *
 * @since 2026.12
 */
public final class CsmUnlistedProperty<T> implements IUnlistedProperty<T> {

  private final String name;
  private final Class<T> type;
  private final Function<? super T, String> text;

  /**
   * Constructs a property whose values are written as {@link String#valueOf(Object)} has them.
   *
   * @param name the property's name
   * @param type its values' class
   */
  public CsmUnlistedProperty(String name, Class<T> type) {
    this(name, type, String::valueOf);
  }

  /**
   * Constructs a property.
   *
   * @param name the property's name
   * @param type its values' class
   * @param text how a value is written, on the debug screen for one
   */
  public CsmUnlistedProperty(String name, Class<T> type, Function<? super T, String> text) {
    this.name = name;
    this.type = type;
    this.text = text;
  }

  @Override
  public String getName() {
    return name;
  }

  @Override
  public boolean isValid(T value) {
    return value != null;
  }

  @Override
  public Class<T> getType() {
    return type;
  }

  @Override
  public String valueToString(T value) {
    return text.apply(value);
  }
}

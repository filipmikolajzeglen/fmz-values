package com.filipmikolajzeglen.values.jpa;

import java.util.Objects;
import java.util.function.Function;

import jakarta.persistence.AttributeConverter;

/**
 * Maps one immutable domain value to a single column. Subclass with concrete types and
 * a no-arg constructor, then select that converter with {@code @Convert} on the field.
 * SQL NULL bypasses the factory. A broken mapping must never silently erase a value.
 */
public abstract class ValueConverter<V, C> implements AttributeConverter<V, C>
{
   private final Function<? super V, ? extends C> write;
   private final Function<? super C, ? extends V> read;

   protected ValueConverter(Function<? super V, ? extends C> write, Function<? super C, ? extends V> read)
   {
      this.write = Objects.requireNonNull(write, "write");
      this.read = Objects.requireNonNull(read, "read");
   }

   @Override
   public final C convertToDatabaseColumn(V value)
   {
      return value == null ? null : Objects.requireNonNull(write.apply(value), "Missing column value");
   }

   @Override
   public final V convertToEntityAttribute(C column)
   {
      return column == null ? null : Objects.requireNonNull(read.apply(column), "Missing domain value");
   }
}

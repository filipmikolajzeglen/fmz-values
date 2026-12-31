package com.filipmikolajzeglen.values;

import java.math.BigInteger;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * An explicit mapping for a domain value with one JSON scalar. Decoding always calls the
 * supplied factory. Fractional numbers, overflow and string-to-number coercion are rejected.
 */
public final class ScalarCodec<V, S>
{
   private static final Set<Class<?>> SUPPORTED = Set.of(String.class, Boolean.class, Integer.class,
         Long.class, BigInteger.class);

   private final Class<V> valueType;
   private final Class<S> scalarType;
   private final Function<V, S> write;
   private final Function<S, V> read;

   private ScalarCodec(Class<V> valueType, Class<S> scalarType, Function<V, S> write, Function<S, V> read)
   {
      this.valueType = Objects.requireNonNull(valueType);
      this.scalarType = Objects.requireNonNull(scalarType);
      this.write = Objects.requireNonNull(write);
      this.read = Objects.requireNonNull(read);
      if (!SUPPORTED.contains(scalarType) || SUPPORTED.contains(valueType)
            || valueType.isPrimitive() || valueType.isAssignableFrom(scalarType))
      {
         throw new IllegalArgumentException("Expected a distinct value type and a supported JSON scalar type");
      }
   }

   public static <V, S> ScalarCodec<V, S> of(Class<V> valueType, Class<S> scalarType,
         Function<V, S> write, Function<S, V> read)
   {
      return new ScalarCodec<>(valueType, scalarType, write, read);
   }

   public Class<V> valueType()
   {
      return valueType;
   }

   public S encode(V value)
   {
      return Objects.requireNonNull(write.apply(Objects.requireNonNull(value)), "Missing scalar");
   }

   public V decode(Object scalar)
   {
      Object data = scalar;
      if (scalar instanceof Integer || scalar instanceof Long || scalar instanceof BigInteger
            || scalar instanceof Byte || scalar instanceof Short)
      {
         BigInteger number = scalar instanceof BigInteger big ? big : BigInteger.valueOf(((Number) scalar).longValue());
         try
         {
            if (scalarType == Integer.class)
            {
               data = number.intValueExact();
            }
            else if (scalarType == Long.class)
            {
               data = number.longValueExact();
            }
            else if (scalarType == BigInteger.class)
            {
               data = number;
            }
         }
         catch (ArithmeticException e)
         {
            throw new InvalidValueException("value.overflow", "Number outside the range of " + scalarType.getSimpleName(), e);
         }
      }
      if (!scalarType.isInstance(data))
      {
         throw new InvalidValueException("value.type", "Expected " + scalarType.getSimpleName() + " for " + valueType.getSimpleName());
      }
      return Objects.requireNonNull(read.apply(scalarType.cast(data)), "Missing domain value");
   }
}

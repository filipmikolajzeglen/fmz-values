package com.filipmikolajzeglen.values;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** An omitted argument or a supplied value, including an explicit null. */
public final class Input<T> implements Serializable
{
   @Serial
   private static final long serialVersionUID = 1L;

   private static final Input<?> OMITTED = new Input<>(false, null);

   private final boolean supplied;
   private final T value;

   private Input(boolean supplied, T value)
   {
      this.supplied = supplied;
      this.value = value;
   }

   /** Skip this filter or leave the target field unchanged. */
   @SuppressWarnings("unchecked")
   public static <T> Input<T> omitted()
   {
      return (Input<T>) OMITTED;
   }

   /** Supply a value. A null value is an explicit argument. */
   public static <T> Input<T> of(T value)
   {
      return new Input<>(true, value);
   }

   /** Treat a null reference as omission when importing nullable data. */
   public static <T> Input<T> omittedIfNull(T value)
   {
      return value == null ? omitted() : of(value);
   }

   /** A supplied null is still an explicit argument. */
   public boolean isSupplied()
   {
      return supplied;
   }

   public T get()
   {
      return get(() -> new NoSuchElementException("The input was omitted"));
   }

   public <X extends Throwable> T get(Supplier<? extends X> missing) throws X
   {
      if (!supplied)
      {
         throw missing.get();
      }
      return value;
   }

   public T getNotNull()
   {
      return Objects.requireNonNull(get(), "The supplied value is null");
   }

   public T or(T fallback)
   {
      return supplied ? value : fallback;
   }

   public T orNotNull(T fallback)
   {
      return Objects.requireNonNull(or(fallback), "Expected a non-null value");
   }

   /** An explicit null is passed to the consumer. Only omission skips the call. */
   public void ifSupplied(Consumer<? super T> consumer)
   {
      Objects.requireNonNull(consumer);
      if (supplied)
      {
         consumer.accept(value);
      }
   }

   public <R> Input<R> map(Function<? super T, ? extends R> mapper)
   {
      Objects.requireNonNull(mapper);
      return supplied ? of(mapper.apply(value)) : omitted();
   }

   public <R> Input<R> flatMap(Function<? super T, ? extends Input<R>> mapper)
   {
      Objects.requireNonNull(mapper);
      return supplied ? Objects.requireNonNull(mapper.apply(value)) : omitted();
   }

   public Stream<T> stream()
   {
      return supplied ? Stream.of(value) : Stream.empty();
   }

   public static <T> Input<T> fromOnlyElement(Collection<T> elements)
   {
      return elements.stream().collect(toInput());
   }

   /** Collect zero or one element. Null counts as one element. */
   public static <T> Collector<T, ?, Input<T>> toInput()
   {
      return Collectors.reducing(omitted(), Input::of, (left, right) -> {
         if (left.supplied && right.supplied)
         {
            throw new IllegalArgumentException("Expected at most one element");
         }
         return left.supplied ? left : right;
      });
   }

   @Override
   public boolean equals(Object other)
   {
      return other instanceof Input<?> input && supplied == input.supplied && Objects.equals(value, input.value);
   }

   @Override
   public int hashCode()
   {
      return 31 * Boolean.hashCode(supplied) + Objects.hashCode(value);
   }

   @Override
   public String toString()
   {
      return supplied ? "Input[" + value + "]" : "Input.omitted";
   }
}

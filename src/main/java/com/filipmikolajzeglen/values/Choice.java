package com.filipmikolajzeglen.values;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The caller chooses a value (possibly null) or lets the recipient decide. */
public final class Choice<T> implements Serializable
{
   @Serial
   private static final long serialVersionUID = 1L;

   private static final Choice<?> DEFAULT = new Choice<>(Input.omitted());

   private final Input<T> chosen;

   private Choice(Input<T> chosen)
   {
      this.chosen = chosen;
   }

   @SuppressWarnings("unchecked")
   public static <T> Choice<T> useDefault()
   {
      return (Choice<T>) DEFAULT;
   }

   public static <T> Choice<T> of(T value)
   {
      return new Choice<>(Input.of(value));
   }

   public static <T> Choice<T> useDefaultIfNull(T value)
   {
      return value == null ? useDefault() : of(value);
   }

   /** True for an explicit choice, including null. */
   public boolean isExplicit()
   {
      return chosen.isSupplied();
   }

   public T orDefault(T fallback)
   {
      return chosen.or(fallback);
   }

   public T orDefaultNotNull(T fallback)
   {
      return chosen.orNotNull(fallback);
   }

   public T orDefaultGet(Supplier<? extends T> fallback)
   {
      return isExplicit() ? chosen.get() : fallback.get();
   }

   public T orDefaultGetNotNull(Supplier<? extends T> fallback)
   {
      return Objects.requireNonNull(orDefaultGet(fallback), "Expected a non-null value");
   }

   public void perform(Consumer<? super T> onChosen, Runnable onDefault)
   {
      if (isExplicit())
      {
         onChosen.accept(chosen.get());
      }
      else
      {
         onDefault.run();
      }
   }

   public void pushInto(Consumer<? super T> setter, T fallback)
   {
      setter.accept(orDefault(fallback));
   }

   public void pushIntoSupplied(Consumer<? super T> setter, Supplier<? extends T> fallback)
   {
      setter.accept(orDefaultGet(fallback));
   }

   public <R> Choice<R> map(Function<? super T, ? extends R> mapper)
   {
      Objects.requireNonNull(mapper);
      return isExplicit() ? of(mapper.apply(chosen.get())) : useDefault();
   }

   public <R> Choice<R> flatMap(Function<? super T, ? extends Choice<R>> mapper)
   {
      Objects.requireNonNull(mapper);
      return isExplicit() ? Objects.requireNonNull(mapper.apply(chosen.get())) : useDefault();
   }

   public Stream<T> stream()
   {
      return chosen.stream();
   }

   public static <T> Choice<T> fromOnlyElement(Collection<T> elements)
   {
      return elements.stream().collect(toChoice());
   }

   public static <T> Collector<T, ?, Choice<T>> toChoice()
   {
      return Collectors.collectingAndThen(Input.<T>toInput(), Choice::new);
   }

   @Override
   public boolean equals(Object other)
   {
      return other instanceof Choice<?> choice && chosen.equals(choice.chosen);
   }

   @Override
   public int hashCode()
   {
      return chosen.hashCode();
   }

   @Override
   public String toString()
   {
      return isExplicit() ? "Choice[" + chosen.get() + "]" : "Choice.useDefault";
   }
}

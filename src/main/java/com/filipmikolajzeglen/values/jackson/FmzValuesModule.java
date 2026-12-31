package com.filipmikolajzeglen.values.jackson;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.ContextualDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.filipmikolajzeglen.values.Choice;
import com.filipmikolajzeglen.values.Input;
import com.filipmikolajzeglen.values.InvalidValueException;
import com.filipmikolajzeglen.values.ScalarCodec;

/** Jackson 2 support. An empty object means omitted/default, a value member means supplied. */
public final class FmzValuesModule extends SimpleModule
{
   private final Set<Class<?>> registered = new HashSet<>();

   public FmzValuesModule()
   {
      super("fmz-values");
      addSerializer(Input.class, new Writer<>(Input::isSupplied, Input::get));
      addSerializer(Choice.class, new Writer<>(Choice::isExplicit, choice -> choice.orDefault(null)));
      addDeserializer(Input.class, new Reader<>(Input::omitted, Input::of, null));
      addDeserializer(Choice.class, new Reader<>(Choice::useDefault, Choice::of, null));
   }

   /** Register before installing the module on the mapper. */
   public <V> FmzValuesModule addValue(ScalarCodec<V, ?> codec)
   {
      Class<V> type = codec.valueType();
      if (type == Input.class || type == Choice.class || !registered.add(type))
      {
         throw new IllegalArgumentException("Duplicate mapping for " + type.getName());
      }
      addSerializer(type, new JsonSerializer<V>()
      {
         @Override
         public void serialize(V value, JsonGenerator generator, SerializerProvider provider) throws IOException
         {
            provider.defaultSerializeValue(codec.encode(value), generator);
         }
      });
      addDeserializer(type, new JsonDeserializer<V>()
      {
         @Override
         public V deserialize(JsonParser parser, DeserializationContext context) throws IOException
         {
            try
            {
               return codec.decode(switch (parser.currentToken())
               {
                  case VALUE_STRING -> parser.getText();
                  case VALUE_NUMBER_INT -> parser.getBigIntegerValue();
                  case VALUE_TRUE, VALUE_FALSE -> parser.getBooleanValue();
                  default -> throw new InvalidValueException("value.type", "Expected a JSON scalar for " + type.getSimpleName());
               });
            }
            catch (IllegalArgumentException | ArithmeticException e)
            {
               throw JsonMappingException.from(parser, "Invalid " + type.getSimpleName(), e);
            }
         }
      });
      return this;
   }

   private static final class Writer<T> extends JsonSerializer<T>
   {
      private final Predicate<T> present;
      private final Function<T, ?> value;

      Writer(Predicate<T> present, Function<T, ?> value)
      {
         this.present = present;
         this.value = value;
      }

      @Override
      public boolean isEmpty(SerializerProvider provider, T wrapper)
      {
         return wrapper == null || !present.test(wrapper);
      }

      @Override
      public void serialize(T wrapper, JsonGenerator generator, SerializerProvider provider) throws IOException
      {
         generator.writeStartObject();
         if (present.test(wrapper))
         {
            generator.writeFieldName("value");
            provider.defaultSerializeValue(value.apply(wrapper), generator);
         }
         generator.writeEndObject();
      }
   }

   private static final class Reader<T> extends JsonDeserializer<T> implements ContextualDeserializer
   {
      private final Supplier<T> empty;
      private final Function<Object, T> present;
      private final JavaType content;

      Reader(Supplier<T> empty, Function<Object, T> present, JavaType content)
      {
         this.empty = empty;
         this.present = present;
         this.content = content;
      }

      @Override
      public JsonDeserializer<?> createContextual(DeserializationContext context, BeanProperty property)
      {
         return new Reader<>(empty, present, context.getContextualType().containedTypeOrUnknown(0));
      }

      @Override
      public T deserialize(JsonParser parser, DeserializationContext context) throws IOException
      {
         if (!parser.isExpectedStartObjectToken())
         {
            return context.reportInputMismatch(this, "Expected an object with an optional 'value' field");
         }
         if (parser.nextToken() == JsonToken.END_OBJECT)
         {
            return empty.get();
         }
         if (!parser.hasToken(JsonToken.FIELD_NAME) || !"value".equals(parser.currentName()))
         {
            return context.reportInputMismatch(this, "Expected 'value'");
         }
         Object value = parser.nextToken() == JsonToken.VALUE_NULL ? null : context.readValue(parser, content);
         if (parser.nextToken() != JsonToken.END_OBJECT)
         {
            return context.reportInputMismatch(this, "Only one 'value' field is allowed");
         }
         return present.apply(value);
      }
   }
}

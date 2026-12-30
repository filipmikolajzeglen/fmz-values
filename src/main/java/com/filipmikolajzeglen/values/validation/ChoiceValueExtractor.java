package com.filipmikolajzeglen.values.validation;

import com.filipmikolajzeglen.values.Choice;
import jakarta.validation.valueextraction.ExtractedValue;
import jakarta.validation.valueextraction.ValueExtractor;

public final class ChoiceValueExtractor implements ValueExtractor<Choice<@ExtractedValue ?>>
{
   @Override
   public void extractValues(Choice<?> wrapper, ValueReceiver receiver)
   {
      wrapper.perform(value -> receiver.value(null, value), () -> {});
   }
}

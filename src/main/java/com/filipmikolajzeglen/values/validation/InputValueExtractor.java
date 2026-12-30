package com.filipmikolajzeglen.values.validation;

import com.filipmikolajzeglen.values.Input;
import jakarta.validation.valueextraction.ExtractedValue;
import jakarta.validation.valueextraction.ValueExtractor;

public final class InputValueExtractor implements ValueExtractor<Input<@ExtractedValue ?>>
{
   @Override
   public void extractValues(Input<?> wrapper, ValueReceiver receiver)
   {
      wrapper.ifSupplied(value -> receiver.value(null, value));
   }
}

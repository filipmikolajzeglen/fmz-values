package com.filipmikolajzeglen.values;

record Minutes(int value)
{
   static final ScalarCodec<Minutes, Integer> CODEC = ScalarCodec.of(Minutes.class, Integer.class,
         Minutes::value, Minutes::new);

   Minutes
   {
      if (value <= 0)
      {
         throw new InvalidValueException("minutes.positive", "Expected positive minutes");
      }
   }
}

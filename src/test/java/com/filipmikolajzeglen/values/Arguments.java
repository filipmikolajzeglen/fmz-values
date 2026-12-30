package com.filipmikolajzeglen.values;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class Arguments
{
   @NotNull public Input<@NotBlank String> label = Input.omitted();
   @NotNull public Choice<@NotNull Input<@NotNull Boolean>> active = Choice.useDefault();
}

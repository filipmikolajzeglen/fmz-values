package com.filipmikolajzeglen.values;

import java.util.Objects;

/** An error at a property path. An empty path denotes a failure on the whole object. */
public record ValidationError(String path, String code, String message)
{
   public ValidationError
   {
      Objects.requireNonNull(path, "path");
      Objects.requireNonNull(code, "code");
      Objects.requireNonNull(message, "message");
   }
}

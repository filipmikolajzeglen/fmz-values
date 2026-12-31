package com.filipmikolajzeglen.values;

import java.io.Serial;

/** A domain failure with a stable code. Do not put a rejected value in the message. */
public class InvalidValueException extends IllegalArgumentException
{
   @Serial
   private static final long serialVersionUID = 1L;

   private final String code;

   public InvalidValueException(String code, String message)
   {
      this(code, message, null);
   }

   public InvalidValueException(String code, String message, Throwable cause)
   {
      super(message, cause);
      if (code == null || code.isBlank() || message == null || message.isBlank())
      {
         throw new IllegalArgumentException("Expected a non-blank error code and message");
      }
      this.code = code;
   }

   public String getCode()
   {
      return code;
   }

   public ValidationError at(String path)
   {
      return new ValidationError(path, code, getMessage());
   }
}

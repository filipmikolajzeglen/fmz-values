package com.filipmikolajzeglen.values.validation;

import java.util.Comparator;
import java.util.List;

import com.filipmikolajzeglen.values.ValidationError;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;

/** Convert Jakarta violations to ordered errors without retaining the root bean or rejected value. */
public final class ValidationErrors
{
   private ValidationErrors() {}

   public static List<ValidationError> from(ConstraintViolationException failure)
   {
      return failure.getConstraintViolations().stream()
            .map(ValidationErrors::error)
            .sorted(Comparator.comparing(ValidationError::path)
                  .thenComparing(ValidationError::code)
                  .thenComparing(ValidationError::message))
            .toList();
   }

   private static ValidationError error(ConstraintViolation<?> violation)
   {
      var code = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
      return new ValidationError(violation.getPropertyPath().toString(), code, violation.getMessage());
   }
}

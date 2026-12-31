# FMZ Values

**English** · [Polski](README.pl.md)

`Input<T>` records whether the caller supplied an argument. `Choice<T>` records whether the caller made a decision or left it to the recipient. Both types are immutable, serializable wrappers for Java 21.

| Caller intent | `Input<T>` | `Choice<T>` |
| --- | --- | --- |
| Missing | `Input.omitted()` skips a filter or a change | `Choice.useDefault()` lets the command apply its rule |
| Explicit null | `Input.of(null)` supplies null | `Choice.of(null)` chooses null |
| Value | `Input.of(false)` supplies false | `Choice.of(false)` overrides a default |

Use Java `Optional<T>` for a result with zero or one non-null value, including `ResultStrategy.optional()`.

## Installation

Run `mvn clean install` with JDK 21 and `com.filipmikolajzeglen:fmz-parent:2.0.4` available. The two types need only the JDK at runtime. Jackson 2, Jakarta Validation and Jakarta Persistence are optional. Add the API and implementation for each adapter you use.

```xml
<dependency>
  <groupId>com.filipmikolajzeglen</groupId>
  <artifactId>fmz-values</artifactId>
  <version>1.0.0-SNAPSHOT</version>
</dependency>
```

## Command and query arguments

```java
import com.filipmikolajzeglen.values.Choice;
import com.filipmikolajzeglen.values.Input;

Choice<Boolean> active = Choice.useDefault();
boolean enabled = active.orDefaultNotNull(true);

Input<String> description = Input.of(null);
description.ifSupplied(entity::setDescription);

Choice<Input<Boolean>> request = Choice.of(Input.omitted());
Input<Boolean> filter = request.orDefaultNotNull(Input.of(true));
```

The last caller explicitly disables the filter. With `Choice.useDefault()` the same command would request active rows only. Keep the choice intact through the DTO assembler and resolve it where the rule lives.

* `Input.isSupplied()` and `Choice.isExplicit()` return true for an explicit null. `get()` throws on an omitted input. `or` and `orDefault` substitute only for omission or delegation. The `NotNull` forms reject a null result.
* `orDefaultGet` computes the fallback lazily. `perform` selects one action. `pushInto` and `pushIntoSupplied` always invoke the setter with the resolved value.
* `map`, `flatMap`, `ifSupplied` and `stream` pass through a supplied null. `map` keeps a null return value wrapped. Use `Input.omittedIfNull` or `Choice.useDefaultIfNull` only when null should count as missing.
* `Input.toInput()` and `Choice.toChoice()` collect zero or one item. The `fromOnlyElement` factories follow the same rule. A single null counts as one item. Two items fail.
* Serialization and immutability of a wrapped object remain the responsibility of its owner. Copy mutable collections at the boundary.

## JSON and validation

Initialize input fields or builder defaults to `Input.omitted()` and `Choice.useDefault()`. A missing property keeps that default. The wire format also supports nested types such as `Choice<Input<Boolean>>`.

| JSON | Meaning |
| --- | --- |
| `{"field":{}}` | Omitted input or delegated choice |
| `{"field":{"value":null}}` | Explicit null |
| `{"field":{"value":false}}` | Explicit false |
| `{"field":{"value":{}}}` | Explicit choice to omit a filter for `Choice<Input<Boolean>>` |
| `{"field":null}` | Null wrapper, reject it on required fields |

Jackson 2 discovers `com.filipmikolajzeglen.values.jackson.FmzValuesModule` through `findAndRegisterModules()`. You can also register it explicitly with `registerModule(new FmzValuesModule())`. `NON_EMPTY` skips omitted inputs and delegated choices while keeping explicit nulls. The FMZ Spring adapter provides the module with `@EnableCqrs`. The FMZ Micronaut adapter provides matching Serde beans.

A Jakarta Validation provider discovers both value extractors through `ServiceLoader`. Put `@NotNull` on the wrapper to reject a null reference and on the type argument to reject an explicitly supplied null. For example, `@NotNull Input<@NotNull String> label = Input.omitted()` accepts omission. Add `@NotBlank` to the type argument when blank strings are invalid.

See [value tests](src/test/groovy/com/filipmikolajzeglen/values/ValuesSpec.groovy) and [JSON and validation tests](src/test/groovy/com/filipmikolajzeglen/values/ValuesIntegrationSpec.groovy).

## Domain values and validation errors

Put invariants in the domain type. Calling the same constructor from an assembler, a JSON reader or a JPA converter makes the same checks apply at every entry point.

```java
import com.filipmikolajzeglen.values.InvalidValueException;

public record Minutes(int value) {
    public Minutes {
        if (value <= 0) {
            throw new InvalidValueException("minutes.positive", "Expected a positive number of minutes");
        }
    }
}
```

Use `failure.at("minutes")` on an `InvalidValueException` to get a `ValidationError(path, code, message)`. Put constraints on a command or query for rules specific to that operation. With a Jakarta Validation provider, `com.filipmikolajzeglen.values.validation.ValidationErrors.from(failure)` maps a `ConstraintViolationException` to an immutable list sorted by path, annotation name and message. A supplied null in `Input<@NotNull Minutes>` produces code `NotNull`. An omitted input skips the type argument constraint.

The errors contain no reference to the bean or rejected value. Use messages that do not interpolate sensitive fields. Translate the codes at the application boundary. Catch persistence failures separately from caller errors, even when both originate from the same constructor.

## Single-column JPA values

Add `jakarta.persistence:jakarta.persistence-api` and a JPA provider. Keep a concrete converter next to the persistent model.

```java
import com.filipmikolajzeglen.values.jpa.ValueConverter;
import jakarta.persistence.Converter;

@Converter
public class MinutesConverter extends ValueConverter<Minutes, Integer> {
    public MinutesConverter() {
        super(Minutes::value, Minutes::new);
    }
}
```

Use `@Convert(converter = MinutesConverter.class)` on the `Minutes` field. SQL `NULL` and Java `null` pass through without invoking either function. A mapping returning null for a non-null argument fails. Invalid stored values fail on read. Define nullability and check constraints in the schema as well. Use `@Embeddable` for a structured value stored in several columns. Keep generated identifiers in a type supported by your provider.

## Scalar JSON values

Register one mapping per domain type. For Jackson 2, configure the module **before** registering it with the mapper. Register this configured instance first if using module discovery, because Jackson can ignore a second module with the same ID.

```java
import com.fasterxml.jackson.databind.ObjectMapper;
import com.filipmikolajzeglen.values.ScalarCodec;
import com.filipmikolajzeglen.values.jackson.FmzValuesModule;

var minutes = ScalarCodec.of(Minutes.class, Integer.class, Minutes::value, Minutes::new);
var mapper = new ObjectMapper().registerModule(new FmzValuesModule().addValue(minutes));
var duration = mapper.readValue("15", Minutes.class);
```

`Minutes` uses JSON `15`. An `Input<Minutes>` property uses `{"value":15}`. Omission, explicit null and the `Choice` envelope keep their original meaning. Use the same codec in a Spring bean or a Micronaut `ScalarValueSerde` subclass. The mapping is explicit. Legacy formats containing a class name or multiple properties require an application adapter.

Supported scalar types are `String`, `Boolean`, `Integer`, `Long` and `BigInteger`. Integer mappings reject floating-point tokens (including `15.0` and `1e2`), quoted numbers and overflow. The codes are `value.type` and `value.overflow`. A domain failure keeps its own code as the cause of the mapping exception. For exact decimals, define an explicit string contract or a dedicated adapter.

See [converter tests](src/test/groovy/com/filipmikolajzeglen/values/ValueConverterSpec.groovy) and [scalar JSON tests](src/test/groovy/com/filipmikolajzeglen/values/ScalarCodecSpec.groovy).

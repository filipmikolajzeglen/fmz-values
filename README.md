# FMZ Values

`Input<T>` records whether the caller supplied an argument. `Choice<T>` records whether the caller made a decision or left it to the recipient. Both types are immutable, serializable wrappers for Java 21.

| Caller intent | `Input<T>` | `Choice<T>` |
| --- | --- | --- |
| Missing | `Input.omitted()` skips a filter or a change | `Choice.useDefault()` lets the command apply its rule |
| Explicit null | `Input.of(null)` supplies null | `Choice.of(null)` chooses null |
| Value | `Input.of(false)` supplies false | `Choice.of(false)` overrides a default |

Use Java `Optional<T>` for a result with zero or one non-null value, including `ResultStrategy.optional()`.

## Installation

Run `mvn clean install` with JDK 21 and `com.filipmikolajzeglen:fmz-parent:2.0.4` available. The two types need only the JDK at runtime. Jackson 2 and Jakarta Validation are optional.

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

# FMZ Values

[English](README.md) · **Polski**

`Input<T>` określa, czy wywołujący przekazał argument. `Choice<T>` określa, czy podjął decyzję, czy pozostawił ją odbiorcy. Oba typy są niemodyfikowalnymi, serializowalnymi kontenerami dla Javy 21.

| Intencja | `Input<T>` | `Choice<T>` |
| --- | --- | --- |
| Pominięcie | `Input.omitted()` pomija filtr lub zmianę | `Choice.useDefault()` zostawia decyzję komendzie |
| Jawny null | `Input.of(null)` przekazuje null | `Choice.of(null)` wybiera null |
| Wartość | `Input.of(false)` przekazuje false | `Choice.of(false)` zastępuje domyślną decyzję |

Dla wyniku zawierającego zero lub jeden element stosuj `Optional<T>`, również przy `ResultStrategy.optional()`.

## Instalacja

Uruchom `mvn clean install` z JDK 21 i dostępnym `com.filipmikolajzeglen:fmz-parent:2.0.4`. Oba kontenery działają z samym JDK. Jackson 2, Jakarta Validation i Jakarta Persistence są opcjonalne. Dodaj API i implementację dla wybranego adaptera.

```xml
<dependency>
  <groupId>com.filipmikolajzeglen</groupId>
  <artifactId>fmz-values</artifactId>
  <version>1.0.0-SNAPSHOT</version>
</dependency>
```

## Argumenty komend i zapytań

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

Ostatni przykład jawnie wyłącza filtr. Dla `Choice.useDefault()` komenda wybrałaby aktywne rekordy. Przenieś decyzję przez assembler DTO i rozstrzygnij ją w miejscu definiującym regułę.

- `Input.isSupplied()` i `Choice.isExplicit()` zwracają true dla jawnego null. `get()` zgłasza wyjątek dla pominiętego argumentu. `or` i `orDefault` podstawiają wartość tylko przy pominięciu lub delegacji. Warianty `NotNull` odrzucają pustą referencję wyniku.
- `orDefaultGet` oblicza wartość domyślną dopiero w razie potrzeby. `perform` wybiera jedną akcję. `pushInto` i `pushIntoSupplied` przekazują rozstrzygniętą wartość do settera.
- `map`, `flatMap`, `ifSupplied` i `stream` przekazują również jawny null. `map` zachowuje null zwrócony przez funkcję w kontenerze. Używaj `Input.omittedIfNull` i `Choice.useDefaultIfNull` tylko wtedy, gdy null oznacza brak argumentu.
- Kolektory `Input.toInput()` oraz `Choice.toChoice()` i fabryki `fromOnlyElement` przyjmują zero lub jeden element. Jeden null jest elementem. Dwa elementy powodują błąd.
- Zadbaj o serializację i niemodyfikowalność samej wartości. Kopiuj modyfikowalne kolekcje na granicy operacji.

## JSON i walidacja

Ustaw wartości początkowe pól lub buildera na `Input.omitted()` i `Choice.useDefault()`. Brak właściwości w JSON zachowuje ustawienie. Format obejmuje również `Choice<Input<Boolean>>`.

| JSON | Znaczenie |
| --- | --- |
| `{"field":{}}` | Pominięcie lub delegacja |
| `{"field":{"value":null}}` | Jawny null |
| `{"field":{"value":false}}` | Jawne false |
| `{"field":{"value":{}}}` | Jawna decyzja o pominięciu filtra dla `Choice<Input<Boolean>>` |
| `{"field":null}` | Brak kontenera, niedozwolony dla pól wymaganych |

Jackson 2 odnajduje `com.filipmikolajzeglen.values.jackson.FmzValuesModule` przez `findAndRegisterModules()`. Ręczna rejestracja to `registerModule(new FmzValuesModule())`. `NON_EMPTY` pomija brak argumentu i delegację, zachowując jawne wartości null. W Springu moduł dostarcza `@EnableCqrs`, a w Micronaucie działają odpowiadające mu beany Serde.

Implementacja Jakarta Validation wykrywa oba ekstraktory przez `ServiceLoader`. W `@NotNull Input<@NotNull String> label = Input.omitted()` pierwsza adnotacja wymaga kontenera, druga odrzuca jawny null. Pominięcie jest dopuszczalne. `@NotBlank` na argumencie typu odrzuci również puste teksty.

[Testy wartości](src/test/groovy/com/filipmikolajzeglen/values/ValuesSpec.groovy) · [Testy JSON i walidacji](src/test/groovy/com/filipmikolajzeglen/values/ValuesIntegrationSpec.groovy)

## Wartości domenowe i błędy walidacji

Umieść reguły wspólne dla wszystkich zastosowań w typie domenowym. Wywołuj ten sam konstruktor w assemblerze, przy odczycie JSON i w konwerterze JPA.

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

Na `InvalidValueException` wywołaj `failure.at("minutes")`, aby otrzymać `ValidationError(path, code, message)`. Ograniczenia konkretnej operacji definiuj na komendzie lub zapytaniu. `com.filipmikolajzeglen.values.validation.ValidationErrors.from(failure)` przekształca `ConstraintViolationException` w niemodyfikowalną listę posortowaną według ścieżki, nazwy adnotacji i komunikatu. Jawny null w `Input<@NotNull Minutes>` daje kod `NotNull`. Pominięcie argumentu pomija sprawdzenie wartości.

Błędy nie przechowują referencji do obiektu ani odrzuconej wartości. Nie umieszczaj danych poufnych w komunikatach. Tłumacz kody na granicy aplikacji. Błędy odczytu bazy obsługuj oddzielnie od błędnych argumentów wywołania, nawet gdy pochodzą z tego samego konstruktora.

## Mapowanie na jedną kolumnę JPA

Dodaj `jakarta.persistence:jakarta.persistence-api` i implementację JPA. Konkretny konwerter umieść obok modelu trwałości.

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

Na polu `Minutes` zastosuj `@Convert(converter = MinutesConverter.class)`. SQL NULL i Java null przechodzą bez wywoływania funkcji. Zwrócenie null dla przekazanej wartości powoduje błąd. Odczyt niepoprawnych danych również kończy się błędem. Odwzoruj ograniczenia `NOT NULL` i `CHECK` w bazie. Dla wielu kolumn rozważ `@Embeddable`. Dla generowanych identyfikatorów wybierz typ obsługiwany przez dostawcę JPA.

## Pojedyncza wartość JSON

Zarejestruj jedno mapowanie na typ domenowy. Skonfiguruj moduł Jacksona 2 przed jego pierwszą rejestracją. Przy automatycznym wykrywaniu Jackson może pominąć drugą instancję o tym samym identyfikatorze.

```java
import com.fasterxml.jackson.databind.ObjectMapper;
import com.filipmikolajzeglen.values.ScalarCodec;
import com.filipmikolajzeglen.values.jackson.FmzValuesModule;

var minutes = ScalarCodec.of(Minutes.class, Integer.class, Minutes::value, Minutes::new);
var mapper = new ObjectMapper().registerModule(new FmzValuesModule().addValue(minutes));
var duration = mapper.readValue("15", Minutes.class);
```

`Minutes` ma postać `15`, a `Input<Minutes>` ma postać `{"value":15}`. Zachowano znaczenie pominięcia, jawnego null i kontenera `Choice`. Użyj tego samego kodeka jako beana Springa albo w podklasie `ScalarValueSerde` w Micronaucie. Historyczny format z nazwą klasy lub wieloma polami wymaga adaptera aplikacji.

Obsługiwane typy to `String`, `Boolean`, `Integer`, `Long` i `BigInteger`. Mapowania liczb całkowitych odrzucają liczby zmiennoprzecinkowe, w tym `15.0` i `1e2`, liczby w cudzysłowie oraz przekroczenie zakresu. Kody błędów to `value.type` i `value.overflow`. Błąd domenowy zachowuje własny kod w przyczynie wyjątku mapowania. Dla dokładnych ułamków dziesiętnych ustal format tekstowy lub własny adapter.

[Testy konwertera](src/test/groovy/com/filipmikolajzeglen/values/ValueConverterSpec.groovy) · [Testy JSON](src/test/groovy/com/filipmikolajzeglen/values/ScalarCodecSpec.groovy)

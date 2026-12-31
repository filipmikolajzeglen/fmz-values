package com.filipmikolajzeglen.values

import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.ObjectMapper
import com.filipmikolajzeglen.values.validation.ValidationErrors
import jakarta.validation.ConstraintViolationException
import jakarta.validation.Validation
import org.hibernate.validator.messageinterpolation.ParameterMessageInterpolator
import spock.lang.Specification

class ValuesIntegrationSpec extends Specification {
   private final ObjectMapper json = new ObjectMapper().findAndRegisterModules()

   def "Jackson preserves nested types and explicit null - #input"() {
      when:
      def dto = json.readValue(input, Arguments)

      then:
      dto.label == expectedLabel
      dto.active == choice
      def again = json.readValue(json.writeValueAsBytes(dto), Arguments)
      again.label == expectedLabel && again.active == choice

      where:
      input                                              | expectedLabel   | choice
      '{}'                                               | Input.omitted() | Choice.useDefault()
      '{"label":{},"active":{}}'                         | Input.omitted() | Choice.useDefault()
      '{"label":{"value":null},"active":{"value":null}}' | Input.of(null)  | Choice.of(null)
      '{"label":{"value":"X"},"active":{"value":{}}}'    | Input.of('X')   | Choice.of(Input.omitted())
      '{"active":{"value":{"value":false}}}'             | Input.omitted() | Choice.of(Input.of(false))
      '{"label":null,"active":null}'                     | null            | null
   }

   def "NON_EMPTY omits defaults but retains an explicitly chosen null"() {
      given:
      json.setSerializationInclusion(JsonInclude.Include.NON_EMPTY)

      expect:
      json.writeValueAsString(new Arguments()) == '{}'
      json.writeValueAsString(new Arguments(label: Input.of(null))) == '{"label":{"value":null}}'
      json.readValue('{"value":[1,2]}', new TypeReference<Input<List<Long>>>() {}).get().first() instanceof Long
   }

   def "malformed wrappers fail instead of silently omitting input"() {
      when:
      json.readValue(input, Arguments)

      then:
      thrown(JsonMappingException)

      where:
      input << ['{"active":{"typo":1}}', '{"label":"raw"}', '{"label":{"value":"X","value":"Y"}}']
   }

   def "Jakarta validation checks only present elements including nested explicit null"() {
      given:
      def factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()
      def validator = factory.validator

      expect:
      validator.validate(new Arguments()).empty
      validator.validate(new Arguments(active: Choice.of(Input.omitted()))).empty
      validator.validate(new Arguments(label: Input.of(null))).size() == 1
      validator.validate(new Arguments(label: Input.of(' '))).size() == 1
      validator.validate(new Arguments(active: Choice.of(Input.of(null)))).size() == 1
      validator.validate(new Arguments(label: null, active: null)).size() == 2

      cleanup:
      factory?.close()
   }

   def "constraint errors have deterministic paths and codes without a rejected-value field"() {
      given:
      def factory = Validation.byDefaultProvider().configure()
            .messageInterpolator(new ParameterMessageInterpolator()).buildValidatorFactory()
      def dto = new Arguments(label: Input.of(' '), active: Choice.of(Input.of(null)))
      def violations = factory.validator.validate(dto)
      def errors = ValidationErrors.from(new ConstraintViolationException(violations))

      expect:
      errors*.path == ['active', 'label']
      errors*.code == ['NotNull', 'NotBlank']
      errors.every { !it.message().isBlank() }

      when:
      errors.clear()

      then:
      thrown(UnsupportedOperationException)

      cleanup:
      factory.close()
   }
}

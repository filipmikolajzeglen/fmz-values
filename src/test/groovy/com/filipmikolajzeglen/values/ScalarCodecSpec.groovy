package com.filipmikolajzeglen.values

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.JsonMappingException
import com.fasterxml.jackson.databind.ObjectMapper
import com.filipmikolajzeglen.values.jackson.FmzValuesModule
import spock.lang.Specification

class ScalarCodecSpec extends Specification {
   def mapper = new ObjectMapper().registerModule(new FmzValuesModule().addValue(Minutes.CODEC))

   def "a registered value round trips alone and in nested wrappers"() {
      given:
      def type = new TypeReference<Choice<Input<Minutes>>>() {}
      def dto = Choice.of(Input.of(new Minutes(15)))

      expect:
      mapper.writeValueAsString(new Minutes(15)) == '15'
      mapper.readValue('15', Minutes) == new Minutes(15)
      mapper.readValue('null', Minutes) == null
      mapper.writeValueAsString(dto) == '{"value":{"value":15}}'
      mapper.readValue('{"value":{"value":15}}', type) == dto
      mapper.readValue('{"value":{"value":null}}', type) == Choice.of(Input.of(null))
      mapper.readValue('{"value":{}}', type) == Choice.of(Input.omitted())
   }

   def "Jackson rejects invalid or lossy inputs #json"() {
      when:
      mapper.readValue(json, Minutes)

      then:
      thrown(JsonMappingException)

      where:
      json << ['15.9', '15.0', '1e2', '"15"', 'true', '0', '-1', '2147483648', '{}', '[]']
   }

   def "the module rejects duplicate registrations"() {
      when:
      new FmzValuesModule().addValue(Minutes.CODEC).addValue(Minutes.CODEC)

      then:
      thrown(IllegalArgumentException)
   }

   static record Id(long value) {}
   static record Code(String value) {}
   static record Flag(boolean value) {}

   def "long identifiers keep precision and strings and booleans keep their type"() {
      given:
      def module = new FmzValuesModule()
            .addValue(ScalarCodec.of(Id, Long, { it.value() }, { new Id(it) }))
            .addValue(ScalarCodec.of(Code, String, { it.value() }, { new Code(it) }))
            .addValue(ScalarCodec.of(Flag, Boolean, { it.value() }, { new Flag(it) }))
      def json = new ObjectMapper().registerModule(module)

      expect:
      json.readValue('9223372036854775807', Id).value() == Long.MAX_VALUE
      json.readValue('"001"', Code).value() == '001'
      json.readValue('false', Flag) == new Flag(false)

      when:
      json.readValue('9223372036854775808', Id)

      then:
      thrown(JsonMappingException)
   }

   def "Jackson preserves the domain failure and its machine readable code"() {
      when:
      mapper.readValue(json, Minutes)

      then:
      def error = thrown(JsonMappingException)
      error.cause instanceof InvalidValueException
      error.cause.code == code
      error.cause.at('duration') == new ValidationError('duration', code, error.cause.message)

      where:
      json         | code
      '0'          | 'minutes.positive'
      '15.9'       | 'value.type'
      '2147483648' | 'value.overflow'
   }

   def "a domain mapping must not override scalar serializers or recurse on its own output"() {
      when:
      ScalarCodec.of(domain, scalar, { it }, { it })

      then:
      thrown(IllegalArgumentException)

      where:
      domain  | scalar
      Integer | String
      Long    | Long
      Object  | Integer
      Code    | Double
   }
}

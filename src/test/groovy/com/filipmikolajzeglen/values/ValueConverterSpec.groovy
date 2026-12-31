package com.filipmikolajzeglen.values

import com.filipmikolajzeglen.values.jpa.ValueConverter
import spock.lang.Specification

class ValueConverterSpec extends Specification {
   static record Code(String value) {}

   static class CodeConverter extends ValueConverter<Code, String> {
      CodeConverter(Closure write, Closure read) {
         super(write, read)
      }
   }

   def "a single column converter round trips values and bypasses both functions on null"() {
      given:
      def calls = []
      def converter = new CodeConverter({ calls.add('write'); it.value() }, { calls.add('read'); new Code(it) })

      expect:
      converter.convertToEntityAttribute(null) == null
      converter.convertToDatabaseColumn(null) == null
      calls.empty
      converter.convertToEntityAttribute(converter.convertToDatabaseColumn(new Code('001'))) == new Code('001')
      calls == ['write','read']
   }

   def "invalid stored data retains the original domain error"() {
      given:
      def reason = new IllegalArgumentException('Malformed code')
      def converter = new CodeConverter({ it.value() }, { throw reason })

      when:
      converter.convertToEntityAttribute('000')

      then:
      def error = thrown(IllegalArgumentException)
      error.is(reason)
   }

   def "a broken converter cannot silently turn a concrete value into null"() {
      given:
      def converter = new CodeConverter({ null }, { null })

      when:
      converter.convertToDatabaseColumn(new Code('001'))

      then:
      thrown(NullPointerException)

      when:
      converter.convertToEntityAttribute('001')

      then:
      thrown(NullPointerException)
   }
}

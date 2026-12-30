package com.filipmikolajzeglen.values

import java.util.stream.Stream

import spock.lang.Specification

class ValuesSpec extends Specification {
   def "omission, null and a supplied value remain distinct after Java serialization"() {
      given:
      def values = [Input.omitted(), Input.of(null), Input.of(false), Choice.useDefault(), Choice.of(null), Choice.of(false)]
      def data = new ByteArrayOutputStream()
      data.withObjectOutputStream { it.writeObject(values) }

      expect:
      values.toSet().size() == 6
      new ByteArrayInputStream(data.toByteArray()).withObjectInputStream { it.readObject() } == values
      !Input.omittedIfNull(null).isSupplied()
      !Choice.useDefaultIfNull(null).isExplicit()
      Input.of(null).isSupplied()
      Choice.of(null).isExplicit()
      Input.of(null).or('fallback') == null
      Choice.of(null).orDefault('fallback') == null
      Input.omitted().or('fallback') == 'fallback'
      Choice.useDefault().orDefault('fallback') == 'fallback'
   }

   def "input skips only omitted arguments and choice invokes exactly the selected action"() {
      given:
      def calls = []
      def push = { calls << it }

      when:
      Input.omitted().ifSupplied(push)
      Input.of(null).ifSupplied(push)
      Choice.of(false).perform(push, { assert false })
      Choice.useDefault().perform(push, { calls << 'default' })
      Choice.useDefault().pushInto(push, null)
      Choice.of(null).pushIntoSupplied(push, { assert false })
      Choice.useDefault().pushIntoSupplied(push, { 'generated' })

      then:
      calls == [null, false, 'default', null, null, 'generated']
   }

   def "map keeps explicit null, flatMap can drop a value and neither maps absence"() {
      expect:
      Input.of('A').map { null } == Input.of(null)
      Input.of(null).map { it == null } == Input.of(true)
      Input.omitted().map { assert false } == Input.omitted()
      Input.of('A').flatMap { Input.omitted() } == Input.omitted()
      Choice.of('A').map { null } == Choice.of(null)
      Choice.of(null).map { it == null } == Choice.of(true)
      Choice.useDefault().flatMap { assert false } == Choice.useDefault()
      Choice.of('X').flatMap { Choice.useDefault() } == Choice.useDefault()
      Choice.of(null).stream().toList() == [null]
      Input.omitted().stream().count() == 0
   }

   def "accessors distinguish omission from invalid null - #action"() {
      when:
      action()

      then:
      thrown(error)

      where:
      error                  | action
      NoSuchElementException | { Input.omitted().get() }
      NullPointerException   | { Input.of(null).getNotNull() }
      NullPointerException   | { Choice.of(null).orDefaultNotNull('X') }
      NullPointerException   | { Choice.useDefault().orDefaultGetNotNull { null } }
      NullPointerException   | { Input.of(1).flatMap { null } }
      NullPointerException   | { Choice.of(1).flatMap { null } }
   }

   def "collectors preserve cardinality including null and reject more than one element"() {
      expect:
      Input.fromOnlyElement([]) == Input.omitted()
      Choice.fromOnlyElement([]) == Choice.useDefault()
      [null].stream().collect(Input.toInput()) == Input.of(null)
      [null].stream().collect(Choice.toChoice()) == Choice.of(null)
      Optional.of('A').stream().collect(Choice.toChoice()) == Choice.of('A')

      when:
      Stream.of(1, 2).parallel().collect(Input.toInput())

      then:
      thrown(IllegalArgumentException)

      when:
      Choice.fromOnlyElement([null, 'A'])

      then:
      thrown(IllegalArgumentException)
   }

   def "the command resolves a choice before the query interprets the input"() {
      expect:
      argument.orDefault(Input.of(true)) == expected

      where:
      argument                   | expected
      Choice.useDefault()        | Input.of(true)
      Choice.of(Input.omitted()) | Input.omitted()
      Choice.of(Input.of(true))  | Input.of(true)
      Choice.of(Input.of(false)) | Input.of(false)
   }

   def "supplied and explicit reflect caller intent even for null and false"() {
      given:
      def calls = []

      when:
      argument.ifSupplied { calls.add(it) }

      then:
      argument.isSupplied() == supplied
      decision.isExplicit() == supplied
      calls == expected
      argument.or(true) == decision.orDefault(true)

      where:
      argument                   | decision                       | supplied | expected
      Input.omitted()            | Choice.useDefault()            | false    | []
      Input.omittedIfNull(null)  | Choice.useDefaultIfNull(null)  | false    | []
      Input.of(null)             | Choice.of(null)                | true     | [null]
      Input.omittedIfNull(false) | Choice.useDefaultIfNull(false) | true     | [false]
   }
}

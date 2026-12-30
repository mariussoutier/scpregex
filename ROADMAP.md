# Roadmap

Ideas for later, and decisions against a feature with their reasons. Finished work is listed in the [changelog](CHANGELOG.md).

## Ideas

- **Lazy matching**: A variant of `findAllIn` that returns an `Iterator`, for large texts or if only the first matches are needed.
- **Patterns that carry their type**: `number.captureAs[Int] + "," + number.captureAs[Int]` would be a `Pregex[(Int, Int)]`, so the compiler could check the groups. With `as`, a wrong number of groups is only found at runtime. This is natural with the tuples of Scala 3 but awkward in Scala 2.13, and changes the whole API. Consider it when support for 2.13 is dropped.
- **A better solution for `String + Pregex`**: `":" + pattern` is always a plain `String`. Usually this doesn't compile, because only string literals are converted to a `Pregex`, but methods that accept a `String` treat the result as literal text. See [Avoid `String + Pregex`](README.md#dsl-tip-avoid-string--pregex). Not tried yet:
  - A macro that rewrites `":" + pattern`. It needs separate implementations for Scala 2.13 and 3.
  - A better error message with `inline` and `compiletime.error`, which only works in Scala 3.
  - Accepting only literals in the methods with a `String` parameter.
- **Searching with boundaries in `Essentials`**: Patterns match either the whole text or, with `isExtensible = true`, any part of it, so `IPv4` finds `192.168.1.25` in `192.168.1.256`. `WordBoundary` isn't enough, because `1.1.1.1.1` still contains `1.1.1.1`. Each format needs its own boundaries. Open question: a new parameter or a separate method.
- **Named captures**: Return the captured groups by name. Currently, `findCapturesIn` and `as` only use the order of the groups, and names need `toRegex`.
- **Integer ranges**: A pattern for the numbers from 1 to 65535, for example. It could replace the handwritten patterns for ports and the parts of an IP address in `Essentials`.
- **Unicode scripts as character classes**: `Pregex.raw("\\p{IsGreek}")` is not a `CharacterClass`, so it can't be negated, and `(Pregex.raw("\\p{IsGreek}") | AnyDigit).oneOrMore` overflows the stack on long text. One class for Java's `UnicodeScript` would cover all scripts.
- **Match positions**: Return the start and end of each match, for example to highlight it. Currently, this needs `toRegex`.
- **Shorter regex output**: Escape single characters instead of quoting all literals with `\Q...\E`, and leave out groups that aren't needed. The regex would be easier to read, and would work in engines without `\Q...\E`, such as JavaScript.

## Decided against

- **Regex literals checked by the compiler (`rx"..."`)**: They would only help `Pregex.raw`, and need separate macros for Scala 2.13 and 3.
- **Automatic decoders for case classes**: They need Shapeless in Scala 2.13 and `Mirror` in Scala 3. `MatchDecoder[(Int, Int)].map { case (x, y) => Point(x, y) }` is enough.
- **Modules for Cats, Scalaz, refined or Enumeratum**: More dependencies and maintenance for little gain.
- **Converting groups to a collection**: A repeated group only keeps its last match, so the result would be misleading.
- **Unlimited quantifiers in lookbehinds**: Java needs a maximum length. Replacing `oneOrMore` with a high limit needs code for every combinator and hides the limit, although `atLeastAtMost` shows it in the pattern. Rejecting unlimited quantifiers would also reject the ones that work, such as `precededBy(AnyDigit.oneOrMore)`.

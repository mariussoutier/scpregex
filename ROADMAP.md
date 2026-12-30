# Roadmap

Ideas for later, and decisions against a feature with their reasons. Finished work is listed in the [changelog](CHANGELOG.md).

## Ideas

- **Lazy matching**: A variant of `findAllIn` that returns an `Iterator`, for large texts or if only the first matches are needed.
- **Patterns that carry their type**: `number.captureAs[Int] + "," + number.captureAs[Int]` would be a `Pregex[(Int, Int)]`, so the compiler could check the groups. With `as`, a wrong number of groups is only found at runtime. This is natural with the tuples of Scala 3 but awkward in Scala 2.13, and changes the whole API. Consider it when support for 2.13 is dropped.
- **A better solution for `String + Pregex`**: `":" + pattern` is always a plain `String`. Usually this doesn't compile, because only string literals are converted to a `Pregex`, but methods that accept a `String` treat the result as literal text. See [Avoid `String + Pregex`](README.md#dsl-tip-avoid-string--pregex). Not tried yet:
  - A macro that rewrites `":" + pattern`. It needs separate implementations for Scala 2.13 and 3.
  - A better error message with `inline` and `compiletime.error`, which only works in Scala 3.
  - Accepting only literals in the methods with a `String` parameter.

## Decided against

- **Regex literals checked by the compiler (`rx"..."`)**: They would only help `Pregex.raw`, and need separate macros for Scala 2.13 and 3.
- **Automatic decoders for case classes**: They need Shapeless in Scala 2.13 and `Mirror` in Scala 3. `MatchDecoder[(Int, Int)].map { case (x, y) => Point(x, y) }` is enough.
- **Modules for Cats, Scalaz, refined or Enumeratum**: More dependencies and maintenance for little gain.
- **Converting groups to a collection**: A repeated group only keeps its last match, so the result would be misleading.
- **Unlimited quantifiers in lookbehinds**: Java needs a maximum length. Replacing `oneOrMore` with a high limit needs code for every combinator and hides the limit, although `atLeastAtMost` shows it in the pattern. Rejecting unlimited quantifiers would also reject the ones that work, such as `precededBy(AnyDigit.oneOrMore)`.

package com.mariussoutier.scpregex.core

/**
 * Defines what patterns are supposed to match, without using regular expressions.
 *
 * It is slow but simple: for a pattern and a start position, it returns every position where a match can end.
 * Property tests compare it with the regex that the library generates.
 */
object ReferenceMatcher {

  def matches(pattern: Pregex, text: String): Boolean =
    ends(pattern, text, 0, ignoreCase = false).contains(text.length)

  private def ends(pattern: Pregex, text: String, start: Int, ignoreCase: Boolean): Set[Int] = {
    def endsOf(p: Pregex, from: Int): Set[Int] = ends(p, text, from, ignoreCase)

    def repeat(p: Pregex, min: Int, max: Option[Int]): Set[Int] = {
      def step(positions: Set[Int]): Set[Int] = positions.flatMap(endsOf(p, _))

      @annotation.tailrec
      def upTo(reached: Set[Int], remaining: Option[Int]): Set[Int] = {
        val next = reached ++ step(reached)
        if (remaining.contains(0) || next == reached) reached
        else upTo(next, remaining.map(_ - 1))
      }

      val required = (1 to min).foldLeft(Set(start))((positions, _) => step(positions))
      upTo(required, max.map(_ - min))
    }

    def precededBy(assertion: Pregex): Boolean =
      (0 to start).exists(from => ends(assertion, text, from, ignoreCase).contains(start))

    def startIf(condition: Boolean): Set[Int] = if (condition) Set(start) else Set.empty

    pattern match {
      case Literal(value) =>
        if (text.regionMatches(ignoreCase, start, value, 0, value.length)) Set(start + value.length) else Set.empty
      case Any =>
        if (text.lift(start).exists(_ != '\n')) Set(start + 1) else Set.empty
      case c: CharacterClass =>
        if (text.lift(start).exists(contains(c, _, ignoreCase))) Set(start + 1) else Set.empty

      case Concatenate(left, right) => endsOf(left, start).flatMap(endsOf(right, _))
      case Choice(patterns @ _*) => patterns.flatMap(endsOf(_, start)).toSet

      case Optional(p) => repeat(p, 0, Some(1))
      case ZeroOrMore(p) => repeat(p, 0, None)
      case OneOrMore(p) => repeat(p, 1, None)
      case Exactly(p, n) => repeat(p, n, Some(n))
      case AtLeast(p, n) => repeat(p, n, None)
      case AtMost(p, n) => repeat(p, 0, Some(n))
      case AtLeastAtMost(p, n, m) => repeat(p, n, Some(m))
      // Changes which match is found first, but not whether the whole text can match
      case NonGreedy(p) => endsOf(p, start)

      case FollowedBy(p, assertion) => endsOf(p, start).filter(endsOf(assertion, _).nonEmpty)
      case NotFollowedBy(p, assertion) => endsOf(p, start).filter(endsOf(assertion, _).isEmpty)
      case PrecededBy(p, assertion) => startIf(precededBy(assertion)).flatMap(endsOf(p, _))
      case NotPrecededBy(p, assertion) => startIf(!precededBy(assertion)).flatMap(endsOf(p, _))

      case Group(p) => endsOf(p, start)
      case Capture(p) => endsOf(p, start)
      case InlineFlag(p, "i") => ends(p, text, start, ignoreCase = true)

      case other => throw new IllegalArgumentException(s"Not supported by the reference matcher: $other")
    }
  }

  private def contains(characterClass: CharacterClass, char: Char, ignoreCase: Boolean): Boolean = {
    val variants = if (ignoreCase) Set(char.toLower, char.toUpper) else Set(char)
    def in(chars: Seq[Char]): Boolean = variants.exists(chars.contains(_))

    val lower = 'a' to 'z'
    val upper = 'A' to 'Z'
    val digits = '0' to '9'
    val whitespace = " \t\n\u000B\f\r".toSeq

    characterClass match {
      case AnyDigit => in(digits)
      case AnyWordChar => in(lower ++ upper ++ digits :+ '_')
      case AnyLetter => in(lower ++ upper)
      case AnyLowercaseLetter => in(lower)
      case AnyUppercaseLetter => in(upper)
      case AnyWhitespace => in(whitespace)
      case AnyFrom(chars) => in(chars.toSeq)
      case AnyButDigit | AnyButWordChar | AnyButLetter | AnyButLowercaseLetter | AnyButUppercaseLetter |
          AnyButWhitespace | AnyButFrom(_) =>
        !contains(characterClass.negate, char, ignoreCase)
    }
  }
}

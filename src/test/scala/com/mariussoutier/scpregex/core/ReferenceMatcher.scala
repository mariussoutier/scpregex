package com.mariussoutier.scpregex.core

/**
 * Defines what patterns are supposed to match, without using regular expressions.
 *
 * It is slow but simple: for a pattern and a start position, it returns every position where a match can end.
 * Property tests compare it with the regex that the library generates.
 *
 * Flags are the letters used in a regex, such as `i`. The Unicode rules only cover the characters in
 * [[PregexGenerators]].
 */
object ReferenceMatcher {

  def matches(pattern: Pregex, text: String): Boolean =
    ends(pattern, text, 0, Set.empty).contains(text.length)

  /** Whether the pattern matches any part of the text. */
  def finds(pattern: Pregex, text: String): Boolean =
    0.to(text.length).exists(ends(pattern, text, _, Set.empty).nonEmpty)

  private def ends(pattern: Pregex, text: String, start: Int, flags: Set[Char]): Set[Int] = {
    def endsOf(p: Pregex, from: Int): Set[Int] = ends(p, text, from, flags)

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
      0.to(start).exists(ends(assertion, text, _, flags).contains(start))

    def startIf(condition: Boolean): Set[Int] = if (condition) Set(start) else Set.empty

    pattern match {
      case Literal(value) =>
        val candidate = text.slice(start, start + value.length)
        val isSame = candidate.length == value.length &&
          candidate.zip(value).forall { case (a, b) => variants(a, flags).contains(b) }
        if (isSame) Set(start + value.length) else Set.empty
      case Any =>
        if (text.lift(start).exists(c => flags('s') || !isLineBreak(c, flags))) Set(start + 1) else Set.empty
      case c: CharacterClass =>
        if (text.lift(start).exists(contains(c, _, flags))) Set(start + 1) else Set.empty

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
      case InlineFlag(p, added) =>
        val implied = if (added.contains('U')) Set('u') else Set.empty
        ends(p, text, start, flags ++ added ++ implied)

      case MatchStart => startIf(isLineStart(text, start, flags))
      case MatchEnd => startIf(isLineEnd(text, start, flags))
      case InputStart => startIf(start == 0)
      case InputEnd => startIf(start == text.length)
      case InputEndBeforeNewline => startIf(isEndBeforeNewline(text, start, flags))
      case WordBoundary => startIf(isWordBoundary(text, start, flags))
      case NonWordBoundary => startIf(!isWordBoundary(text, start, flags))

      case other => throw new IllegalArgumentException(s"Not supported by the reference matcher: $other")
    }
  }

  /**
   * `^`: the start of the text, with `m` the start of each line, but not the end of the text.
   *
   * Java applies the last rule to an empty text as well, so `(?m:^)` doesn't match it, while `^` does.
   */
  private def isLineStart(text: String, index: Int, flags: Set[Char]): Boolean =
    if (flags('m')) index < text.length && (index == 0 || isAfterLineBreak(text, index, flags))
    else index == 0

  /** `$`: the end of the text or before a final line break, with `m` before every line break. */
  private def isLineEnd(text: String, index: Int, flags: Set[Char]): Boolean =
    if (flags('m')) index == text.length || isBeforeLineBreak(text, index, flags)
    else isEndBeforeNewline(text, index, flags)

  /** `\Z`: the end of the text or before a final line break. */
  private def isEndBeforeNewline(text: String, index: Int, flags: Set[Char]): Boolean = {
    val rest = text.drop(index)
    rest.isEmpty || (isBeforeLineBreak(text, index, flags) && (rest.length == 1 || (rest == "\r\n" && !flags('d'))))
  }

  private def isAfterLineBreak(text: String, index: Int, flags: Set[Char]): Boolean =
    text.lift(index - 1).exists(isLineBreak(_, flags)) && !isInsideLineBreak(text, index, flags)

  private def isBeforeLineBreak(text: String, index: Int, flags: Set[Char]): Boolean =
    text.lift(index).exists(isLineBreak(_, flags)) && !isInsideLineBreak(text, index, flags)

  /** `\r\n` is a single line break, unless only `\n` counts as one. */
  private def isInsideLineBreak(text: String, index: Int, flags: Set[Char]): Boolean =
    !flags('d') && text.slice(index - 1, index + 1) == "\r\n"

  private def isLineBreak(char: Char, flags: Set[Char]): Boolean =
    if (flags('d')) char == '\n' else "\n\r\u0085\u2028\u2029".contains(char)

  /** `\b`. Since Java 19, only ASCII characters are word characters by default. */
  private def isWordBoundary(text: String, index: Int, flags: Set[Char]): Boolean = {
    def isWord(i: Int): Boolean = text.lift(i).exists(contains(AnyWordChar, _, flags))
    isWord(index - 1) != isWord(index)
  }

  /** All characters that count as the same one: only ASCII letters ignore the case, unless `u` is set. */
  private def variants(char: Char, flags: Set[Char]): Set[Char] =
    if (flags('i') && (flags('u') || char < 128)) Set(char, char.toLower, char.toUpper) else Set(char)

  private def contains(characterClass: CharacterClass, char: Char, flags: Set[Char]): Boolean = {
    def in(chars: Seq[Char]): Boolean = variants(char, flags).exists(chars.contains(_))

    val unicode = flags('U')
    val lower = 'a' to 'z'
    val upper = 'A' to 'Z'
    val digits = '0' to '9'
    val whitespace = " \t\n\u000B\f\r".toSeq

    characterClass match {
      case AnyDigit => if (unicode) char.isDigit else in(digits)
      case AnyWordChar => if (unicode) char.isLetterOrDigit || char == '_' else in(lower ++ upper ++ digits :+ '_')
      case AnyLetter => in(lower ++ upper)
      case AnyLowercaseLetter => in(lower)
      case AnyUppercaseLetter => in(upper)
      case AnyWhitespace => in(if (unicode) whitespace ++ "\u0085\u00A0\u2028\u2029" else whitespace)
      case AnyFrom(chars) => in(chars.toSeq)
      case AnyButDigit | AnyButWordChar | AnyButLetter | AnyButLowercaseLetter | AnyButUppercaseLetter |
          AnyButWhitespace | AnyButFrom(_) =>
        !contains(characterClass.negate, char, flags)
    }
  }
}

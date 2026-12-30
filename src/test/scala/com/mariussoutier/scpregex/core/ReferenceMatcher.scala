package com.mariussoutier.scpregex.core

/**
 * Defines what patterns are supposed to match, without using regular expressions.
 *
 * It is slow but simple: for a pattern and a start position, it lists all possible matches in the order in which a
 * regex engine tries them. The first one that fits is the result. Property tests compare it with the regex that the
 * library generates.
 *
 * Flags are the letters used in a regex, such as `i`. The Unicode rules only cover the characters in
 * [[PregexGenerators]].
 */
object ReferenceMatcher {

  /** The matched text, and the text of each captured group, or `None` if the group didn't take part in the match. */
  case class Match(text: String, captures: List[Option[String]])

  /** The position after a match, and the text that each group has captured so far. */
  private case class State(end: Int, captures: Map[Int, String])

  /** The values that stay the same within a part of the pattern. Groups are numbered from `firstGroup`. */
  private case class Context(text: String, flags: Set[Char], names: Map[String, Int], firstGroup: Int) {
    def skipGroupsOf(pattern: Pregex): Context = copy(firstGroup = firstGroup + groupNames(pattern).size)
  }

  def matches(pattern: Pregex, text: String): Boolean = matchWhole(pattern, text).isDefined

  /** The match that covers the whole text. */
  def matchWhole(pattern: Pregex, text: String): Option[Match] =
    results(pattern, text, 0).find(_.end == text.length).map(toMatch(pattern, text, 0, _))

  /** All matches within the text, from left to right and without overlaps. */
  def findAll(pattern: Pregex, text: String): List[Match] =
    List.unfold(0) { searchFrom =>
      searchFrom.to(text.length).to(LazyList)
        .flatMap(start => results(pattern, text, start).headOption.map(start -> _))
        .headOption
        .map { case (start, state) =>
          val next = if (state.end == start) start + 1 else state.end
          toMatch(pattern, text, start, state) -> next
        }
    }

  private def results(pattern: Pregex, text: String, start: Int): LazyList[State] = {
    val names = groupNames(pattern).zipWithIndex.collect { case (Some(name), i) => name -> (i + 1) }.toMap
    run(pattern, State(start, Map.empty), Context(text, Set.empty, names, firstGroup = 1))
  }

  private def toMatch(pattern: Pregex, text: String, start: Int, state: State): Match =
    Match(text.slice(start, state.end), groupNames(pattern).indices.map(i => state.captures.get(i + 1)).toList)

  /** The names of all capturing groups in the order of their numbers, `None` for a group without a name. */
  private def groupNames(pattern: Pregex): Seq[Option[String]] = pattern match {
    case Capture(p) => None +: groupNames(p)
    case NamedCapture(p, name) => Some(name) +: groupNames(p)
    // The regex starts with the assertion
    case PrecededBy(p, assertion) => groupNames(assertion) ++ groupNames(p)
    case NotPrecededBy(p, assertion) => groupNames(assertion) ++ groupNames(p)
    case Choice(patterns @ _*) => patterns.flatMap(groupNames)
    case product: Product => product.productIterator.collect { case child: Pregex => child }.flatMap(groupNames).toSeq
    case _ => Seq.empty
  }

  /** What is repeated, how often at least, and how often at most. */
  private def repetitions(quantifier: Quantifier): (Pregex, Int, Option[Int]) = quantifier match {
    case Optional(p) => (p, 0, Some(1))
    case ZeroOrMore(p) => (p, 0, None)
    case OneOrMore(p) => (p, 1, None)
    case Exactly(p, n) => (p, n, Some(n))
    case AtLeast(p, n) => (p, n, None)
    case AtMost(p, n) => (p, 0, Some(n))
    case AtLeastAtMost(p, n, m) => (p, n, Some(m))
  }

  /** All ways to continue after `state`, the preferred one first. */
  private def run(pattern: Pregex, state: State, context: Context): LazyList[State] = {
    import context.{flags, text}
    val start = state.end

    def continueIf(condition: Boolean): LazyList[State] = if (condition) LazyList(state) else LazyList.empty

    def exactText(expected: String): LazyList[State] = {
      val candidate = text.slice(start, start + expected.length)
      val isSame = candidate.length == expected.length &&
        candidate.zip(expected).forall { case (a, b) => variants(a, flags).contains(b) }
      if (isSame) LazyList(state.copy(end = start + expected.length)) else LazyList.empty
    }

    def singleChar(condition: Char => Boolean): LazyList[State] =
      if (text.lift(start).exists(condition)) LazyList(state.copy(end = start + 1)) else LazyList.empty

    def captured(p: Pregex): LazyList[State] =
      run(p, state, context.copy(firstGroup = context.firstGroup + 1))
        .map(s => s.copy(captures = s.captures.updated(context.firstGroup, text.slice(start, s.end))))

    def backreference(index: Int): LazyList[State] = state.captures.get(index).fold(LazyList.empty[State])(exactText)

    /** Continues at the same position, but keeps what the assertion has captured. */
    def lookAhead(assertion: Pregex, from: State, assertionContext: Context): Option[State] =
      run(assertion, from, assertionContext).headOption.map(_.copy(end = from.end))

    /** Java tries the shortest text first. */
    def lookBehind(assertion: Pregex): Option[State] =
      start.to(0, -1).to(LazyList).flatMap(i => run(assertion, state.copy(end = i), context)).find(_.end == start)

    def repeated(
        quantifier: Quantifier,
        isGreedy: Boolean = true,
        isPossessive: Boolean = false
    ): LazyList[State] = {
      val (p, min, max) = repetitions(quantifier)

      def once(from: State): LazyList[State] = {
        val all = run(p, from, context)
        // Java never goes back into a single repetition, so `(?:a+){2}+` doesn't match `aaa`, although it does in Perl
        if (isPossessive) all.take(1) else all
      }

      def loop(current: State, count: Int): LazyList[State] = {
        def again: LazyList[State] =
          if (max.contains(count)) LazyList.empty
          else once(current).flatMap { next =>
            // Java skips the remaining repetitions after an empty one, even if there were too few
            if (next.end == current.end) LazyList(next) else loop(next, count + 1)
          }

        if (count < min) again
        else if (isGreedy) again #::: LazyList(current)
        else current #:: again
      }

      loop(state, 0)
    }

    val all = pattern match {
      case Literal(value) => exactText(value)
      case Any => singleChar(c => flags('s') || !isLineBreak(c, flags))
      case c: CharacterClass => singleChar(contains(c, _, flags))

      case Concatenate(left, right) =>
        run(left, state, context).flatMap(run(right, _, context.skipGroupsOf(left)))
      case Choice(patterns @ _*) =>
        val contexts = patterns.scanLeft(context)((c, p) => c.skipGroupsOf(p))
        patterns.zip(contexts).to(LazyList).flatMap { case (p, c) => run(p, state, c) }

      case q: Quantifier => repeated(q)
      case NonGreedy(q) => repeated(q, isGreedy = false)
      case Possessive(q) => repeated(q, isPossessive = true).take(1)
      case AtomicGroup(p) => run(p, state, context).take(1)

      case FollowedBy(p, assertion) =>
        run(p, state, context).flatMap(lookAhead(assertion, _, context.skipGroupsOf(p)))
      case NotFollowedBy(p, assertion) =>
        run(p, state, context).filter(lookAhead(assertion, _, context.skipGroupsOf(p)).isEmpty)
      case PrecededBy(p, assertion) =>
        lookBehind(assertion).to(LazyList).flatMap(run(p, _, context.skipGroupsOf(assertion)))
      case NotPrecededBy(p, assertion) =>
        if (lookBehind(assertion).isEmpty) run(p, state, context.skipGroupsOf(assertion)) else LazyList.empty

      case Group(p) => run(p, state, context)
      case Capture(p) => captured(p)
      case NamedCapture(p, _) => captured(p)
      case Backreference(index) => backreference(index)
      case NamedBackreference(name) => backreference(context.names(name))
      case InlineFlag(p, added) =>
        val implied = if (added.contains('U')) Set('u') else Set.empty
        run(p, state, context.copy(flags = flags ++ added ++ implied))

      case MatchStart => continueIf(isLineStart(text, start, flags))
      case MatchEnd => continueIf(isLineEnd(text, start, flags))
      case InputStart => continueIf(start == 0)
      case InputEnd => continueIf(start == text.length)
      case InputEndBeforeNewline => continueIf(isEndBeforeNewline(text, start, flags))
      case WordBoundary => continueIf(isWordBoundary(text, start, flags))
      case NonWordBoundary => continueIf(!isWordBoundary(text, start, flags))

      case other => throw new IllegalArgumentException(s"Not supported by the reference matcher: $other")
    }
    all.distinct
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

  /** Whether `\b` only treats ASCII characters as word characters by default, unlike before Java 19. */
  val hasAsciiWordBoundary: Boolean = Runtime.version().feature() >= 19

  /** `\b`. Before Java 19, it always used the Unicode rules, although `\w` didn't. */
  private def isWordBoundary(text: String, index: Int, flags: Set[Char]): Boolean = {
    val wordFlags = if (hasAsciiWordBoundary) flags else flags + 'U'
    def isWord(i: Int): Boolean = text.lift(i).exists(contains(AnyWordChar, _, wordFlags))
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
      case AnyLetter => if (unicode) char.isLetter else in(lower ++ upper)
      case AnyLowercaseLetter => if (unicode) variants(char, flags).exists(_.isLower) else in(lower)
      case AnyUppercaseLetter => if (unicode) variants(char, flags).exists(_.isUpper) else in(upper)
      case AnyWhitespace => in(if (unicode) whitespace ++ "\u0085\u00A0\u2028\u2029" else whitespace)
      case AnyFrom(chars) => in(chars.toSeq)
      case AnyBetween(first, last) => in(first to last)
      case Union(classes) => classes.exists(contains(_, char, flags))
      case Intersection(left, right) => contains(left, char, flags) && contains(right, char, flags)
      case AnyButDigit | AnyButWordChar | AnyButLetter | AnyButLowercaseLetter | AnyButUppercaseLetter |
          AnyButWhitespace | AnyButFrom(_) | AnyButBetween(_, _) | Negated(_) =>
        !contains(characterClass.negate, char, flags)
    }
  }
}

package com.mariussoutier.scpregex.core

import org.scalacheck.Gen

/** Random patterns, and texts that have a good chance to match them. */
object PregexGenerators {

  /** Few characters, so that patterns and texts often overlap, but including those that are special in a regex. */
  private val alphabet: Seq[Char] = "aAbB19_ \\^$.|?*+()[]{}-&#EQ".toSeq

  private val lineBreaks: Seq[Char] = "\n\r\u0085\u2028".toSeq

  /** A letter in both cases, a digit and a space, which only some flags treat like the ones in ASCII. */
  private val nonAscii: Seq[Char] = "\u00FC\u00DC\u0661\u00A0".toSeq

  val char: Gen[Char] = Gen.frequency(
    6 -> Gen.oneOf("aAbB1".toSeq),
    2 -> Gen.oneOf(alphabet),
    1 -> Gen.oneOf(lineBreaks),
    1 -> Gen.oneOf(nonAscii)
  )

  def text(maxLength: Int): Gen[String] =
    Gen.choose(0, maxLength).flatMap(Gen.listOfN(_, char)).map(_.mkString)

  /** Strings that have a meaning in a regex or in its quoting. */
  private val trickyText: Gen[String] =
    Gen.oneOf("\\E", "\\Q", "\\Qa\\E", "&&", "a&&b", "a-b", "^a", "]", "[a]", "(?i)", "a|b", "\\d", "#a", "$1")

  /** Any Unicode text, mixed with special characters. */
  val anyText: Gen[String] = {
    val codePoint = Gen.frequency(
      2 -> Gen.choose(0, 0xD7FF),
      1 -> Gen.choose(0xE000, Character.MAX_CODE_POINT)
    ).map(c => new String(Character.toChars(c)))
    Gen.listOf(Gen.frequency(3 -> char.map(_.toString), 1 -> trickyText, 2 -> codePoint)).map(_.mkString)
  }

  val literal: Gen[Pregex] = Gen.frequency(4 -> text(3), 1 -> trickyText).map(Pregex(_))

  val characterClass: Gen[CharacterClass] = Gen.oneOf(
    Gen.oneOf[CharacterClass](AnyDigit, AnyWordChar, AnyLetter, AnyLowercaseLetter, AnyUppercaseLetter, AnyWhitespace),
    Gen.oneOf(text(3), trickyText).map(AnyFrom(_))
  ).flatMap(c => Gen.oneOf(c, c.negate))

  private val anchor: Gen[Pregex] =
    Gen.oneOf(MatchStart, MatchEnd, InputStart, InputEnd, InputEndBeforeNewline, WordBoundary, NonWordBoundary)

  private val leaf: Gen[Pregex] =
    Gen.frequency(4 -> literal, 3 -> characterClass, 1 -> Gen.const(Any), 2 -> anchor)

  /** A line break between two anchors, which would rarely come up by chance. */
  private val anchoredLineBreak: Gen[Pregex] = for {
    end <- Gen.oneOf(MatchEnd, InputEndBeforeNewline)
    lineBreak <- Gen.oneOf(lineBreaks.map(_.toString) :+ "\r\n")
    pattern <- Gen.oneOf(end + lineBreak, Pregex(lineBreak) + MatchStart, end + lineBreak + MatchStart)
  } yield pattern

  /** Java requires a maximum length for lookbehinds, so their assertions have no unlimited quantifiers. */
  private val lookbehind: Gen[Pregex] = Gen.oneOf(leaf, Gen.zip(leaf, leaf).map { case (a, b) => a | b })

  def pattern(depth: Int): Gen[Pregex] =
    if (depth <= 0) leaf
    else {
      val inner = Gen.lzy(pattern(depth - 1))
      val pair = Gen.zip(inner, inner)
      Gen.frequency(
        2 -> leaf,
        4 -> pair.map { case (a, b) => a + b },
        3 -> pair.map { case (a, b) => a | b },
        3 -> inner.flatMap(quantified),
        1 -> inner.flatMap(quantified).map(_.nonGreedy),
        1 -> pair.map { case (a, b) => a.followedBy(b) },
        1 -> pair.map { case (a, b) => a.notFollowedBy(b) },
        1 -> Gen.zip(inner, lookbehind).map { case (a, b) => a.precededBy(b) },
        1 -> Gen.zip(inner, lookbehind).map { case (a, b) => a.notPrecededBy(b) },
        1 -> anchoredLineBreak,
        3 -> inner.flatMap(flagged),
        1 -> inner.map(_.capture),
        1 -> inner.map(_.group)
      )
    }

  val pattern: Gen[Pregex] = Gen.choose(0, 3).flatMap(pattern(_))

  private def flagged(p: Pregex): Gen[Pregex] = Gen.oneOf(
    p.ignoreCase,
    p.multiline,
    p.dotall,
    p.unicodeCase,
    p.comments,
    p.unicodeCharClass,
    p.unixLines,
    p.ignoreCase.unicodeCase,
    p.multiline.unixLines,
    p.dotall.multiline
  )

  private def quantified(p: Pregex): Gen[Quantifier] = {
    val body = repeatable(p)
    for {
      n <- Gen.choose(0, 2)
      m <- Gen.choose(n, 3)
      quantifier <- Gen.oneOf(
        body.optional,
        body.oneOrMore,
        body.zeroOrMore,
        body.exactly(n),
        body.atLeast(n),
        body.atMost(m),
        body.atLeastAtMost(n, m)
      )
    } yield quantifier
  }

  /**
   * Makes sure that a pattern with an assertion can't match an empty text when it is repeated.
   *
   * Java skips the remaining repetitions after an empty one, so `(?:(?<!a)b??){2}` doesn't match `b`, although it
   * should. This is a limitation of `java.util.regex`, not of the generated regex: Perl finds the match.
   */
  private def repeatable(p: Pregex): Pregex = if (hasAssertion(p)) p + Any else p

  /** Whether the pattern contains anything that depends on the text around it. */
  private def hasAssertion(p: Pregex): Boolean = p match {
    case MatchStart | MatchEnd | InputStart | InputEnd | InputEndBeforeNewline | WordBoundary | NonWordBoundary => true
    case FollowedBy(_, _) | NotFollowedBy(_, _) | PrecededBy(_, _) | NotPrecededBy(_, _) => true
    case Choice(patterns @ _*) => patterns.exists(hasAssertion)
    case product: Product => product.productIterator.collect { case child: Pregex => child }.exists(hasAssertion)
    case _ => false
  }

  /** A text built by following the pattern. Usually matches, but not always, because assertions are ignored. */
  def textFor(pattern: Pregex): Gen[String] = pattern match {
    case Literal(value) => Gen.const(value)
    case c: CharacterClass =>
      val candidates = (alphabet ++ lineBreaks ++ nonAscii).filter(char => ReferenceMatcher.matches(c, char.toString))
      if (candidates.isEmpty) Gen.const("") else Gen.oneOf(candidates).map(_.toString)
    case Concatenate(a, b) => Gen.zip(textFor(a), textFor(b)).map { case (x, y) => x + y }
    case Choice(patterns @ _*) => Gen.oneOf(patterns).flatMap(textFor)
    case Optional(p) => repeated(p, 0, 1)
    case ZeroOrMore(p) => repeated(p, 0, 3)
    case OneOrMore(p) => repeated(p, 1, 3)
    case Exactly(p, n) => repeated(p, n, n)
    case AtLeast(p, n) => repeated(p, n, n + 1)
    case AtMost(p, n) => repeated(p, 0, n)
    case AtLeastAtMost(p, n, m) => repeated(p, n, m)
    case NonGreedy(p) => textFor(p)
    case FollowedBy(p, _) => textFor(p)
    case NotFollowedBy(p, _) => textFor(p)
    case PrecededBy(p, _) => textFor(p)
    case NotPrecededBy(p, _) => textFor(p)
    case InlineFlag(p, _) => textFor(p).flatMap(t => Gen.oneOf(t, t.toUpperCase, t.toLowerCase))
    case MatchStart | MatchEnd | InputStart | InputEnd | InputEndBeforeNewline | WordBoundary | NonWordBoundary =>
      Gen.const("")
    case Capture(p) => textFor(p)
    case Group(p) => textFor(p)
    case _ => char.map(_.toString)
  }

  private def repeated(p: Pregex, min: Int, max: Int): Gen[String] =
    Gen.choose(min, max).flatMap(Gen.listOfN(_, textFor(p))).map(_.mkString)

  /** A pattern with a text that matches, nearly matches or is unrelated. Texts are short to avoid backtracking. */
  val patternAndText: Gen[(Pregex, String)] = for {
    p <- pattern
    matching = textFor(p).map(_.take(12))
    t <- Gen.frequency(
      4 -> matching,
      2 -> Gen.zip(matching, char).map { case (t, c) => t + c },
      1 -> matching.map(_.drop(1)),
      1 -> text(6)
    )
  } yield (p, t)
}

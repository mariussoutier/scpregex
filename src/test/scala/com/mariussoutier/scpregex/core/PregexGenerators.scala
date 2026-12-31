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

  private val range: Gen[CharacterClass] =
    Gen.zip(char, char).map { case (a, b) => if (a <= b) AnyBetween(a, b) else AnyBetween(b, a) }

  private val simpleClass: Gen[CharacterClass] = Gen.oneOf(
    Gen.oneOf[CharacterClass](AnyDigit, AnyWordChar, AnyLetter, AnyLowercaseLetter, AnyUppercaseLetter, AnyWhitespace),
    Gen.oneOf(text(3), trickyText).map(AnyFrom(_)),
    range
  ).flatMap(c => Gen.oneOf(c, c.negate))

  private def characterClass(depth: Int): Gen[CharacterClass] =
    if (depth <= 0) simpleClass
    else {
      val inner = Gen.lzy(characterClass(depth - 1))
      val combined = Gen.zip(inner, inner).flatMap { case (a, b) => Gen.oneOf(a | b, a.and(b), a.except(b)) }
      Gen.frequency(2 -> simpleClass, 1 -> combined.flatMap(c => Gen.oneOf(c, c.negate)))
    }

  val characterClass: Gen[CharacterClass] = characterClass(2)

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

  /**
   * Assertions for a lookbehind.
   *
   * Java requires a maximum length for them, so they have no unlimited quantifiers. It also rejects most repetitions of
   * an alternation, so only single characters and literals are repeated.
   */
  val lookbehind: Gen[Pregex] = {
    val repeated = for {
      p <- Gen.oneOf(characterClass, Gen.oneOf("a", "ab", "1b").map(Pregex(_)), Gen.const(Any))
      n <- Gen.choose(0, 2)
      m <- Gen.choose(n, 3)
      quantifier <- Gen.oneOf(p.optional, p.exactly(n), p.atMost(m), p.atLeastAtMost(n, m))
    } yield quantifier
    val part = Gen.oneOf(leaf, repeated)
    val sequence = Gen.zip(part, part).map { case (a, b) => a + b }
    Gen.oneOf(part, sequence, Gen.zip(sequence, part).map { case (a, b) => a | b })
  }

  def pattern(depth: Int): Gen[Pregex] = pattern(depth, withCaptures = true)

  /**
   * Some parts of a pattern have no captures, because Java sometimes reports the wrong ones for them:
   *
   *  - Repetitions: `(?:([ab]),)*b,` captures `b` in `a,b,`, although Perl captures `a`. A capture that is repeated
   *    directly works, also with groups and flags around it, and so does a [[capturingChoice]].
   *  - Lookaheads, atomic groups and possessive quantifiers: Java keeps their captures when it gives up on a branch.
   */
  private def pattern(depth: Int, withCaptures: Boolean): Gen[Pregex] =
    if (depth <= 0) leaf
    else {
      val inner = Gen.lzy(pattern(depth - 1, withCaptures))
      val withoutCaptures = Gen.lzy(pattern(depth - 1, withCaptures = false))
      val pair = Gen.zip(inner, inner)
      val quantifier = withoutCaptures.flatMap(quantified)
      // Java reports no capture for `()*`, although it should be empty, so the group always contains a character
      val repeatableCapture = Gen.oneOf(characterClass, withoutCaptures.map(_ + Any)).map(_.capture)
        .flatMap(c => Gen.oneOf(c, c.group, c.atomic, c.ignoreCase, c.comments.group, Choice(c)))
      val capturingQuantifier =
        if (withCaptures) Gen.oneOf(capturingChoice, repeatableCapture).flatMap(quantified) else quantifier
      Gen.frequency(
        2 -> leaf,
        4 -> pair.map { case (a, b) => a + b },
        3 -> pair.map { case (a, b) => a | b },
        // Unlike `|`, this keeps nested choices
        1 -> pair.map { case (a, b) => Choice(a, b) },
        1 -> Gen.oneOf(Gen.const(Choice()), inner.map(Choice(_))),
        3 -> quantifier,
        1 -> capturingQuantifier,
        1 -> Gen.oneOf(quantifier, capturingQuantifier).map(_.nonGreedy),
        1 -> quantifier.map(_.possessive),
        1 -> withoutCaptures.map(_.atomic),
        1 -> Gen.zip(inner, withoutCaptures).map { case (a, b) => a.followedBy(b) },
        1 -> Gen.zip(inner, withoutCaptures).map { case (a, b) => a.notFollowedBy(b) },
        1 -> Gen.zip(inner, lookbehind).map { case (a, b) => a.precededBy(b) },
        1 -> Gen.zip(inner, lookbehind).map { case (a, b) => a.notPrecededBy(b) },
        1 -> anchoredLineBreak,
        3 -> inner.flatMap(flagged),
        2 -> (if (withCaptures) inner.map(_.capture) else inner),
        1 -> inner.map(_.group)
      )
    }

  /** Java handles the groups in a repeated alternation correctly. */
  private def capturingChoice: Gen[Pregex] =
    Gen.zip(literal, characterClass).map { case (a, b) => a.capture | b.capture }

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

  private def quantified(p: Pregex): Gen[Quantifier] =
    for {
      n <- Gen.choose(0, 2)
      m <- Gen.choose(n, 3)
      quantifier <- Gen.oneOf(
        p.optional,
        p.oneOrMore,
        p.zeroOrMore,
        p.exactly(n),
        p.atLeast(n),
        p.atMost(m),
        p.atLeastAtMost(n, m)
      )
    } yield quantifier

  /** A text built by following the pattern. Usually matches, but not always, because assertions are ignored. */
  def textFor(pattern: Pregex): Gen[String] = pattern match {
    case Literal(value) => Gen.const(value)
    case c: CharacterClass =>
      val candidates = (alphabet ++ lineBreaks ++ nonAscii).filter(char => ReferenceMatcher.matches(c, char.toString))
      if (candidates.isEmpty) Gen.const("") else Gen.oneOf(candidates).map(_.toString)
    case Concatenate(a, b) => Gen.zip(textFor(a), textFor(b)).map { case (x, y) => x + y }
    case Choice() => Gen.const("")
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
    case Possessive(p) => textFor(p)
    case AtomicGroup(p) => textFor(p)
    case Capture(p) => textFor(p)
    case NamedCapture(p, _) => textFor(p)
    case Group(p) => textFor(p)
    case _ => char.map(_.toString)
  }

  private def repeated(p: Pregex, min: Int, max: Int): Gen[String] =
    Gen.choose(min, max).flatMap(Gen.listOfN(_, textFor(p))).map(_.mkString)

  /**
   * A group, something in between, and a reference to the group, with a generator for texts that are likely to match.
   *
   * This is only used at the top, because the index of a group depends on everything before it, and a name can only be
   * used once.
   */
  private val patternWithBackreference: Gen[(Pregex, Gen[String])] = for {
    first <- pattern(1)
    second <- pattern(1)
    index <- Gen.choose(1, 2)
    simple <- leaf
    p <- Gen.oneOf(
      (first.capture + second).backref(1),
      (first.capture("name") + second).backref("name"),
      (second.capture + first.capture("name")).backref("name").backref(index),
      (first.capture + second).backref(1).ignoreCase,
      (first.capture | second).backref(1),
      ((simple.capture | Any.capture) + Any.optional).oneOrMore.backref(index)
    )
  } yield {
    val matching = for {
      x <- textFor(first)
      y <- textFor(second)
      t <- Gen.oneOf(x + y + x, x + x, y + x + x + y, y + x + x + x, x + y + x.toUpperCase)
    } yield t.take(8)
    p -> matching
  }

  /** A pattern with a text that matches, nearly matches or is unrelated. Texts are short to avoid backtracking. */
  val patternAndText: Gen[(Pregex, String)] = for {
    (p, fullText) <- Gen.frequency(4 -> pattern.map(p => p -> textFor(p)), 1 -> patternWithBackreference)
    matching = fullText.map(_.take(12))
    t <- Gen.frequency(
      4 -> matching,
      2 -> Gen.zip(matching, char).map { case (t, c) => t + c },
      1 -> matching.map(_.drop(1)),
      1 -> text(6)
    )
  } yield (p, t)
}

package com.mariussoutier.scpregex.core

import org.scalacheck.Gen
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.scalacheck.ScalaCheckDrivenPropertyChecks

import scala.util.Try

import PregexGenerators._

/** Rules that must hold for all patterns and texts. A failure prints the pattern and the text that break the rule. */
class PregexPropertySpec extends AnyFlatSpec with Matchers with ScalaCheckDrivenPropertyChecks {

  implicit override val generatorDrivenConfig: PropertyCheckConfiguration =
    PropertyCheckConfiguration(minSuccessful = 1000)

  private val smallPattern: Gen[Pregex] = pattern(1)

  /** All ways to split the text in two. */
  private def splits(text: String): Seq[(String, String)] = (0 to text.length).map(text.splitAt)

  "Any pattern" should "match the same texts as the reference matcher, with the same captures" in {
    forAll(patternAndText, minSuccessful(20000)) { case (p, t) =>
      withClue(s"regex: ${p.regex}\n") {
        val expected = ReferenceMatcher.matchWhole(p, t)
        p.matches(t) shouldBe expected.isDefined
        p.unapplySeq(t).map(_.map(Option(_))) shouldBe expected.map(_.captures)
      }
    }
  }

  it should "find the same matches as the reference matcher, with the same captures" in {
    forAll(patternAndText, minSuccessful(20000)) { case (p, t) =>
      withClue(s"regex: ${p.regex}\n") {
        val expected = ReferenceMatcher.findAll(p, t)
        p.findIn(t) shouldBe expected.headOption.map(_.text)
        p.findAllIn(t) shouldBe expected.map(_.text)
        p.findCapturesIn(t) shouldBe expected.map(_.captures)
      }
    }
  }

  "A lookbehind" should "match the same texts as the reference matcher, also with limited repetitions" in {
    val input = for {
      assertion <- lookbehind
      p <- Gen.oneOf(Any, AnyWordChar, Pregex("a"))
      pattern <- Gen.oneOf(p.precededBy(assertion), p.notPrecededBy(assertion))
      before <- Gen.oneOf(textFor(assertion), text(5))
      after <- text(2)
    } yield (pattern, before + after)
    forAll(input, minSuccessful(20000)) { case (p, t) =>
      withClue(s"regex: ${p.regex}\n") {
        p.findAllIn(t) shouldBe ReferenceMatcher.findAll(p, t).map(_.text)
      }
    }
  }

  "The generated texts" should "contain enough matches and mismatches to be meaningful" in {
    val results = Gen.listOfN(2000, patternAndText).sample.toList.flatten
      .map { case (p, t) => ReferenceMatcher.matches(p, t) }
    results.count(identity) should be > 400
    results.count(!_) should be > 400
  }

  "A literal" should "match exactly its own text" in {
    forAll(anyText, anyText) { (s, other) =>
      Pregex(s).matches(s) shouldBe true
      Pregex(s).matches(other) shouldBe s == other
    }
  }

  it should "be found inside other text" in {
    forAll(anyText, text(5), text(5)) { (s, before, after) =>
      Pregex(s).findIn(before + s + after) shouldBe Some(s)
    }
  }

  it should "keep its meaning in comments mode" in {
    forAll(text(5)) { s =>
      Pregex(s).comments.matches(s) shouldBe true
    }
  }

  "AnyFrom" should "match a character exactly if it is in the set" in {
    forAll(anyText, anyText) { (chars, others) =>
      val set = chars.codePoints.toArray.toSet
      (chars + others).codePoints.toArray.toList.distinct.foreach { codePoint =>
        val character = new String(Character.toChars(codePoint))
        withClue(s"character: U+${codePoint.toHexString}\n") {
          AnyFrom(chars).matches(character) shouldBe set.contains(codePoint)
          AnyButFrom(chars).matches(character) shouldBe !set.contains(codePoint)
          AnyFrom(chars).comments.matches(character) shouldBe set.contains(codePoint)
        }
      }
    }
  }

  "AnyBetween" should "match a character exactly if it is in the range" in {
    val anyChar = Gen.oneOf(char, Gen.choose(Char.MinValue, Char.MaxValue))
    forAll(anyChar, anyChar, anyChar) { (a, b, other) =>
      val (first, last) = if (a <= b) (a, b) else (b, a)
      Seq(a, b, other).foreach { c =>
        val isInRange = first <= c && c <= last
        withClue(s"character: U+${c.toInt.toHexString}\n") {
          AnyBetween(first, last).matches(c.toString) shouldBe isInRange
          AnyButBetween(first, last).matches(c.toString) shouldBe !isInRange
          AnyBetween(first, last).comments.matches(c.toString) shouldBe isInRange
        }
      }
    }
  }

  "Combined character classes" should "match the union, intersection, difference and complement" in {
    forAll(characterClass, characterClass, char.map(_.toString)) { (a, b, c) =>
      (a | b).matches(c) shouldBe (a.matches(c) || b.matches(c))
      a.and(b).matches(c) shouldBe (a.matches(c) && b.matches(c))
      a.except(b).matches(c) shouldBe (a.matches(c) && !b.matches(c))
      (a | b).negate.matches(c) shouldBe !(a | b).matches(c)
      a.and(b).negate.matches(c) shouldBe !a.and(b).matches(c)
    }
  }

  "a + b" should "match a text that can be split into a match of a and a match of b" in {
    // Without assertions, because those can look across the split
    val part = Gen.oneOf(literal, characterClass, Gen.zip(literal, literal).map { case (a, b) => a | b })
    val input = for {
      a <- part
      b <- part
      t <- Gen.oneOf(textFor(a + b), text(4))
    } yield (a, b, t)
    forAll(input) { case (a, b, t) =>
      (a + b).matches(t) shouldBe splits(t).exists { case (x, y) => a.matches(x) && b.matches(y) }
    }
  }

  "a | b" should "match exactly what a or b matches" in {
    val input = for {
      a <- smallPattern
      b <- smallPattern
      t <- Gen.oneOf(textFor(a), textFor(b), text(4))
    } yield (a, b, t)
    forAll(input) { case (a, b, t) =>
      (a | b).matches(t) shouldBe (a.matches(t) || b.matches(t))
    }
  }

  "ignoreCase" should "not affect patterns that are added before or after" in {
    val word = Gen.nonEmptyListOf(Gen.oneOf('a' to 'z')).map(_.mkString)
    forAll(word, word) { (a, b) =>
      val upperA = a.toUpperCase
      val upperB = b.toUpperCase
      (Pregex(a).ignoreCase + b).matches(upperA + b) shouldBe true
      (Pregex(a).ignoreCase + b).matches(upperA + upperB) shouldBe false
      (Pregex(a) + Pregex(b).ignoreCase).matches(a + upperB) shouldBe true
      (Pregex(a) + Pregex(b).ignoreCase).matches(upperA + upperB) shouldBe false
    }
  }

  "A backreference" should "be accepted exactly if the group exists" in {
    forAll(smallPattern, Gen.choose(1, 12)) { (p, index) =>
      val groupCount = p.toPattern.matcher("").groupCount()
      Try(p.backref(index).toPattern).isSuccess shouldBe index <= groupCount
    }
  }

  it should "only refer to an earlier group if the index has several digits" in {
    val input = for {
      before <- smallPattern
      after <- smallPattern
      count <- Gen.choose(7, 12)
      index <- Gen.choose(1, 14)
    } yield (before, after, count, index)
    forAll(input) { case (before, after, count, index) =>
      val start = before + Pregex.raw("(a)" * count)
      val groupsBefore = start.toPattern.matcher("").groupCount()
      val allGroups = groupsBefore + after.toPattern.matcher("").groupCount()
      Try((start + Backreference(index) + after).toPattern).isSuccess shouldBe
        index <= (if (index < 10) allGroups else groupsBefore)
    }
  }

  "split" should "keep all parts with a negative limit" in {
    val part = Gen.listOf(Gen.oneOf("ab1 ".toSeq)).map(_.mkString)
    forAll(Gen.nonEmptyListOf(part)) { parts =>
      Pregex(",").split(parts.mkString(","), -1) shouldBe parts
    }
  }

  "A raw pattern" should "behave like the pattern it was taken from" in {
    val input = for {
      a <- smallPattern
      b <- smallPattern
      t <- Gen.oneOf(textFor(a + b), text(4))
    } yield (a, b, t)
    forAll(input) { case (a, b, t) =>
      (Pregex.raw(a.regex) + Pregex.raw(b.regex)).matches(t) shouldBe (a + b).matches(t)
    }
  }

  "replace" should "insert any replacement literally" in {
    forAll(anyText.suchThat(_.nonEmpty), anyText) { (s, replacement) =>
      Pregex(s).replace(s, replacement) shouldBe replacement
    }
  }
}

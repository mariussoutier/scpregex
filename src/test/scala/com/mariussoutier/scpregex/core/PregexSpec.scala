package com.mariussoutier.scpregex.core

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import Pregex._

class PregexSpec extends AnyFlatSpec with Matchers {

  "Pregex" should "handle literals" in {
    val pre = Pregex("hello")
    pre.regex shouldBe "\\Qhello\\E"
    pre.getMatches("hello world hello") shouldBe List("hello", "hello")
  }

  it should "handle concatenation" in {
    val pre = Pregex("hello") + " " + Pregex("world")
    pre.getMatches("hello world") shouldBe List("hello world")
  }

  it should "handle choice" in {
    val pre = Pregex("apple") | "orange"
    pre.getMatches("apple banana orange") shouldBe List("apple", "orange")
    
    val explicit = Choice("apple", "orange")
    explicit.getMatches("apple banana orange") shouldBe List("apple", "orange")
  }

  it should "handle character classes" in {
    val digit = AnyDigit
    digit.regex shouldBe "\\d"
    digit.negate.regex shouldBe "\\D"

    val letter = AnyLetter
    letter.regex shouldBe "[a-zA-Z]"
    letter.negate.regex shouldBe "[^a-zA-Z]"

    val lowercase = AnyLowercaseLetter
    lowercase.regex shouldBe "[a-z]"
    lowercase.negate.regex shouldBe "[^a-z]"

    val uppercase = AnyUppercaseLetter
    uppercase.regex shouldBe "[A-Z]"
    uppercase.negate.regex shouldBe "[^A-Z]"

    val word = AnyWordChar
    word.regex shouldBe "\\w"
    word.negate.regex shouldBe "\\W"
    word.getMatches("a1_ !") shouldBe List("a", "1", "_")
    AnyButWordChar.getMatches("a1_ !") shouldBe List(" ", "!")

    val whitespace = AnyWhitespace
    whitespace.regex shouldBe "\\s"
    whitespace.negate.regex shouldBe "\\S"

    val from = AnyFrom("abc")
    from.regex shouldBe "[abc]"
    from.negate.regex shouldBe "[^abc]"

    val any = Any
    any.regex shouldBe "."

    val combined = AnyDigit + AnyLetter
    combined.getMatches("1a 2b c3") shouldBe List("1a", "2b")
  }

  it should "handle quantifiers" in {
    AnyDigit.optional.regex shouldBe "(?:\\d)?"
    AnyDigit.oneOrMore.regex shouldBe "(?:\\d)+"
    AnyDigit.zeroOrMore.regex shouldBe "(?:\\d)*"
    AnyDigit.exactly(3).regex shouldBe "(?:\\d){3}"
    AnyDigit.atLeast(2).regex shouldBe "(?:\\d){2,}"
    AnyDigit.atMost(4).regex shouldBe "(?:\\d){0,4}"
    AnyDigit.atLeastAtMost(2, 5).regex shouldBe "(?:\\d){2,5}"

    "a".zeroOrMore.nonGreedy.regex shouldBe "(?:\\Qa\\E)*?"
    (Literal("a") + Any.zeroOrMore.nonGreedy + "b").getMatches("axbxb") shouldBe List("axb")

    "a".zeroOrMore.possessive.regex shouldBe "(?:\\Qa\\E)*+"
    (Literal("a") + Any.zeroOrMore.possessive + "c").getMatches("abc") shouldBe List()
  }

  it should "handle assertions" in {
    "a".followedBy("b").getMatches("ab ac") shouldBe List("a")
    "a".notFollowedBy("b").getMatches("ab ac") shouldBe List("a")
    "a".precededBy("b").getMatches("ba ca") shouldBe List("a")
    "a".notPrecededBy("b").getMatches("ba ca") shouldBe List("a")

    (MatchStart + "hello").getMatches("hello world") shouldBe List("hello")
    (MatchStart + "hello").getMatches(" world hello") shouldBe List()

    val preEnd = Literal("world") + MatchEnd
    preEnd.regex shouldBe "\\Qworld\\E$"
    preEnd.getMatches("hello world") shouldBe List("world")
    ("world" + MatchEnd).getMatches("hello world ") shouldBe List()

    (WordBoundary + "word" + WordBoundary).getMatches("a word here") shouldBe List("word")
    (WordBoundary + "word" + WordBoundary).getMatches("awordhere") shouldBe List()

    (WordBoundary + "a" + NonWordBoundary).getMatches("ab") shouldBe List("a")
    (WordBoundary + "a" + NonWordBoundary).getMatches("a ") shouldBe List()

    (InputStart + "a").getMatches("a\na") shouldBe List("a")
    (InputStart + "a").getMatches("\na") shouldBe List()

    (Literal("a") + InputEnd).getMatches("a") shouldBe List("a")
    (Literal("a") + InputEnd).getMatches("a\n") shouldBe List()

    (Literal("a") + InputEndBeforeNewline).getMatches("a\n") shouldBe List("a")
  }

  it should "handle groups and captures" in {
    val pre = Capture(AnyDigit.oneOrMore) + " " + Capture(AnyLetter.oneOrMore)
    val captures = pre.getCaptures("123 abc")
    captures shouldBe List(List(Some("123"), Some("abc")))

    val named = AnyDigit.oneOrMore.capture("num") + " " + AnyLetter.oneOrMore.capture("str")
    named.getCaptures("123 abc") shouldBe List(List(Some("123"), Some("abc")))
    named.regex shouldBe "(?<num>(?:\\d)+)\\Q \\E(?<str>(?:[a-zA-Z])+)"

    val backrefIdx = AnyDigit.capture + " " + Backreference(1)
    backrefIdx.getMatches("1 1") shouldBe List("1 1")
    backrefIdx.getMatches("1 2") shouldBe List()

    val backrefName = AnyDigit.capture("d") + " " + NamedBackreference("d")
    backrefName.getMatches("1 1") shouldBe List("1 1")

    val nested = Capture(Capture(AnyDigit.oneOrMore) + " " + Capture(AnyLetter.oneOrMore))
    val nestedCaptures = nested.getCaptures("123 abc")
    nestedCaptures shouldBe List(List(Some("123 abc"), Some("123"), Some("abc")))

    val nonCapture = Group(AnyDigit.oneOrMore) + " " + AnyLetter.oneOrMore
    nonCapture.getCaptures("123 abc") shouldBe List(List())

    val atomic = (AnyWordChar.oneOrMore.atomic + "c")
    atomic.getMatches("abcc") shouldBe List()
  }

  it should "handle findIn" in {
    val pre = AnyDigit.oneOrMore
    pre.findIn("abc 123 def") shouldBe Some("123")
    pre.findIn("abc def") shouldBe None
  }

  it should "handle complex patterns (URL example)" in {
    import com.mariussoutier.scpregex.meta.Essentials
    val pre = Essentials.HttpUrl(captureDomain = true, isExtensible = true)
    
    val text = "Find me at https://www.google.com or http://wikipedia.org"
    pre.getMatches(text) shouldBe List("https://www.google.com", "http://wikipedia.org")
    pre.getCaptures(text) shouldBe List(List(Some("google")), List(Some("wikipedia")))
  }
}

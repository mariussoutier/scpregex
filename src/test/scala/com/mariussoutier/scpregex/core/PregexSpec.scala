package com.mariussoutier.scpregex.core

import com.mariussoutier.scpregex.StackSafety
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.regex.Pattern

import Pregex._

class PregexSpec extends AnyFlatSpec with Matchers with StackSafety {

  "Pregex" should "handle literals" in {
    val pre = Pregex("hello")
    pre.regex shouldBe "\\Qhello\\E"
    pre.getMatches("hello world hello") shouldBe List("hello", "hello")
  }

  it should "handle concatenation" in {
    val pre = Pregex("hello") + " " + Pregex("world")
    pre.getMatches("hello world") shouldBe List("hello world")
  }

  it should "not accept String + Pregex as a Pregex" in {
    """val p: Pregex = Pregex(":") + Capture(AnyDigit)""" should compile
    """val p: Pregex = ":" + Capture(AnyDigit)""" shouldNot typeCheck
  }

  it should "not accept String + Pregex as an argument" in {
    """Capture(Pregex(":") + AnyDigit)""" should compile
    """Capture(":" + AnyDigit)""" shouldNot typeCheck
  }

  it should "not offer Pregex methods on String + Pregex" in {
    """(Pregex(":") + AnyDigit).getMatches(":1")""" should compile
    """(":" + AnyDigit).getMatches(":1")""" shouldNot typeCheck
  }

  it should "not accept an interpolated string as a Pregex" in {
    """val p: Pregex = "x" """ should compile
    """val p: Pregex = s"x$AnyDigit" """ shouldNot typeCheck
  }

  it should "convert string literals" in {
    val literal: Pregex = "a"
    literal shouldBe Literal("a")
    ("a" | AnyDigit).getMatches("a1b") shouldBe List("a", "1")
  }

  it should "accept computed strings when wrapped explicitly" in {
    val separator: String = List("-", "-").mkString
    Choice(Pregex(separator), "+").getMatches("a--b+c") shouldBe List("--", "+")
  }

  it should "handle choice" in {
    val pre = Pregex("apple") | "orange"
    pre.getMatches("apple banana orange") shouldBe List("apple", "orange")

    val explicit = Choice("apple", "orange")
    explicit.getMatches("apple banana orange") shouldBe List("apple", "orange")
  }

  it should "keep an empty branch in a choice" in {
    val suffix = ""
    val patterns = List(
      Pregex("cat") | "",
      Pregex("cat") | suffix,
      Pregex("cat") | Pregex(suffix),
      Choice("cat", "")
    )
    patterns.map(_.regex).distinct should have size 1
    patterns.filterNot(_.matches("cat")) shouldBe empty
    patterns.filterNot(_.matches("")) shouldBe empty
    patterns.filter(_.matches("dog")) shouldBe empty
    patterns.map(_.getMatches("a cat")).distinct shouldBe List(List("", "", "cat", ""))
  }

  it should "make a part optional with an empty branch" in {
    val alternativeUnit = ""
    val number = AnyDigit.oneOrMore + (Pregex("px") | alternativeUnit)
    List("12", "12px").filterNot(number.matches) shouldBe empty
    List("px", "12p", "12em").filter(number.matches) shouldBe empty
  }

  it should "ignore an empty string in a concatenation" in {
    (Pregex("cat") + "").regex shouldBe Pregex("cat").regex
    (AnyDigit + "").regex shouldBe AnyDigit.regex
  }

  it should "replace all matches" in {
    AnyDigit.oneOrMore.replace("10 apples, 20 oranges", "many") shouldBe "many apples, many oranges"
    AnyDigit.replace("a1b2", "") shouldBe "ab"
  }

  it should "insert a dollar sign followed by a digit literally" in {
    Pregex("PRICE").replace("Total: PRICE", "$5") shouldBe "Total: $5"
  }

  it should "insert a dollar sign at the end literally" in {
    Pregex("CURRENCY").replace("5 CURRENCY", "US$") shouldBe "5 US$"
  }

  it should "insert backslashes literally" in {
    Pregex("DIR").replace("cd DIR", "C:\\temp") shouldBe "cd C:\\temp"
  }

  it should "not insert a captured group for a dollar sign" in {
    (Pregex("cost: ") + AnyDigit.capture).replace("cost: 7", "$1") shouldBe "$1"
  }

  it should "insert captured groups with replaceAll" in {
    val byIndex = AnyLetter.capture + "-" + AnyDigit.capture
    byIndex.replaceAll("a-1 b-2", "$2-$1") shouldBe "1-a 2-b"
    byIndex.replaceAll("a-1 b-2", "[$0]") shouldBe "[a-1] [b-2]"

    val byName = AnyLetter.capture("letter") + "-" + AnyDigit.capture("digit")
    byName.replaceAll("a-1 b-2", "${digit}-${letter}") shouldBe "1-a 2-b"
  }

  it should "insert escaped special characters with replaceAll" in {
    Pregex("PRICE").replaceAll("Total: PRICE", "\\$5") shouldBe "Total: $5"
    Pregex("DIR").replaceAll("cd DIR", "C:\\\\temp") shouldBe "cd C:\\temp"
  }

  it should "reject references to missing groups with replaceAll" in {
    an[IndexOutOfBoundsException] should be thrownBy Pregex("PRICE").replaceAll("Total: PRICE", "$5")
  }

  it should "repeat a choice of character classes on very long input" in {
    val text = "a1-" * 50000
    stackSafe((AnyLetter | AnyDigit | AnyFrom("-")).oneOrMore.matches(text)) shouldBe true
    stackSafe(Choice(AnyLetter, AnyDigit, AnyFrom("-")).oneOrMore.matches(text)) shouldBe true
  }

  it should "merge a choice of character classes into a single class" in {
    (AnyLetter | AnyDigit).regex shouldBe "[[a-zA-Z]\\d]"
    (AnyLetter | AnyDigit | AnyFrom("-")).regex shouldBe "[[a-zA-Z]\\d[\\-]]"
    Choice(AnyDigit, AnyLetter | AnyFrom("-")).regex shouldBe "[\\d[a-zA-Z][\\-]]"
  }

  it should "not merge a choice with other patterns" in {
    (AnyDigit | "a").regex shouldBe "(?:\\d)|(?:\\Qa\\E)"
    (AnyDigit | Any).getMatches("1a.") shouldBe List("1", "a", ".")
    Choice(AnyDigit, Choice()).getMatches("1a") shouldBe List("1")
  }

  it should "never match an empty choice" in {
    Choice().matches("") shouldBe false
    Choice(AnyDigit, Choice()).matches("") shouldBe false
    (Pregex("id=") + Choice()).getMatches("id=foo") shouldBe List()
  }

  it should "match the same characters when character classes are merged" in {
    val classes = List(
      AnyDigit,
      AnyButDigit,
      AnyWordChar,
      AnyButWordChar,
      AnyLetter,
      AnyButLetter,
      AnyLowercaseLetter,
      AnyButLowercaseLetter,
      AnyUppercaseLetter,
      AnyButUppercaseLetter,
      AnyWhitespace,
      AnyButWhitespace,
      AnyFrom(""),
      AnyButFrom(""),
      AnyFrom("a1&&^-] #"),
      AnyButFrom("a1&&^-] #")
    )
    val text = (0 to 0x17f).map(_.toChar).mkString
    val modifiers = List[Pregex => Pregex](identity, _.ignoreCase, _.comments)

    for (a <- classes; b <- classes; modify <- modifiers) {
      val alternation = RawPregex(s"(?:${a.regex})|(?:${b.regex})")
      withClue(s"$a | $b: ") {
        modify(a | b).getMatches(text) shouldBe modify(alternation).getMatches(text)
      }
    }
  }

  it should "not offer negate on Any" in {
    """AnyDigit.negate""" should compile
    """Any.negate""" shouldNot typeCheck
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

  it should "treat && in AnyFrom as literal characters" in {
    val pre = AnyFrom("a&&b")
    pre.getMatches("a&bc") shouldBe List("a", "&", "b")
    AnyFrom("&&").getMatches("a&b") shouldBe List("&")
  }

  it should "treat && in AnyButFrom as literal characters" in {
    val pre = AnyButFrom("a&&b")
    pre.getMatches("a&bc") shouldBe List("c")
    AnyButFrom("&&").getMatches("a&b") shouldBe List("a", "b")
  }

  it should "support every printable ASCII character and whitespace in character sets, also in comments mode" in {
    val chars = (' ' to '~').mkString + "\t\n\r\f"
    val each = chars.map(_.toString).toList
    AnyFrom(chars).getMatches(chars) shouldBe each
    AnyButFrom(chars).getMatches(chars) shouldBe List()
    AnyFrom(chars).comments.getMatches(chars) shouldBe each
    AnyButFrom(chars).comments.getMatches(chars) shouldBe List()
  }

  it should "match nothing with an empty AnyFrom" in {
    AnyFrom("").getMatches("a\n") shouldBe List()
    AnyFrom("").matches("") shouldBe false
  }

  it should "match any character with an empty AnyButFrom" in {
    AnyButFrom("").getMatches("a\n") shouldBe List("a", "\n")
    AnyButFrom("").matches("") shouldBe false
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

  it should "only allow nonGreedy and possessive on quantifiers" in {
    """Pregex("abc").oneOrMore.nonGreedy""" should compile
    """Pregex("abc").nonGreedy""" shouldNot typeCheck

    """Pregex("abc").oneOrMore.possessive""" should compile
    """Pregex("abc").possessive""" shouldNot typeCheck

    """(Pregex("a") | "b").oneOrMore.possessive""" should compile
    """(Pregex("a") | "b").possessive""" shouldNot typeCheck

    """NonGreedy(OneOrMore("a"))""" should compile
    """NonGreedy(Literal("a"))""" shouldNot typeCheck
  }

  it should "require nonGreedy and possessive directly after the quantifier" in {
    """AnyDigit.oneOrMore.nonGreedy.capture""" should compile
    """AnyDigit.oneOrMore.capture.nonGreedy""" shouldNot typeCheck
    """AnyDigit.oneOrMore.nonGreedy.possessive""" shouldNot typeCheck
  }

  it should "support nonGreedy and possessive on every quantifier" in {
    val quantifiers = List(
      AnyDigit.optional,
      AnyDigit.oneOrMore,
      AnyDigit.zeroOrMore,
      AnyDigit.exactly(2),
      AnyDigit.atLeast(2),
      AnyDigit.atMost(2),
      AnyDigit.atLeastAtMost(1, 2)
    )
    quantifiers.foreach { q =>
      q.nonGreedy.regex shouldBe s"${q.regex}?"
      q.possessive.regex shouldBe s"${q.regex}+"
      q.nonGreedy.matches("12") shouldBe q.matches("12")
      q.possessive.matches("12") shouldBe q.matches("12")
    }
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
    (Literal("world") + MatchEnd).getMatches("hello world ") shouldBe List()

    (WordBoundary + "word" + WordBoundary).getMatches("a word here") shouldBe List("word")
    (WordBoundary + "word" + WordBoundary).getMatches("awordhere") shouldBe List()

    (WordBoundary + "a" + NonWordBoundary).getMatches("ab") shouldBe List("a")
    (WordBoundary + "a" + NonWordBoundary).getMatches("a ") shouldBe List()

    (InputStart + "a").getMatches("a\na") shouldBe List("a")
    (InputStart + "a").getMatches("\na") shouldBe List()

    (Literal("a") + InputEnd).getMatches("a") shouldBe List("a")
    (Literal("a") + InputEnd).getMatches("a\n") shouldBe List()

    (Literal("a") + InputEndBeforeNewline).getMatches("a\n") shouldBe List("a")
    (Literal("a") + InputEndBeforeNewline).getMatches("a") shouldBe List("a")
    (Literal("a") + InputEndBeforeNewline).getMatches("ab") shouldBe List()
    (Literal("a") + InputEndBeforeNewline).getMatches("a\nb") shouldBe List()
  }

  it should "apply followedBy to every branch of a choice" in {
    val pre = (Pregex("a") | "b").followedBy("x")
    pre.getMatches("ax bx") shouldBe List("a", "b")
    pre.getMatches("a! b!") shouldBe List()
  }

  it should "apply notFollowedBy to every branch of a choice" in {
    val pre = (Pregex("a") | "b").notFollowedBy("x")
    pre.getMatches("a! b!") shouldBe List("a", "b")
    pre.getMatches("ax bx") shouldBe List()
  }

  it should "apply precededBy to every branch of a choice" in {
    val pre = (Pregex("a") | "b").precededBy("x")
    pre.getMatches("xa xb") shouldBe List("a", "b")
    pre.getMatches("!a !b") shouldBe List()
  }

  it should "apply notPrecededBy to every branch of a choice" in {
    val pre = (Pregex("a") | "b").notPrecededBy("x")
    pre.getMatches("!a !b") shouldBe List("a", "b")
    pre.getMatches("xa xb") shouldBe List()
  }

  it should "keep a raw alternation together when followed by another pattern" in {
    val pre = RawPregex("a|b") + "c"
    pre.getMatches("ac bc") shouldBe List("ac", "bc")
    pre.getMatches("a! b!") shouldBe List()
  }

  it should "keep a raw alternation together when preceded by another pattern" in {
    val pre = Pregex("c") + RawPregex("a|b")
    pre.getMatches("ca cb") shouldBe List("ca", "cb")
    pre.getMatches("!a !b") shouldBe List()
  }

  it should "keep a raw alternation together between two patterns" in {
    val pre = Pregex("<") + RawPregex("a|b") + ">"
    pre.getMatches("<a> <b>") shouldBe List("<a>", "<b>")
    pre.getMatches("<a! !b>") shouldBe List()
  }

  it should "apply lookarounds to every branch of a raw alternation" in {
    val followed = RawPregex("a|b").followedBy("x")
    followed.getMatches("ax bx") shouldBe List("a", "b")
    followed.getMatches("a! b!") shouldBe List()

    val preceded = RawPregex("a|b").precededBy("x")
    preceded.getMatches("xa xb") shouldBe List("a", "b")
    preceded.getMatches("!a !b") shouldBe List()
  }

  it should "limit inline flags in a raw pattern to that pattern" in {
    val pre = RawPregex("(?i)a") + "b"
    pre.matches("Ab") shouldBe true
    pre.matches("AB") shouldBe false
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

  it should "capture the last repetition if a group is repeated directly" in {
    // The quantifier first takes all digits, and then has to give one back
    (AnyDigit.capture.oneOrMore + AnyDigit).getCaptures("12") shouldBe List(List(Some("1")))
    (AnyDigit.capture("n").zeroOrMore + AnyDigit).getCaptures("123") shouldBe List(List(Some("2")))
    (AnyDigit.capture.atMost(3) + AnyDigit).getCaptures("123") shouldBe List(List(Some("2")))
    (AnyDigit.capture.atLeast(1) + AnyDigit).getCaptures("123") shouldBe List(List(Some("2")))
    (AnyDigit.capture.atLeastAtMost(1, 3) + AnyDigit).getCaptures("123") shouldBe List(List(Some("2")))
  }

  it should "reject references to groups that don't exist" in {
    val oneGroup = Pregex("a").capture
    (oneGroup + Backreference(1)).matches("aa") shouldBe true
    List(2, 11).foreach { index =>
      val invalid = (oneGroup + Backreference(index)).optional
      an[IllegalArgumentException] should be thrownBy invalid.matches("aa1")
      an[IllegalArgumentException] should be thrownBy invalid.toRegex
      an[IllegalArgumentException] should be thrownBy invalid.toPattern
      an[IllegalArgumentException] should be thrownBy invalid.toPattern(Pattern.DOTALL)
    }
    an[IllegalArgumentException] should be thrownBy Choice("a", Backreference(1)).matches("a")
  }

  it should "accept references to all groups, including those in raw patterns" in {
    val elevenGroups = List.fill(10)(AnyDigit.capture).foldLeft(Pregex(""))(_ + _) + AnyLetter.capture
    (elevenGroups + Backreference(11)).matches("0123456789aa") shouldBe true
    (elevenGroups + Backreference(11)).matches("0123456789a01") shouldBe false
    (Pregex.raw("(a)(b)") + Backreference(2)).matches("abb") shouldBe true

    val twice = AnyLetter.capture + Backreference(1)
    (AnyDigit.capture + twice).matches("1aa") shouldBe false
    val named = AnyLetter.capture("letter") + NamedBackreference("letter")
    (AnyDigit.capture + named).matches("1aa") shouldBe true
  }

  it should "not check references if the whole pattern is literal text" in {
    Backreference(1).toPattern(Pattern.LITERAL).matcher("\\1").matches() shouldBe true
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

  it should "inline flag modifiers using fluent modifier methods (ignoreCase, multiline, dotall)" in {
    val pattern = Pregex("account").ignoreCase + AnyWhitespace.zeroOrMore + "#"
    pattern.regex shouldBe "(?i:\\Qaccount\\E)(?:\\s)*\\Q#\\E"
    pattern.matches("Account #") shouldBe true
    pattern.matches("account #") shouldBe true
    pattern.matches("ACCOUNT #") shouldBe true

    // Nested/chained modifiers with combination optimization
    val combined = Pregex("account").ignoreCase.multiline
    combined.regex shouldBe "(?im:\\Qaccount\\E)"
  }

  it should "limit ignoreCase to the pattern it is called on" in {
    val pre = Pregex("a").ignoreCase + "b"
    pre.matches("Ab") shouldBe true
    pre.matches("AB") shouldBe false
  }

  it should "not apply ignoreCase to a lookahead added afterwards" in {
    val pre = Pregex("a").ignoreCase.followedBy("x")
    pre.findIn("Ax") shouldBe Some("A")
    pre.findIn("AX") shouldBe None
  }

  it should "keep a choice with ignoreCase together in a concatenation" in {
    val pre = (Pregex("a") | "b").ignoreCase + "c"
    pre.getMatches("Ac Bc") shouldBe List("Ac", "Bc")
    pre.getMatches("A! B!") shouldBe List()
  }

  it should "limit chained flags to the pattern they are called on" in {
    val pre = (Pregex("a") + Any).ignoreCase.dotall + "b" + Any
    pre.matches("A\nb!") shouldBe true
    pre.matches("A\nB!") shouldBe false
    pre.matches("A\nb\n") shouldBe false
  }

  it should "support a trailing comment in comments mode" in {
    val pre = RawPregex("a # note").comments
    pre.matches("a") shouldBe true
    (pre + "b").matches("ab") shouldBe true
    pre.ignoreCase.matches("A") shouldBe true
  }

  it should "support raw patterns with a trailing comment that end with a line break" in {
    val pre = RawPregex("(?x)a # note\n")
    (pre + "b").matches("ab") shouldBe true
    pre.capture.matches("a") shouldBe true
    pre.oneOrMore.matches("aa") shouldBe true
    (RawPregex("a # note\n") + "b").comments.matches("ab") shouldBe true
  }

  it should "combine any number of flags into one group" in {
    Pregex("a").ignoreCase.multiline.dotall.regex shouldBe "(?ims:\\Qa\\E)"
    Pregex("a").ignoreCase.multiline.dotall.unicodeCase.ignoreCase.regex shouldBe "(?imsu:\\Qa\\E)"
  }

  it should "support dotall, unicodeCase, comments, unicodeCharClass, and unixLines flag modifiers" in {
    // 1. dotall (?s)
    val dotallPat = (Pregex("a") + Any + "b").dotall
    dotallPat.regex shouldBe "(?s:\\Qa\\E.\\Qb\\E)"
    dotallPat.matches("a\nb") shouldBe true
    (Pregex("a") + Any + "b").matches("a\nb") shouldBe false

    // 2. unicodeCase (?u)
    Pregex("ü").ignoreCase.matches("Ü") shouldBe false
    Pregex("a").unicodeCase.matches("A") shouldBe false
    val unicodeCasePat = Pregex("ü").ignoreCase.unicodeCase
    unicodeCasePat.regex shouldBe "(?iu:\\Qü\\E)"
    unicodeCasePat.matches("Ü") shouldBe true

    // 3. comments (?x)
    val commentsPat = RawPregex("a b").comments
    commentsPat.regex shouldBe "(?x:a b\n)"
    commentsPat.matches("ab") shouldBe true // whitespace ' ' is ignored under (?x)

    // 4. unicodeCharClass (?U)
    val unicodeCharClassPat = AnyWordChar.unicodeCharClass
    unicodeCharClassPat.regex shouldBe "(?U:\\w)"
    unicodeCharClassPat.matches("á") shouldBe true
    AnyWordChar.matches("á") shouldBe false

    // 5. unixLines (?d)
    val unixLinesPat = Pregex("abc").unixLines
    unixLinesPat.regex shouldBe "(?d:\\Qabc\\E)"
    unixLinesPat.matches("abc") shouldBe true
  }

  it should "allow raw regular expression strings using escape-free constructors (RawPregex, Pregex.raw)" in {
    val rawPat = RawPregex("(?i)account") + AnyWhitespace.zeroOrMore + "#"
    rawPat.regex shouldBe "(?:(?i)account)(?:\\s)*\\Q#\\E"
    rawPat.matches("Account #") shouldBe true
    rawPat.matches("account #") shouldBe true

    val companionRaw = Pregex.raw("(?i)account") + AnyWhitespace.zeroOrMore + "#"
    companionRaw.regex shouldBe "(?:(?i)account)(?:\\s)*\\Q#\\E"
    companionRaw.matches("Account #") shouldBe true
  }

  it should "convert to Regex with flag modifiers" in {
    val pattern = Pregex("account") + AnyWhitespace.zeroOrMore + "#" + Capture(AnyDigit.oneOrMore)
    val regex = pattern.ignoreCase.multiline.r

    regex.findFirstIn("Account #1") shouldBe Some("Account #1")
    "Account #1" match {
      case regex(num) => num shouldBe "1"
      case _ => fail("Should have matched 'Account #1'")
    }
  }

  it should "only accept Java flags in toPattern" in {
    """Pregex("a").toRegex""" should compile
    """Pregex("a").r""" should compile
    """Pregex("a").toPattern(java.util.regex.Pattern.LITERAL)""" should compile
    """Pregex("a").toRegex(java.util.regex.Pattern.LITERAL)""" shouldNot typeCheck
    """Pregex("a").r(java.util.regex.Pattern.LITERAL)""" shouldNot typeCheck
  }

  it should "compile to a Java Pattern with flags" in {
    import java.util.regex.Pattern

    val pattern = Pregex("account") + AnyWhitespace.zeroOrMore + "#"
    val jPattern = pattern.toPattern(Pattern.CASE_INSENSITIVE, Pattern.COMMENTS)
    jPattern.flags() shouldBe (Pattern.CASE_INSENSITIVE | Pattern.COMMENTS)
    jPattern.matcher("Account #").matches() shouldBe true

    RawPregex("a.c").toPattern(Pattern.LITERAL).matcher("abc").matches() shouldBe false
    RawPregex("a.c").toPattern(Pattern.LITERAL).matcher("a.c").matches() shouldBe true
    // a-ring as a single character, matched against "a" with a combining ring
    RawPregex("\u00e5").toPattern(Pattern.CANON_EQ).matcher("a\u030a").matches() shouldBe true
  }

  it should "have the same effect with a flag modifier as with the Java flag" in {
    import java.util.regex.Pattern

    // Each text is only found when the flag is set
    val cases = List[(String, Pregex, Pregex => Pregex, List[Int], String)](
      ("ignoreCase", RawPregex("a"), _.ignoreCase, List(Pattern.CASE_INSENSITIVE), "A"),
      ("multiline", RawPregex("^b"), _.multiline, List(Pattern.MULTILINE), "a\nb"),
      ("dotall", RawPregex("a.b"), _.dotall, List(Pattern.DOTALL), "a\nb"),
      (
        "unicodeCase",
        RawPregex("\u00fc"),
        _.ignoreCase.unicodeCase,
        List(Pattern.CASE_INSENSITIVE, Pattern.UNICODE_CASE),
        "\u00dc"
      ),
      ("comments", RawPregex("a b # comment"), _.comments, List(Pattern.COMMENTS), "ab"),
      ("unicodeCharClass", RawPregex("\\w"), _.unicodeCharClass, List(Pattern.UNICODE_CHARACTER_CLASS), "\u00e1"),
      ("unixLines", RawPregex("a.b"), _.unixLines, List(Pattern.UNIX_LINES), "a\rb")
    )
    cases.foreach { case (name, pre, modifier, flags, text) =>
      withClue(s"$name: ") {
        pre.toRegex.findFirstIn(text) shouldBe None
        pre.toPattern(flags*).matcher(text).find() shouldBe true
        modifier(pre).toRegex.findFirstIn(text) should not be empty
      }
    }
  }

  it should "reject invalid numbers of repetitions" in {
    an[IllegalArgumentException] should be thrownBy AnyDigit.exactly(-1)
    an[IllegalArgumentException] should be thrownBy AnyDigit.atLeast(-1)
    an[IllegalArgumentException] should be thrownBy AnyDigit.atMost(-1)
    an[IllegalArgumentException] should be thrownBy AnyDigit.atLeastAtMost(-1, 1)
    an[IllegalArgumentException] should be thrownBy AnyDigit.atLeastAtMost(3, 1)
  }

  it should "accept zero and equal numbers of repetitions" in {
    val onlyEmpty = List(AnyDigit.exactly(0), AnyDigit.atMost(0), AnyDigit.atLeastAtMost(0, 0))
    onlyEmpty.filterNot(_.matches("")) shouldBe empty
    onlyEmpty.filter(_.matches("1")) shouldBe empty
    AnyDigit.atLeast(0).matches("") shouldBe true
    AnyDigit.atLeastAtMost(2, 2).matches("12") shouldBe true
  }

  it should "reject invalid group names" in {
    val invalid = List("", "1a", "a b", "a_b", "\u00fc", "a\n", "a>.*)|(?<b")
    invalid.foreach { name =>
      withClue(s"'$name': ") {
        an[IllegalArgumentException] should be thrownBy AnyDigit.capture(name)
        an[IllegalArgumentException] should be thrownBy NamedBackreference(name)
      }
    }
    (AnyDigit.capture("a1B") + NamedBackreference("a1B")).matches("11") shouldBe true
  }

  it should "reject invalid group indexes" in {
    List(-1, 0).foreach { index =>
      an[IllegalArgumentException] should be thrownBy Backreference(index)
    }
  }

  it should "refer to a group after the first one" in {
    val pre = AnyLetter.capture + AnyDigit.capture + Backreference(2)
    pre.matches("a11") shouldBe true
    pre.matches("a1a") shouldBe false
  }

  it should "reject invalid inline flags" in {
    List("", "-i", "z", "i\n", ":.*)|(?i").foreach { flag =>
      withClue(s"'$flag': ") {
        an[IllegalArgumentException] should be thrownBy InlineFlag(AnyDigit, flag)
      }
    }
    InlineFlag(AnyDigit, "idmsuxU").matches("1") shouldBe true
  }

  it should "repeat complex patterns possessively on long input" in {
    val cases = List[(Quantifier, String)](
      (Pregex("ab") | AnyDigit).oneOrMore -> "ab",
      (AnyLetter.oneOrMore + ",").oneOrMore -> "ab,",
      (Pregex("a") + Pregex("b").optional).oneOrMore -> "ab"
    )
    cases.foreach { case (pattern, text) =>
      withClue(s"$pattern: ") {
        stackSafe(pattern.possessive.matches(text * 100000)) shouldBe true
      }
    }
  }

  it should "support a Choice of many words" in {
    val words = (1 to 20000).map(i => s"w$i")
    stackSafe(Choice(words.map(Pregex(_))*).matches("w20000")) shouldBe true
  }
}

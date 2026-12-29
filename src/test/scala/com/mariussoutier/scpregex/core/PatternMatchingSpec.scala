package com.mariussoutier.scpregex.core

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class PatternMatchingSpec extends AnyFlatSpec with Matchers {

  "Pregex" should "support pattern matching on its structure" in {
    val p = AnyDigit.oneOrMore
    p match {
      case Pregex(re) => re shouldBe "(?:\\d)+"
      case _ => fail("Should have matched Pregex")
    }
  }

  it should "support unapplySeq for string extraction" in {
    val loginPattern = Capture(AnyWordChar.oneOrMore) + ":" + Capture(AnyDigit.oneOrMore)
    
    "marius:1234" match {
      case loginPattern(user, pass) =>
        user shouldBe "marius"
        pass shouldBe "1234"
      case _ => fail("Should have matched login pattern")
    }
  }

  it should "handle optional groups in pattern matching" in {
    val pattern = Capture(AnyLetter.oneOrMore) + Optional(Pregex(":") + Capture(AnyDigit.oneOrMore))
    
    "marius:1234" match {
      case pattern(user, pass) =>
        user shouldBe "marius"
        pass shouldBe "1234"
      case _ => fail(s"Should have matched with pass. Regex: ${pattern.regex}")
    }

    "marius" match {
      case pattern(user, pass) =>
        user shouldBe "marius"
        pass shouldBe null // scalafix:ok DisableSyntax.null; groups that did not take part in the match are null
      case _ => fail("Should have matched without pass")
    }
  }

  it should "not match if the whole string doesn't match" in {
    val pattern = AnyDigit.oneOrMore.capture
    "123abc" match {
      case pattern(_) => fail("Should not have matched")
      case _ => succeed
    }
  }
}

package com.mariussoutier.scpregex

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import core._

/** Outside of the package `core`, like the code of a user. */
class CustomPatternSpec extends AnyFlatSpec with Matchers {

  "Pregex" should "not be extensible outside of the library" in {
    """new Pregex { override def regex: String = "EUR|USD" }""" shouldNot compile
    """object Currency extends Pregex { override def regex: String = "EUR|USD" }""" shouldNot compile
  }

  it should "offer raw patterns instead" in {
    val price = AnyDigit.oneOrMore + " " + Pregex.raw("EUR|USD")
    price.matches("5 USD") shouldBe true
    price.matches("USD") shouldBe false
  }
}

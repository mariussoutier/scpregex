package com.mariussoutier.scpregex.core

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class UsageExamplesSpec extends AnyFlatSpec with Matchers {

  "Email validation" should "be constructible using Pregex" in {
    val user = (AnyLetter | AnyDigit | AnyFrom("._%+-")).oneOrMore
    val domain = (AnyLetter | AnyDigit | AnyFrom(".-")).oneOrMore
    val tld = AnyLetter.atLeast(2)
    
    val emailPattern = user + "@" + domain + "." + tld
    
    val text = "Contact us at support@example.com or info@my-domain.org"
    emailPattern.getMatches(text) shouldBe List("support@example.com", "info@my-domain.org")
  }

  "IPv4 address matching" should "be possible" in {
    val octet = AnyDigit.atLeastAtMost(1, 3)
    val ipv4 = octet + "." + octet + "." + octet + "." + octet
    
    val text = "Home: 127.0.0.1, DNS: 8.8.8.8"
    ipv4.getMatches(text) shouldBe List("127.0.0.1", "8.8.8.8")
  }

  "Date matching (YYYY-MM-DD)" should "work" in {
    val year = AnyDigit.exactly(4)
    val month = AnyDigit.exactly(2)
    val day = AnyDigit.exactly(2)
    val date = Capture(year) + "-" + Capture(month) + "-" + Capture(day)
    
    val text = "Release date: 2023-10-27"
    date.getMatches(text) shouldBe List("2023-10-27")
    date.getCaptures(text) shouldBe List(List(Some("2023"), Some("10"), Some("27")))
  }

  "Extracting prices" should "handle optional parts" in {
    val currency = AnyFrom("$€£")
    val amount = AnyDigit.oneOrMore + (Pregex(".") + AnyDigit.exactly(2)).optional
    val price = Capture(currency) + Capture(amount)
    
    val text = "Item A: $19.99, Item B: €5, Item C: £100.00"
    price.getMatches(text) shouldBe List("$19.99", "€5", "£100.00")
    price.getCaptures(text) shouldBe List(
      List(Some("$"), Some("19.99")),
      List(Some("€"), Some("5")),
      List(Some("£"), Some("100.00"))
    )
  }

  "Lookahead" should "be used for passwords with requirements" in {
    // At least 8 characters, must contain a digit and an uppercase letter
    val start = Pregex("")
    val containsDigit = start.followedBy(Any.zeroOrMore + AnyDigit)
    val containsUppercase = start.followedBy(Any.zeroOrMore + AnyUppercaseLetter)
    val password = containsDigit + containsUppercase + Any.atLeast(8)

    password.matches("Passw0rd") shouldBe true
    password.matches("passw0rd") shouldBe false
    password.matches("Password") shouldBe false
    password.matches("Passw0r") shouldBe false
  }

  it should "find words followed by a colon" in {
    val wordBeforeColon = AnyLetter.oneOrMore.followedBy(":")
    wordBeforeColon.getMatches("Key: Value") shouldBe List("Key")
  }

  "Splitting text" should "work with AnyWhitespace" in {
    val splitter = AnyWhitespace.oneOrMore
    splitter.split("Split  this   string") shouldBe List("Split", "this", "string")
  }

  "Replacing text" should "work" in {
    val pattern = AnyDigit.oneOrMore
    pattern.replace("10 apples, 20 oranges", "MANY") shouldBe "MANY apples, MANY oranges"
  }

  "Matching" should "be exact" in {
    val pattern = AnyDigit.exactly(3)
    pattern.matches("123") shouldBe true
    pattern.matches("1234") shouldBe false
  }
}

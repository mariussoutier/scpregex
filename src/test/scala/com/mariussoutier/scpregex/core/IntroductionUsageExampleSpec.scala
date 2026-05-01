package com.mariussoutier.scpregex.core

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import Pregex._

class IntroductionUsageExampleSpec extends AnyFlatSpec with Matchers {

  "Introduction usage example" should "match URLs and IP addresses with ports" in {
    // We construct a Pregex instance that will match any URL that ends with 
    // either ".com" or ".org" as well as any IP address for which a 
    // 4-digit port number is specified. 
    // In the case of a URL, we would like for its domain name to be separately captured.

    val httpProtocol = (Pregex("http") + Optional("s") + "://").optional
    val www = (Pregex("www") + ".").optional
    val domainName = (
      (AnyLetter | AnyDigit) + 
      (AnyLetter | AnyDigit | AnyFrom("-.")).atLeastAtMost(1, 61) + 
      (AnyLetter | AnyDigit)
    ).capture
    val tld = Pregex(".") + Either(Literal("com"), Literal("org"))
    val url = httpProtocol + www + domainName + tld

    val ipOctet = AnyDigit.atLeastAtMost(1, 3)
    val ipAddress = (ipOctet + ".").exactly(3) + ipOctet
    val port = Pregex(":") + AnyDigit.exactly(4)
    val ipWithPort = ipAddress + port

    val text = "You can find me at https://www.google.com or at 127.0.0.1:8080."
    
    val pattern = url | ipWithPort

    val matches = pattern.getMatches(text)
    matches shouldBe List("https://www.google.com", "127.0.0.1:8080")

    val captures = pattern.getCaptures(text)
    // First match is a URL, it has domainName captured.
    // Second match is an IP, it doesn't have the domainName capture group (it will be None/null in regex)
    captures shouldBe List(
      List(Some("google")),
      List(None)
    )
  }
}

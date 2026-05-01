package com.mariussoutier.scpregex.core

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class AdditionalExamplesSpec extends AnyFlatSpec with Matchers {

  "Word starting with ST or 3-digit integer" should "be matched" in {
    // pattern that will match either any word that starts with “ST” or “st”, 
    // or any three-digit integer
    val stWord = (Pregex("ST") | "st") + AnyLetter.oneOrMore
    val threeDigitInt = AnyDigit.exactly(3)
    val pattern = stWord | threeDigitInt

    pattern.getMatches("STreet st123 456 stop") shouldBe List("STreet", "123", "456", "stop")
    pattern.getMatches("st123") shouldBe List("123")
  }

  "Ticket header parsing" should "extract values using Capture" in {
    // Sample: Ticket: 1000 | Priority: High | Assigned: John Doe # escalated
    val whitespace = AnyWhitespace
    val ticketId = Pregex("Ticket:") + whitespace + AnyDigit.oneOrMore.capture
    val priority = Pregex("Priority:") + whitespace + AnyLetter.oneOrMore.capture
    val name = Pregex("Assigned:") + whitespace + (AnyLetter.oneOrMore + " " + AnyLetter.oneOrMore).capture
    
    val pipe = Pregex("|")
    val separator = whitespace + pipe + whitespace
    val ticketPattern = ticketId + separator + priority + separator + name

    val text = "Ticket: 1000 | Priority: High | Assigned: John Doe # escalated"
    ticketPattern.getCaptures(text) shouldBe List(
      List(Some("1000"), Some("High"), Some("John Doe"))
    )
  }
}

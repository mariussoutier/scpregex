package com.mariussoutier.scpregex.core

import com.mariussoutier.scpregex.meta.Essentials
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate

class UsageExamplesSpec extends AnyFlatSpec with Matchers {
  import UsageExamplesSpec._

  "Email validation" should "be constructible using Pregex" in {
    val user = (AnyLetter | AnyDigit | AnyFrom("._%+-")).oneOrMore
    val domain = (AnyLetter | AnyDigit | AnyFrom(".-")).oneOrMore
    val tld = AnyLetter.atLeast(2)

    val emailPattern = user + "@" + domain + "." + tld

    val text = "Contact us at support@example.com or info@my-domain.org"
    emailPattern.findAllIn(text) shouldBe List("support@example.com", "info@my-domain.org")
  }

  "IPv4 address matching" should "be possible" in {
    val octet = AnyDigit.atLeastAtMost(1, 3)
    val ipv4 = octet + "." + octet + "." + octet + "." + octet

    val text = "Home: 127.0.0.1, DNS: 8.8.8.8"
    ipv4.findAllIn(text) shouldBe List("127.0.0.1", "8.8.8.8")
  }

  "Date matching (YYYY-MM-DD)" should "work" in {
    val year = AnyDigit.exactly(4)
    val month = AnyDigit.exactly(2)
    val day = AnyDigit.exactly(2)
    val date = Capture(year) + "-" + Capture(month) + "-" + Capture(day)

    val text = "Release date: 2023-10-27"
    date.findAllIn(text) shouldBe List("2023-10-27")
    date.findCapturesIn(text) shouldBe List(List(Some("2023"), Some("10"), Some("27")))
  }

  "Extracting prices" should "handle optional parts" in {
    val currency = AnyFrom("$€£")
    val amount = AnyDigit.oneOrMore + (Pregex(".") + AnyDigit.exactly(2)).optional
    val price = Capture(currency) + Capture(amount)

    val text = "Item A: $19.99, Item B: €5, Item C: £100.00"
    price.findAllIn(text) shouldBe List("$19.99", "€5", "£100.00")
    price.findCapturesIn(text) shouldBe List(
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
    wordBeforeColon.findAllIn("Key: Value") shouldBe List("Key")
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

  // The types are only written out to show what each step returns, the compiler infers them

  "Typed matches" should "convert captured groups to a tuple" in {
    val number: Pregex = AnyDigit.oneOrMore
    val pattern: Pregex = Pregex("(") + number.capture + ", " + number.capture + ")"
    val point: TypedPregex[(Int, Int)] = pattern.as[(Int, Int)]

    val first: Option[Either[DecodeError, (Int, Int)]] = point.findIn("from (1, 2) to (3, 4)")
    first shouldBe Some(Right((1, 2)))

    val all: List[Either[DecodeError, (Int, Int)]] = point.findAllIn("from (1, 2) to (3, 4)")
    all shouldBe List(Right((1, 2)), Right((3, 4)))

    val sum: Int = "(1, 2)" match {
      case point((x, y)) => x + y
      case _ => 0
    }
    sum shouldBe 3
  }

  it should "separate errors from values" in {
    val number: TypedPregex[Int] = AnyDigit.oneOrMore.as[Int]

    val (errors: List[DecodeError], values: List[Int]) = number.findAllIn("1 99999999999 3").partitionMap(identity)
    errors shouldBe List(DecodeError(0, "'99999999999' is not a valid Int"))
    values shouldBe List(1, 3)
  }

  it should "return an Option for a group that can be missing" in {
    val port: Pregex = (Pregex(":") + AnyDigit.oneOrMore.capture).optional
    val server: TypedPregex[(String, Option[Int])] = (AnyLetter.oneOrMore.capture + port).as[(String, Option[Int])]

    server.findAllIn("localhost:8080 backup") shouldBe
      List(Right(("localhost", Some(8080))), Right(("backup", None)))
  }

  it should "validate dates" in {
    val date: TypedPregex[LocalDate] = Essentials.Date().as[LocalDate]

    date.findIn("2026-02-28") shouldBe Some(Right(LocalDate.of(2026, 2, 28)))
    date.findIn("2026-02-30") shouldBe Some(Left(DecodeError(0, "'2026-02-30' is not a valid LocalDate")))
  }

  it should "convert to a case class" in {
    implicit val priceDecoder: MatchDecoder[Price] =
      MatchDecoder[(BigDecimal, String)].map { case (amount, currency) => Price(amount, currency) }

    val amount = AnyDigit.oneOrMore + "." + AnyDigit.exactly(2)
    val currency = AnyUppercaseLetter.exactly(3)
    val price: TypedPregex[Price] = (amount.capture + " " + currency.capture).as[Price]

    price.findIn("Total: 19.99 EUR") shouldBe Some(Right(Price(BigDecimal("19.99"), "EUR")))
  }
}

object UsageExamplesSpec {
  final case class Price(amount: BigDecimal, currency: String)
}

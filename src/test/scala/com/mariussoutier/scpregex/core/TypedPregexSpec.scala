package com.mariussoutier.scpregex.core

import com.mariussoutier.scpregex.meta.Essentials
import org.scalacheck.Gen
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.scalacheck.ScalaCheckDrivenPropertyChecks

import java.net.URI
import java.time.{Instant, LocalDate, LocalDateTime, LocalTime, OffsetDateTime, ZonedDateTime}
import java.util.UUID

import PregexGenerators._

class TypedPregexSpec extends AnyFlatSpec with Matchers with ScalaCheckDrivenPropertyChecks {
  import TypedPregexSpec._

  private val number = AnyDigit.oneOrMore
  private val pair = Pregex("(") + number.capture + ", " + number.capture + ")"
  private val missing = "The group didn't take part in the match"

  private def decode[A: GroupDecoder](text: String): Either[String, A] = GroupDecoder[A].decode(Some(text))

  "as" should "convert each group to an element of a tuple" in {
    pair.as[(Int, Long)].findAllIn("(1, 2) and (3, 4)") shouldBe List(Right((1, 2L)), Right((3, 4L)))
    pair.as[(Int, Long)].findAllIn("none") shouldBe Nil
  }

  it should "convert the whole match if there is no group" in {
    number.as[Int].findAllIn("1 and 23") shouldBe List(Right(1), Right(23))
  }

  it should "convert the only group to a single value" in {
    (Pregex("#") + number.capture).as[Int].findAllIn("#1 #23") shouldBe List(Right(1), Right(23))
  }

  it should "report the group that can't be converted, and still convert the other matches" in {
    pair.as[(Int, Int)].findAllIn("(1, 99999999999) (3, 4)") shouldBe
      List(Left(DecodeError(2, "'99999999999' is not a valid Int")), Right((3, 4)))
    number.as[Int].findIn("99999999999") shouldBe Some(Left(DecodeError(0, "'99999999999' is not a valid Int")))
    (Pregex("#") + number.capture).as[Int].findIn("#99999999999") shouldBe
      Some(Left(DecodeError(1, "'99999999999' is not a valid Int")))
  }

  it should "only accept a group that didn't take part in the match as an Option" in {
    val pattern = number.capture + (Pregex(":") + number.capture).optional
    pattern.as[(Int, Option[Int])].findAllIn("1:2 3") shouldBe List(Right((1, Some(2))), Right((3, None)))
    pattern.as[(Int, Int)].findAllIn("1:2 3") shouldBe List(Right((1, 2)), Left(DecodeError(2, missing)))
  }

  it should "not treat an empty group as missing" in {
    val pattern = Pregex("#") + AnyDigit.zeroOrMore.capture
    pattern.as[Option[String]].findIn("#") shouldBe Some(Right(Some("")))
    pattern.as[Option[Int]].findIn("#") shouldBe Some(Left(DecodeError(1, "'' is not a valid Int")))
  }

  it should "reject a type that doesn't fit the number of groups" in {
    an[IllegalArgumentException] should be thrownBy pair.as[Int]
    an[IllegalArgumentException] should be thrownBy pair.as[(Int, Int, Int)]
    an[IllegalArgumentException] should be thrownBy number.as[(Int, Int)]
    an[IllegalArgumentException] should be thrownBy number.capture.as[(Int, Int)]
  }

  it should "not compile for types without a decoder" in {
    "number.as[Int]" should compile
    "number.as[Thread]" shouldNot compile
    "pair.as[(Int, Thread)]" shouldNot compile
  }

  it should "support 22 groups" in {
    val pattern = List.fill(22)(AnyDigit.capture).foldLeft(Pregex(""))(_ + _)
    type D = Int
    val typed = pattern.as[(D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D, D)]
    typed.findIn("1234567890123456789012") shouldBe
      Some(Right((1, 2, 3, 4, 5, 6, 7, 8, 9, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 0, 1, 2)))
  }

  it should "find the same groups as findCapturesIn" in {
    val input = patternAndText.flatMap { case (p, t) => Gen.oneOf(p.capture, p.capture + Any.capture).map(_ -> t) }
    forAll(input, minSuccessful(5000)) { case (p, t) =>
      val captures = p.findCapturesIn(t)
      p.toPattern.matcher("").groupCount() match {
        case 1 => p.as[Option[String]].findAllIn(t).map(_.map(List(_))) shouldBe captures.map(Right(_))
        case 2 =>
          p.as[(Option[String], Option[String])].findAllIn(t).map(_.map { case (a, b) => List(a, b) }) shouldBe
            captures.map(Right(_))
        case _ => an[IllegalArgumentException] should be thrownBy p.as[(String, String)]
      }
    }
  }

  "findIn" should "convert the first match" in {
    pair.as[(Int, Int)].findIn("(1, 2) and (3, 4)") shouldBe Some(Right((1, 2)))
    pair.as[(Int, Int)].findIn("none") shouldBe None
  }

  "A typed pattern" should "extract the value if the whole text matches" in {
    val point = pair.as[(Int, Int)]
    def sum(text: String): Option[Int] = text match {
      case point((x, y)) => Some(x + y)
      case _ => None
    }
    sum("(1, 2)") shouldBe Some(3)
    sum("(1, 2) ") shouldBe None
    sum("(1, 99999999999)") shouldBe None
  }

  it should "have the regex as its string" in {
    number.as[Int].toString shouldBe number.regex
  }

  "A custom decoder" should "convert a match to a case class" in {
    pair.as[Point].findAllIn("(1, 2)") shouldBe List(Right(Point(1, 2)))
  }

  it should "report its own errors" in {
    implicit val ascending: MatchDecoder[Range] = MatchDecoder[(Int, Int)].emap { case (from, to) =>
      if (from <= to) Right(from to to) else Left("wrong order")
    }
    pair.as[Range].findAllIn("(1, 2) (2, 1)") shouldBe List(Right(1 to 2), Left(DecodeError(0, "wrong order")))
  }

  it should "convert a group" in {
    val texts = number.capture + "-" + number.capture
    texts.as[(Even, Option[Even])].findAllIn("2-4 2-3") shouldBe
      List(Right((Even(2), Some(Even(4)))), Left(DecodeError(2, "3 is odd")))
    GroupDecoder[Int].map(_ + 1).decode(Some("1")) shouldBe Right(2)
    GroupDecoder.from(text => Right(text.length)).decode(None) shouldBe Left(missing)
  }

  "The provided decoders" should "convert numbers and booleans" in {
    decode[Boolean]("true") shouldBe Right(true)
    decode[Boolean]("yes") shouldBe Left("'yes' is not a valid Boolean")
    decode[Byte]("127") shouldBe Right(127.toByte)
    decode[Byte]("128") shouldBe Left("'128' is not a valid Byte")
    decode[Short]("32767") shouldBe Right(32767.toShort)
    decode[Short]("32768") shouldBe Left("'32768' is not a valid Short")
    decode[Long]("99999999999") shouldBe Right(99999999999L)
    decode[Long]("a") shouldBe Left("'a' is not a valid Long")
    decode[Float]("1.5") shouldBe Right(1.5f)
    decode[Float]("a") shouldBe Left("'a' is not a valid Float")
    decode[Double]("1.5") shouldBe Right(1.5)
    decode[Double]("a") shouldBe Left("'a' is not a valid Double")
    decode[BigInt]("99999999999999999999") shouldBe Right(BigInt("99999999999999999999"))
    decode[BigInt]("1.5") shouldBe Left("'1.5' is not a valid BigInt")
    decode[BigDecimal]("1.50") shouldBe Right(BigDecimal("1.50"))
    decode[BigDecimal]("a") shouldBe Left("'a' is not a valid BigDecimal")
  }

  it should "convert dates and times" in {
    decode[Instant]("2026-12-30T10:15:30Z") shouldBe Right(Instant.parse("2026-12-30T10:15:30Z"))
    decode[Instant]("2026-12-30") shouldBe Left("'2026-12-30' is not a valid Instant")
    decode[LocalDateTime]("2026-12-30T10:15") shouldBe Right(LocalDateTime.of(2026, 12, 30, 10, 15))
    decode[LocalDateTime]("2026-12-30") shouldBe Left("'2026-12-30' is not a valid LocalDateTime")
    decode[OffsetDateTime]("2026-12-30T10:15+01:00") shouldBe Right(OffsetDateTime.parse("2026-12-30T10:15+01:00"))
    decode[OffsetDateTime]("2026-12-30") shouldBe Left("'2026-12-30' is not a valid OffsetDateTime")
    decode[ZonedDateTime]("2026-12-30T10:15+01:00[Europe/Berlin]") shouldBe
      Right(ZonedDateTime.parse("2026-12-30T10:15+01:00[Europe/Berlin]"))
    decode[ZonedDateTime]("2026-12-30") shouldBe Left("'2026-12-30' is not a valid ZonedDateTime")
  }

  it should "convert and validate the matches of Essentials" in {
    Essentials.Date(isExtensible = true).as[LocalDate].findAllIn("2026-02-28, 2026-02-30") shouldBe
      List(Right(LocalDate.of(2026, 2, 28)), Left(DecodeError(0, "'2026-02-30' is not a valid LocalDate")))
    Essentials.Time().as[LocalTime].findIn("23:59") shouldBe Some(Right(LocalTime.of(23, 59)))
    Essentials.Time(includeSeconds = true).as[LocalTime].findIn("23:59:01") shouldBe
      Some(Right(LocalTime.of(23, 59, 1)))
    Essentials.HttpUrl().as[URI].findIn("https://example.com/a?b") shouldBe
      Some(Right(new URI("https://example.com/a?b")))
    val uuid = "123E4567-e89b-12d3-a456-426614174000"
    Essentials.Uuid().as[UUID].findIn(uuid) shouldBe Some(Right(UUID.fromString(uuid)))
  }

  it should "reject invalid times, UUIDs and URIs" in {
    decode[LocalTime]("24:00") shouldBe Left("'24:00' is not a valid LocalTime")
    decode[UUID]("1-1-1-1-1") shouldBe Left("'1-1-1-1-1' is not a valid UUID")
    decode[UUID]("a") shouldBe Left("'a' is not a valid UUID")
    decode[URI]("a b") shouldBe Left("'a b' is not a valid URI")
  }
}

object TypedPregexSpec {
  final case class Point(x: Int, y: Int)
  object Point {
    implicit val decoder: MatchDecoder[Point] = MatchDecoder[(Int, Int)].map { case (x, y) => Point(x, y) }
  }

  final case class Even(value: Int)
  object Even {
    implicit val decoder: GroupDecoder[Even] =
      GroupDecoder[Int].emap(n => if (n % 2 == 0) Right(Even(n)) else Left(s"$n is odd"))
  }
}

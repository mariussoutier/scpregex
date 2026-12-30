package com.mariussoutier.scpregex.core

import java.net.URI
import java.time.{Instant, LocalDate, LocalDateTime, LocalTime, OffsetDateTime, ZonedDateTime}
import java.util.UUID
import scala.annotation.implicitNotFound
import scala.util.Try

/**
 * The reason why a match could not be converted.
 *
 * @param group the index of the captured group, or 0 for the whole match
 */
final case class DecodeError(group: Int, message: String)

/** Converts the text of a captured group. The text is `None` if the group didn't take part in the match. */
@implicitNotFound("Can't convert a captured group to ${A}. Create a GroupDecoder with GroupDecoder.from or emap.")
trait GroupDecoder[A] {
  /** Returns the value, or a message that describes the problem. */
  def decode(text: Option[String]): Either[String, A]

  def map[B](f: A => B): GroupDecoder[B] = text => decode(text).map(f)
  /** Converts the value with a function that can fail with a message. */
  def emap[B](f: A => Either[String, B]): GroupDecoder[B] = text => decode(text).flatMap(f)
}

object GroupDecoder {
  def apply[A](implicit decoder: GroupDecoder[A]): GroupDecoder[A] = decoder

  /** Creates a decoder for a group that must take part in the match. For other groups, use it with an `Option`. */
  def from[A](f: String => Either[String, A]): GroupDecoder[A] =
    _.toRight("The group didn't take part in the match").flatMap(f)

  private def parsed[A](typeName: String)(parse: String => Option[A]): GroupDecoder[A] =
    from(text => parse(text).toRight(s"'$text' is not a valid $typeName"))

  implicit val string: GroupDecoder[String] = from(Right(_))
  implicit val boolean: GroupDecoder[Boolean] = parsed("Boolean")(_.toBooleanOption)
  implicit val byte: GroupDecoder[Byte] = parsed("Byte")(_.toByteOption)
  implicit val short: GroupDecoder[Short] = parsed("Short")(_.toShortOption)
  implicit val int: GroupDecoder[Int] = parsed("Int")(_.toIntOption)
  implicit val long: GroupDecoder[Long] = parsed("Long")(_.toLongOption)
  implicit val float: GroupDecoder[Float] = parsed("Float")(_.toFloatOption)
  implicit val double: GroupDecoder[Double] = parsed("Double")(_.toDoubleOption)
  implicit val bigInt: GroupDecoder[BigInt] = parsed("BigInt")(text => Try(BigInt(text)).toOption)
  implicit val bigDecimal: GroupDecoder[BigDecimal] = parsed("BigDecimal")(text => Try(BigDecimal(text)).toOption)

  implicit val instant: GroupDecoder[Instant] = parsed("Instant")(text => Try(Instant.parse(text)).toOption)
  implicit val localDate: GroupDecoder[LocalDate] = parsed("LocalDate")(text => Try(LocalDate.parse(text)).toOption)
  implicit val localTime: GroupDecoder[LocalTime] = parsed("LocalTime")(text => Try(LocalTime.parse(text)).toOption)
  implicit val localDateTime: GroupDecoder[LocalDateTime] =
    parsed("LocalDateTime")(text => Try(LocalDateTime.parse(text)).toOption)
  implicit val offsetDateTime: GroupDecoder[OffsetDateTime] =
    parsed("OffsetDateTime")(text => Try(OffsetDateTime.parse(text)).toOption)
  implicit val zonedDateTime: GroupDecoder[ZonedDateTime] =
    parsed("ZonedDateTime")(text => Try(ZonedDateTime.parse(text)).toOption)

  // Java also accepts shortened values such as `1-1-1-1-1`
  implicit val uuid: GroupDecoder[UUID] =
    parsed("UUID")(text => Try(UUID.fromString(text)).toOption.filter(_.toString.equalsIgnoreCase(text)))
  implicit val uri: GroupDecoder[URI] = parsed("URI")(text => Try(new URI(text)).toOption)

  /** `None` if the group didn't take part in the match. An empty text is not `None`. */
  implicit def option[A](implicit decoder: GroupDecoder[A]): GroupDecoder[Option[A]] = {
    case None => Right(None)
    case text => decoder.decode(text).map(Some(_))
  }
}

/**
 * Converts a match, see [[Pregex.as]].
 *
 * There is a decoder for every type with a [[GroupDecoder]], and for tuples of them. For other types, use `map` or
 * `emap`: `MatchDecoder[(Int, Int)].map { case (x, y) => Point(x, y) }`.
 */
@implicitNotFound(
  "Can't convert a match to ${A}. Every type in it needs a GroupDecoder, or create a MatchDecoder with map."
)
final class MatchDecoder[A] private (
    groupCount: Int,
    run: IndexedSeq[Option[String]] => Either[DecodeError, A]
) {
  def map[B](f: A => B): MatchDecoder[B] = new MatchDecoder(groupCount, run(_).map(f))

  /** Converts the value with a function that can fail with a message. The error refers to the whole match. */
  def emap[B](f: A => Either[String, B]): MatchDecoder[B] =
    new MatchDecoder(groupCount, run(_).flatMap(f(_).left.map(DecodeError(0, _))))

  /** Adds the next group. */
  private[core] def and[B](implicit decoder: GroupDecoder[B]): MatchDecoder[(A, B)] = {
    val index = groupCount + 1
    new MatchDecoder(
      index,
      groups =>
        for {
          a <- run(groups)
          b <- MatchDecoder.decodeGroup[B](groups, index)
        } yield (a, b)
    )
  }

  /** @param groups the whole match, followed by all captured groups */
  private[core] def decode(groups: IndexedSeq[Option[String]]): Either[DecodeError, A] = run(groups)

  private[core] def requireGroups(actual: Int, regex: String): Unit =
    require(
      actual == groupCount || (groupCount == 1 && actual == 0),
      s"The type needs $groupCount captured group(s), but the pattern has $actual: $regex"
    )
}

object MatchDecoder extends TupleDecoders {
  def apply[A](implicit decoder: MatchDecoder[A]): MatchDecoder[A] = decoder

  /** Decodes the first group, or the whole match if there is none. */
  private[core] def single[A: GroupDecoder]: MatchDecoder[A] =
    new MatchDecoder(1, groups => decodeGroup[A](groups, if (groups.sizeIs > 1) 1 else 0))

  private def decodeGroup[A](groups: IndexedSeq[Option[String]], index: Int)(implicit
      decoder: GroupDecoder[A]
  ): Either[DecodeError, A] =
    decoder.decode(groups(index)).left.map(DecodeError(index, _))
}

/** Has a lower priority than tuples, so that a [[GroupDecoder]] for a tuple is not ambiguous. */
private[core] trait SingleDecoder {
  implicit def fromGroup[A: GroupDecoder]: MatchDecoder[A] = MatchDecoder.single[A]
}

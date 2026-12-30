package com.mariussoutier.scpregex.core

import java.util.regex.{Matcher, Pattern}

/** A pattern that converts its matches to `A`, created with [[Pregex.as]]. */
final class TypedPregex[A] private[core] (val pattern: Pregex, decoder: MatchDecoder[A]) {
  private val compiled: Pattern = pattern.toPattern
  decoder.requireGroups(compiled.matcher("").groupCount(), compiled.pattern)

  /** Converts all matches in the text. A match that can't be converted doesn't affect the others. */
  def findAllIn(text: String): List[Either[DecodeError, A]] = {
    val matcher = compiled.matcher(text)
    Iterator.continually(matcher.find()).takeWhile(identity).map(_ => decode(matcher)).toList
  }

  /** Converts the first match in the text. If that fails, later matches are not tried. */
  def findIn(text: String): Option[Either[DecodeError, A]] = {
    val matcher = compiled.matcher(text)
    if (matcher.find()) Some(decode(matcher)) else None
  }

  /** Extracts the value if the whole text matches and can be converted: `case point((x, y)) => ...`. */
  def unapply(text: String): Option[A] = {
    val matcher = compiled.matcher(text)
    if (matcher.matches()) decode(matcher).toOption else None
  }

  private def decode(matcher: Matcher): Either[DecodeError, A] =
    decoder.decode((0 to matcher.groupCount()).map(i => Option(matcher.group(i))))

  override def toString: String = pattern.toString
}

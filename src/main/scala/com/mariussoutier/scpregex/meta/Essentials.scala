package com.mariussoutier.scpregex.meta

import com.mariussoutier.scpregex.core.Pregex._
import com.mariussoutier.scpregex.core._

/**
 * Pre-defined patterns for common formats.
 *
 * By default, a pattern only matches if the whole input has the given format. This is independent of `.multiline`.
 *
 * With `isExtensible = true`, a pattern can be combined with others or found within a longer text. It has no
 * boundaries then, so it can also match a part of an invalid value: `IPv4(isExtensible = true)` finds `192.168.1.25`
 * in `192.168.1.256`. Add the boundaries that fit your text, for example `WordBoundary`, or `MatchStart` and
 * `MatchEnd` together with `.multiline` to match line by line.
 */
object Essentials {
  private val alphanum = AnyLetter | AnyDigit
  private val hexDigit = AnyDigit | AnyBetween('a', 'f') | AnyBetween('A', 'F')

  /** A number from 00 to 59. */
  private val sixty = AnyBetween('0', '5') + AnyDigit

  /** A part of a domain name: 1 to 63 letters, digits and hyphens, without a hyphen at the start or end. */
  private val domainLabel = alphanum + ((alphanum | AnyFrom("-")).atMost(61) + alphanum).optional

  /**
   * Any top-level domain with up to 63 characters, either letters or an encoded international one such as `xn--p1ai`.
   * This is not a list of the existing ones, because new ones are added over time.
   */
  private val topLevelDomain =
    (Pregex("xn--").ignoreCase + (alphanum | AnyFrom("-")).atMost(58) + alphanum) | AnyLetter.atLeastAtMost(2, 63)

  /** A number from 1 to 65535, without leading zeros. The longest alternatives come first, as in [[IPv4]]. */
  private val portNumber = Choice(
    Pregex("6553") + AnyBetween('0', '5'),
    Pregex("655") + AnyFrom("012") + AnyDigit,
    Pregex("65") + AnyBetween('0', '4') + AnyDigit.exactly(2),
    Pregex("6") + AnyBetween('0', '4') + AnyDigit.exactly(3),
    AnyBetween('1', '5') + AnyDigit.exactly(4),
    AnyBetween('1', '9') + AnyDigit.atMost(3)
  )

  /** Everything before the top-level domain. The number of labels is limited by the maximum length of a domain. */
  private val domainName = domainLabel + (Pregex(".") + domainLabel).atMost(125)

  private def complete(pattern: Pregex, isExtensible: Boolean): Pregex =
    if (isExtensible) pattern else InputStart + pattern + InputEnd

  /**
   * Matches an IPv4 address. Every octet must be between 0 and 255, without leading zeros.
   */
  def IPv4(isExtensible: Boolean = false): Pregex = {
    // Longer alternatives come first, otherwise an extensible pattern would stop after the first digit
    val octet = Choice(
      Pregex("25") + AnyBetween('0', '5'),
      Pregex("2") + AnyBetween('0', '4') + AnyDigit,
      Pregex("1") + AnyDigit.exactly(2),
      AnyBetween('1', '9').optional + AnyDigit
    )
    complete(octet + (Pregex(".") + octet).exactly(3), isExtensible)
  }

  /**
   * Matches an HTTP or HTTPS URL. The protocol, `www.`, port, path, query and fragment are optional.
   * A port must be between 1 and 65535, without leading zeros.
   *
   * The top-level domain is not checked for existence. IP addresses and hosts without a top-level domain, such as
   * `localhost`, don't match.
   *
   * The path, query and fragment extend to the next whitespace. With `isExtensible = true`, they therefore include
   * punctuation that follows the URL in a text: `see https://google.com/docs.` finds `https://google.com/docs.`.
   *
   * @param captureDomain captures the domain without `www.` and the top-level domain, e.g. `google`
   */
  def HttpUrl(captureDomain: Boolean = false, isExtensible: Boolean = false): Pregex = {
    val httpProtocol = (Pregex("http") + Optional("s") + "://").ignoreCase.optional
    val www = Optional("www.").ignoreCase
    val domain = if (captureDomain) domainName.capture else domainName
    val port = (Pregex(":") + portNumber).optional
    val pathQueryFragment = (AnyFrom("/?#") + AnyButWhitespace.zeroOrMore).optional
    complete(httpProtocol + www + domain + "." + topLevelDomain + port + pathQueryFragment, isExtensible)
  }

  /**
   * Matches an email address.
   * Based on a simplified version of RFC 5322.
   *
   * The part before the `@` has at most 64 characters, as defined in RFC 5321. With `isExtensible = true`, only the
   * last 64 characters of a longer one are matched. It can contain single dots, but not at its start or end.
   */
  def Email(isExtensible: Boolean = false): Pregex = {
    // Without a limit, searching a long text without an `@` takes quadratic time
    val userChar = alphanum | AnyFrom("_%+-")
    val user = userChar + (userChar | Pregex(".").notFollowedBy(AnyFrom(".@"))).atMost(63)
    complete(user + "@" + domainName + "." + topLevelDomain, isExtensible)
  }

  /**
   * Matches a hexadecimal color code (e.g., #abc, #AABBCC).
   */
  def HexColor(isExtensible: Boolean = false): Pregex =
    complete(Pregex("#") + (hexDigit.exactly(6) | hexDigit.exactly(3)), isExtensible)

  /**
   * Matches an ISO 8601 date (YYYY-MM-DD) with a month from 01 to 12 and a day from 01 to 31.
   *
   * The length of the month is not checked, so `2026-02-30` matches. Use `java.time.LocalDate.parse` to validate dates.
   */
  def Date(isExtensible: Boolean = false): Pregex = {
    val oneToNine = AnyBetween('1', '9')
    val year = AnyDigit.exactly(4)
    val month = (Pregex("0") + oneToNine) | (Pregex("1") + AnyFrom("012"))
    val day = Choice(Pregex("0") + oneToNine, AnyFrom("12") + AnyDigit, Pregex("3") + AnyFrom("01"))
    complete(year + "-" + month + "-" + day, isExtensible)
  }

  /**
   * Matches a 24-hour time from 00:00 to 23:59.
   *
   * @param includeSeconds matches HH:MM:SS if true, HH:MM if false
   */
  def Time(includeSeconds: Boolean = false, isExtensible: Boolean = false): Pregex = {
    val hours = (AnyFrom("01") + AnyDigit) | (Pregex("2") + AnyBetween('0', '3'))
    val hoursAndMinutes = hours + ":" + sixty
    complete(if (includeSeconds) hoursAndMinutes + ":" + sixty else hoursAndMinutes, isExtensible)
  }

  /**
   * Matches a UUID/GUID.
   */
  def Uuid(isExtensible: Boolean = false): Pregex =
    complete(
      hexDigit.exactly(8) + (Pregex("-") + hexDigit.exactly(4)).exactly(3) + "-" + hexDigit.exactly(12),
      isExtensible
    )
}

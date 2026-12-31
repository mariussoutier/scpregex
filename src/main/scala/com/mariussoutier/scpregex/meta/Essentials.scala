package com.mariussoutier.scpregex.meta

import com.mariussoutier.scpregex.core.Pregex._
import com.mariussoutier.scpregex.core._

/**
 * Pre-defined patterns for common formats.
 *
 * Use `matches` to check if the whole input has the given format, and `findIn` or `findAllIn` to search within a text.
 * A search doesn't return a part of a longer value: `IPv4()` finds `10.0.0.1` in `from 10.0.0.1.`, but nothing in
 * `192.168.1.256`. The characters that are not allowed next to a match depend on the format.
 *
 * With `isExtensible = true`, a pattern has no such boundaries, so that it can be placed directly next to any other
 * pattern. On its own, it also finds parts of invalid values, such as `192.168.1.25` in `192.168.1.256`.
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

  /** Letters of all languages, so that a search in `münchen.de` doesn't find `nchen.de`. */
  private val anyLanguageLetter = AnyLetter.unicodeCharClass

  /** What continues a domain name. A dot or hyphen alone doesn't, because it can be punctuation. */
  private val moreDomain = (AnyFrom(".-").optional + Choice(anyLanguageLetter, AnyDigit, AnyFrom("_"))) | "@"

  /**
   * Makes sure that a search doesn't find a part of a longer value, unless the pattern is extensible.
   *
   * @param before must not come directly before the pattern
   * @param after  must not come directly after the pattern
   */
  private def bounded(pattern: Pregex, isExtensible: Boolean)(before: Pregex, after: Pregex): Pregex =
    if (isExtensible) pattern else pattern.notPrecededBy(before).notFollowedBy(after)

  /**
   * Matches an IPv4 address. Every octet must be between 0 and 255, without leading zeros.
   *
   * A search skips addresses next to a letter or digit, also with a dot in between, such as in `v1.2.3.4` or `1.2.3.4.5`.
   */
  def IPv4(isExtensible: Boolean = false): Pregex = {
    // Longer alternatives come first, otherwise an extensible pattern would stop after the first digit
    val octet = Choice(
      Pregex("25") + AnyBetween('0', '5'),
      Pregex("2") + AnyBetween('0', '4') + AnyDigit,
      Pregex("1") + AnyDigit.exactly(2),
      AnyBetween('1', '9').optional + AnyDigit
    )
    bounded(octet + (Pregex(".") + octet).exactly(3), isExtensible)(
      before = alphanum + Pregex(".").optional,
      after = Pregex(".").optional + alphanum
    )
  }

  /**
   * Matches an HTTP or HTTPS URL. The protocol, `www.`, port, path, query and fragment are optional.
   * A port must be between 1 and 65535, without leading zeros.
   *
   * The top-level domain is not checked for existence. IP addresses and hosts without a top-level domain, such as
   * `localhost`, don't match.
   *
   * The path, query and fragment extend to the next whitespace. In a search, they therefore include punctuation that
   * follows the URL: `see https://google.com/docs.` finds `https://google.com/docs.`.
   *
   * A search skips email addresses, other protocols and invalid ports. It also skips URLs directly after a letter of any
   * language, so that it doesn't find a part of `münchen.de`. Because the protocol is optional, it finds file names
   * such as `build.sbt`.
   *
   * @param captureDomain captures the domain without `www.` and the top-level domain, e.g. `google`
   */
  def HttpUrl(captureDomain: Boolean = false, isExtensible: Boolean = false): Pregex = {
    val httpProtocol = (Pregex("http") + Optional("s") + "://").ignoreCase.optional
    val www = Optional("www.").ignoreCase
    val domain = if (captureDomain) domainName.capture else domainName
    val port = (Pregex(":") + portNumber).optional
    val pathQueryFragment = (AnyFrom("/?#") + AnyButWhitespace.zeroOrMore).optional
    bounded(httpProtocol + www + domain + "." + topLevelDomain + port + pathQueryFragment, isExtensible)(
      before = Choice(anyLanguageLetter, AnyDigit, AnyFrom("_.-/@")),
      after = moreDomain | (Pregex(":") + AnyDigit)
    )
  }

  /**
   * Matches an email address.
   * Based on a simplified version of RFC 5322.
   *
   * The part before the `@` has at most 64 characters, as defined in RFC 5321. With `isExtensible = true`, only the
   * last 64 characters of a longer one are matched. It can contain single dots, but not at its start or end.
   *
   * A search skips addresses with other characters before the `@`, instead of finding a part of them, such as
   * `brien@example.com` in `o'brien@example.com`. This includes letters of all languages.
   */
  def Email(isExtensible: Boolean = false): Pregex = {
    // Without a limit, searching a long text without an `@` takes quadratic time
    val userChar = alphanum | AnyFrom("_%+-")
    val user = userChar + (userChar | Pregex(".").notFollowedBy(AnyFrom(".@"))).atMost(63)
    val letterOrDigit = anyLanguageLetter | AnyDigit
    bounded(user + "@" + domainName + "." + topLevelDomain, isExtensible)(
      // A quote before the address is only a part of it if it comes after a letter or digit
      before = Choice(letterOrDigit, AnyFrom("._%+-@"), letterOrDigit + AnyFrom("!#$'*^~")),
      after = moreDomain
    )
  }

  /**
   * Matches a hexadecimal color code (e.g., #abc, #AABBCC).
   *
   * A search skips longer codes such as `#abcd`, HTML entities such as `&#123;`, and names such as `#add-item`.
   */
  def HexColor(isExtensible: Boolean = false): Pregex =
    bounded(Pregex("#") + (hexDigit.exactly(6) | hexDigit.exactly(3)), isExtensible)(
      before = AnyWordChar | AnyFrom("&#/"),
      after = Pregex("-").optional + AnyWordChar
    )

  /**
   * Matches an ISO 8601 date (YYYY-MM-DD) with a month from 01 to 12 and a day from 01 to 31.
   *
   * The length of the month is not checked, so `2026-02-30` matches. Use `.as[LocalDate]` to validate dates.
   *
   * A search skips dates next to a digit, also with a hyphen in between, but finds the one in `2026-01-31T10:00`.
   */
  def Date(isExtensible: Boolean = false): Pregex = {
    val oneToNine = AnyBetween('1', '9')
    val year = AnyDigit.exactly(4)
    val month = (Pregex("0") + oneToNine) | (Pregex("1") + AnyFrom("012"))
    val day = Choice(Pregex("0") + oneToNine, AnyFrom("12") + AnyDigit, Pregex("3") + AnyFrom("01"))
    bounded(year + "-" + month + "-" + day, isExtensible)(
      before = AnyDigit + Pregex("-").optional,
      after = Pregex("-").optional + AnyDigit
    )
  }

  /**
   * Matches a 24-hour time from 00:00 to 23:59.
   *
   * A search skips times next to a digit, also with a colon in between. Without seconds, it finds nothing in `10:30:45`.
   *
   * @param includeSeconds matches HH:MM:SS if true, HH:MM if false
   */
  def Time(includeSeconds: Boolean = false, isExtensible: Boolean = false): Pregex = {
    val hours = (AnyFrom("01") + AnyDigit) | (Pregex("2") + AnyBetween('0', '3'))
    val hoursAndMinutes = hours + ":" + sixty
    bounded(if (includeSeconds) hoursAndMinutes + ":" + sixty else hoursAndMinutes, isExtensible)(
      before = AnyDigit + Pregex(":").optional,
      after = Pregex(":").optional + AnyDigit
    )
  }

  /**
   * Matches a UUID/GUID. A search skips those next to a letter or digit.
   */
  def Uuid(isExtensible: Boolean = false): Pregex =
    bounded(
      hexDigit.exactly(8) + (Pregex("-") + hexDigit.exactly(4)).exactly(3) + "-" + hexDigit.exactly(12),
      isExtensible
    )(before = alphanum, after = alphanum)
}

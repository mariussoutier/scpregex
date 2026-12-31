package com.mariussoutier.scpregex.meta

import com.mariussoutier.scpregex.StackSafety
import com.mariussoutier.scpregex.core._
import org.scalacheck.Gen
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import org.scalatestplus.scalacheck.ScalaCheckDrivenPropertyChecks

import scala.concurrent.duration._

class EssentialsSpec extends AnyFlatSpec with Matchers with StackSafety with ScalaCheckDrivenPropertyChecks {

  private def shouldFind(pattern: Pregex)(expected: (String, List[String])*): Unit =
    expected.foreach { case (text, matches) => withClue(s"$text: ")(pattern.findAllIn(text) shouldBe matches) }

  private def shouldFindNothing(pattern: Pregex)(texts: String*): Unit =
    shouldFind(pattern)(texts.map(_ -> List.empty[String])*)

  "Essentials.IPv4" should "match valid IPv4 addresses" in {
    val ipv4 = Essentials.IPv4()
    ipv4.matches("192.168.1.1") shouldBe true
    ipv4.matches("0.0.0.0") shouldBe true
    ipv4.matches("255.255.255.255") shouldBe true
    ipv4.matches("127.0.0.1") shouldBe true
  }

  it should "not match invalid IPv4 addresses" in {
    val ipv4 = Essentials.IPv4()
    ipv4.matches("192.168.1") shouldBe false // too short
    ipv4.matches("192.168.1.1.1") shouldBe false // too long
    ipv4.matches("192.168.1.a") shouldBe false // invalid chars
  }

  it should "not match octets above 255" in {
    val invalid = List("192.168.1.256", "256.0.0.1", "1.300.1.1", "999.999.999.999")
    invalid.filter(Essentials.IPv4().matches) shouldBe empty
  }

  it should "not match octets with leading zeros" in {
    val invalid = List("192.168.001.001", "01.2.3.4", "1.2.3.00")
    invalid.filter(Essentials.IPv4().matches) shouldBe empty
  }

  it should "match every octet from 0 to 255" in {
    (0 to 255).map(n => s"$n.$n.$n.$n").filterNot(Essentials.IPv4().matches) shouldBe empty
  }

  it should "find the whole address in a text if extensible" in {
    Essentials.IPv4(isExtensible = true).findIn("from 192.168.100.255 to") shouldBe Some("192.168.100.255")
  }

  it should "find addresses in a text, but not parts of longer values" in {
    shouldFind(Essentials.IPv4())(
      "from 10.0.0.1 to 10.0.0.2." -> List("10.0.0.1", "10.0.0.2"),
      "http://10.0.0.1:80/, 10.0.0.0/8" -> List("10.0.0.1", "10.0.0.0"),
      "10.0.0.1-10.0.0.9" -> List("10.0.0.1", "10.0.0.9"),
      "ip_10.0.0.1" -> List("10.0.0.1"),
      "\u662F10.0.0.1\u3002" -> List("10.0.0.1")
    )
    shouldFindNothing(Essentials.IPv4())(
      "192.168.1.256",
      "1256.0.0.1",
      "1.1.1.1.1",
      "v1.2.3.4",
      "v.1.2.3.4",
      "1.2.3.4a",
      "1.0.0.127.in-addr.arpa"
    )
  }

  "Essentials.HttpUrl" should "match valid HTTP/HTTPS URLs" in {
    val url = Essentials.HttpUrl()
    url.matches("http://google.com") shouldBe true
    url.matches("https://www.google.com") shouldBe true
    url.matches("www.google.com") shouldBe true
    url.matches("google.com") shouldBe true
    url.matches("http://wikipedia.org") shouldBe true
    url.matches("https://github.io") shouldBe true
  }

  it should "not match invalid URLs" in {
    val url = Essentials.HttpUrl()
    url.matches("ftp://google.com") shouldBe false
    url.matches("http://-google.com") shouldBe false
  }

  it should "capture the domain name if requested" in {
    val url = Essentials.HttpUrl(captureDomain = true)
    url.findCapturesIn("http://www.google.com") shouldBe List(List(Some("google")))
    url.findCapturesIn("https://wikipedia.org") shouldBe List(List(Some("wikipedia")))
  }

  it should "not capture anything by default" in {
    Essentials.HttpUrl().findCapturesIn("http://www.google.com") shouldBe List(List())
  }

  it should "match other top-level domains" in {
    val valid = List(
      "https://soutier.de",
      "https://scala-lang.dev",
      "https://www.bbc.co.uk",
      "http://google.invalid",
      "https://a.xn--p1ai"
    )
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "not match without a valid top-level domain" in {
    val invalid =
      List("http://google", "http://google.c", "http://google.123", "http://google.xn--", "http://google.xn--a-")
    invalid.filter(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "find the whole URL in a text if extensible" in {
    val url = Essentials.HttpUrl(isExtensible = true)
    url.findIn("see https://a.xn--p1ai:80/b?c#d for more") shouldBe Some("https://a.xn--p1ai:80/b?c#d")
  }

  it should "include punctuation after the path if extensible" in {
    val url = Essentials.HttpUrl(isExtensible = true)
    url.findIn("see https://google.com/docs.") shouldBe Some("https://google.com/docs.")
    url.findIn("see https://google.com.") shouldBe Some("https://google.com")
  }

  it should "match short domain names" in {
    val valid = List("https://x.com", "https://hp.com")
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "match ports, paths, queries and fragments" in {
    val valid = List(
      "https://google.com/",
      "https://github.com/scala/scala",
      "https://google.com/search?q=scala&hl=en",
      "https://google.com?q=scala",
      "https://google.com/docs#intro",
      "http://google.com:8080/health"
    )
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "not match malformed domain names" in {
    val invalid = List("http://a..b.com", "http://google-.com", "http://a.-b.com", "http://a-.b.com")
    invalid.filter(Essentials.HttpUrl().matches) shouldBe empty
  }

  it should "capture only the domain name if the URL has a path" in {
    val url = Essentials.HttpUrl(captureDomain = true)
    url.findCapturesIn("https://www.google.com/search?q=scala") shouldBe List(List(Some("google")))
  }

  it should "ignore the case of the protocol, www and international top-level domains" in {
    val valid = List("HTTP://google.com", "Https://GOOGLE.COM", "https://a.XN--p1ai")
    valid.filterNot(Essentials.HttpUrl().matches) shouldBe empty
    Essentials.HttpUrl(captureDomain = true).findCapturesIn("https://WWW.google.com") shouldBe
      List(List(Some("google")))
  }

  it should "match every port from 1 to 65535" in {
    val url = Essentials.HttpUrl()
    (1 to 65535).filterNot(port => url.matches(s"google.com:$port")) shouldBe empty
  }

  it should "not match ports that are out of range or have leading zeros" in {
    val url = Essentials.HttpUrl()
    (65536 to 100000).filter(port => url.matches(s"google.com:$port")) shouldBe empty
    List("", "0", "00000", "080").filter(port => url.matches(s"google.com:$port")) shouldBe empty
  }

  it should "find the whole port in a text if extensible" in {
    val url = Essentials.HttpUrl(isExtensible = true)
    List("80", "8080", "10000", "59999", "65535").foreach { port =>
      url.findIn(s"see google.com:$port for more") shouldBe Some(s"google.com:$port")
    }
  }

  it should "find URLs in a text, but not parts of longer values" in {
    shouldFind(Essentials.HttpUrl())(
      "see google.com." -> List("google.com"),
      "(https://x.com), www.google.com - or https://a.de/b?c#d for more" ->
        List("https://x.com", "www.google.com", "https://a.de/b?c#d"),
      "see https://google.com/docs." -> List("https://google.com/docs."),
      "x.com:80, x.com: 80" -> List("x.com:80", "x.com")
    )
    shouldFindNothing(Essentials.HttpUrl())(
      "john.doe@x.com",
      "john@x.com",
      "ftp://x.com",
      "https://http://x.com",
      "https://x.com:99999",
      "https://x.com:080",
      "m\u00FCnchen.de",
      "x.com\u00FC",
      "-x.com",
      "_x.com",
      ".x.com",
      "x.com_",
      "x.com-1",
      "x.com.1"
    )
  }

  "Essentials.Email" should "match valid email addresses" in {
    val email = Essentials.Email()
    email.matches("test@example.com") shouldBe true
    email.matches("user.name+tag@domain.co.uk") shouldBe true
    email.matches("123@digit.net") shouldBe true
  }

  it should "not match invalid email addresses" in {
    val email = Essentials.Email()
    email.matches("invalid-email") shouldBe false
    email.matches("@no-user.com") shouldBe false
    email.matches("no-at-sign.com") shouldBe false
    email.matches("user@.com") shouldBe false
  }

  it should "ignore the case of international top-level domains" in {
    Essentials.Email().matches("user@example.XN--p1ai") shouldBe true
  }

  it should "only match single dots within the local part" in {
    val invalid = List(".", "..", ".a", "a.", "a..b").map(_ + "@example.com")
    invalid.filter(Essentials.Email().matches) shouldBe empty
    val valid = List("a.b", "a.b.c", "_", "a.-").map(_ + "@example.com")
    valid.filterNot(Essentials.Email().matches) shouldBe empty
  }

  it should "limit the local part to 64 characters" in {
    Essentials.Email().matches("a." * 31 + "aa@example.com") shouldBe true
    Essentials.Email().matches("a." * 32 + "a@example.com") shouldBe false
    Essentials.Email().matches("a" * 64 + "@example.com") shouldBe true
    Essentials.Email().matches("a" * 65 + "@example.com") shouldBe false
    stackSafe(Essentials.Email().matches("a" * 100000 + "@example.com")) shouldBe false
    Essentials.Email(isExtensible = true).findIn("b" + "a" * 64 + "@example.com") shouldBe
      Some("a" * 64 + "@example.com")
  }

  it should "search long text without an email address in linear time" in {
    // Takes well below a second. With an unlimited local part, it took more than 30 seconds.
    val deadline = 10.seconds.fromNow
    Essentials.Email(isExtensible = true).findIn("a" * 100000) shouldBe None
    Essentials.Email().findIn("a" * 100000) shouldBe None
    deadline.hasTimeLeft() shouldBe true
  }

  it should "not match malformed domains" in {
    val invalid = List("user@a..b.com", "user@-a.com", "user@a-.com", "user@a.-b.com", "user@a.com-")
    invalid.filter(Essentials.Email().matches) shouldBe empty
  }

  it should "match domains up to the maximum length" in {
    val valid = List("user@" + "a" * 63 + ".com", "user@" + "a." * 125 + "com")
    valid.filterNot(Essentials.Email().matches) shouldBe empty
  }

  it should "reject a very long domain" in {
    val email = Essentials.Email()
    stackSafe(email.matches("user@" + "a" * 100000 + ".com")) shouldBe false
    stackSafe(email.matches("user@" + "a." * 100000 + "com")) shouldBe false
  }

  it should "reject very long input that is not an email address" in {
    stackSafe(Essentials.Email().matches("a" * 100000)) shouldBe false
  }

  it should "find addresses in a text, but not parts of longer values" in {
    shouldFind(Essentials.Email())(
      "Mail a@x.com." -> List("a@x.com"),
      "<a@x.com>, 'b@y.org' or mailto:c@z.de" -> List("a@x.com", "b@y.org", "c@z.de"),
      "from=a@x.com&to=b@y.org" -> List("a@x.com", "b@y.org"),
      "a@x.com - b@y.org" -> List("a@x.com", "b@y.org")
    )
    shouldFindNothing(Essentials.Email())(
      "o'brien@x.com",
      "1!a@x.com",
      "\u00FC#a@x.com",
      "\u00FCa@x.com",
      "\u00FC.a@x.com",
      "a..b@x.com",
      "a@b@x.com",
      "a@x.com@b",
      "a@x.com-b",
      "a@x.com.1",
      "a@x.com_",
      "a@x.com\u00FC",
      "a" * 65 + "@x.com"
    )
  }

  "Essentials.HttpUrl and Essentials.Email" should "limit the top-level domain to 63 characters" in {
    val patterns = List(Essentials.HttpUrl() -> "https://example.", Essentials.Email() -> "user@example.")
    patterns.foreach { case (pattern, prefix) =>
      pattern.matches(prefix + "a" * 63) shouldBe true
      pattern.matches(prefix + "a" * 64) shouldBe false
    }
  }

  "Essentials.HexColor" should "match valid hex color codes" in {
    val hex = Essentials.HexColor()
    hex.matches("#abc") shouldBe true
    hex.matches("#ABC") shouldBe true
    hex.matches("#123456") shouldBe true
    hex.matches("#A1B2C3") shouldBe true
  }

  it should "not match invalid hex color codes" in {
    val hex = Essentials.HexColor()
    hex.matches("abc") shouldBe false // missing #
    hex.matches("#ab") shouldBe false // too short
    hex.matches("#abcd") shouldBe false // wrong length
    hex.matches("#12345") shouldBe false // wrong length
    hex.matches("#1234567") shouldBe false // too long
    hex.matches("#ggg") shouldBe false // invalid hex chars
  }

  it should "find colors in a text, but not parts of longer values" in {
    shouldFind(Essentials.HexColor())(
      "color:#abc; background: #AABBCC." -> List("#abc", "#AABBCC"),
      "#fff-#000" -> List("#fff", "#000")
    )
    shouldFindNothing(Essentials.HexColor())(
      "#abcd",
      "#1234567",
      "#add-item",
      "#abc_",
      "&#123;",
      "##abc",
      "page#abc",
      "page/#abc"
    )
  }

  "Essentials.Date" should "match valid dates" in {
    val date = Essentials.Date()
    date.matches("2024-03-21") shouldBe true
    date.matches("2024-03-2") shouldBe false
    date.matches("24-03-21") shouldBe false
  }

  it should "not match months or days that are out of range" in {
    val invalid = List("2026-99-99", "2026-00-10", "2026-13-10", "2026-01-00", "2026-01-32")
    invalid.filter(Essentials.Date().matches) shouldBe empty
  }

  it should "not check the length of the month" in {
    Essentials.Date().matches("2026-02-30") shouldBe true
  }

  it should "match line by line with explicit boundaries" in {
    val lines = "2026-01-01\n2026-01-02\non 2026-01-03"
    List(Essentials.Date(), Essentials.Date(isExtensible = true)).foreach { date =>
      (MatchStart + date + MatchEnd).multiline.findAllIn(lines) shouldBe List("2026-01-01", "2026-01-02")
    }
  }

  it should "find dates in a text, but not parts of longer values" in {
    shouldFind(Essentials.Date())(
      "from 2024-01-01 to 2024-01-02." -> List("2024-01-01", "2024-01-02"),
      "2024-01-01T10:00" -> List("2024-01-01"),
      "backup_2024-01-01.tar, log2024-01-02" -> List("2024-01-01", "2024-01-02"),
      "2024-01-01/2024-02-01" -> List("2024-01-01", "2024-02-01")
    )
    shouldFindNothing(Essentials.Date())("2024-01-011", "12024-01-01", "2024-01-01-02", "1-2024-01-01")
  }

  it should "match every day of a year" in {
    val days = Iterator.iterate(java.time.LocalDate.of(2024, 1, 1))(_.plusDays(1)).takeWhile(_.getYear == 2024)
    days.map(_.toString).filterNot(Essentials.Date().matches).toList shouldBe empty
  }

  "Essentials.Time" should "match valid times" in {
    val time = Essentials.Time()
    time.matches("12:34") shouldBe true
    time.matches("12:34:56") shouldBe false

    val timeWithSecs = Essentials.Time(includeSeconds = true)
    timeWithSecs.matches("12:34:56") shouldBe true
  }

  it should "not match times that are out of range" in {
    val invalid = List("99:99", "24:00", "12:60")
    invalid.filter(Essentials.Time().matches) shouldBe empty
    val invalidWithSeconds = List("99:99:99", "24:00:00", "12:60:00", "12:00:60")
    invalidWithSeconds.filter(Essentials.Time(includeSeconds = true).matches) shouldBe empty
  }

  it should "match every minute of a day" in {
    val times = for (h <- 0 to 23; m <- 0 to 59) yield f"$h%02d:$m%02d"
    times.filterNot(Essentials.Time().matches) shouldBe empty
  }

  it should "find times in a text, but not parts of longer values" in {
    shouldFind(Essentials.Time())(
      "at 10:30." -> List("10:30"),
      "10:30-11:30" -> List("10:30", "11:30"),
      "time:10:30, T11:30Z" -> List("10:30", "11:30")
    )
    shouldFindNothing(Essentials.Time())("10:30:45", "110:30", "10:301", "1:10:30")
    shouldFind(Essentials.Time(includeSeconds = true))("at 10:30:45.123" -> List("10:30:45"))
    shouldFindNothing(Essentials.Time(includeSeconds = true))("10:30:451", "10:30:45:1", "1:10:30:45")
  }

  "Essentials.Uuid" should "match valid UUIDs" in {
    val uuid = Essentials.Uuid()
    uuid.matches("550e8400-e29b-41d4-a716-446655440000") shouldBe true
    uuid.matches("550e8400-e29b-41d4-a716-44665544000") shouldBe false
  }

  it should "find UUIDs in a text, but not parts of longer values" in {
    val uuid = "550e8400-e29b-41d4-a716-446655440000"
    shouldFind(Essentials.Uuid())(s"order-$uuid.txt, user_$uuid" -> List(uuid, uuid))
    shouldFindNothing(Essentials.Uuid())(s"a$uuid", s"${uuid}0", s"x$uuid", s"${uuid}x")
  }

  /** The default and the extensible version of each pattern, with a valid value. */
  private val examples: List[(Pregex, Pregex, String)] = List(
    (Essentials.IPv4(), Essentials.IPv4(isExtensible = true), "127.0.0.1"),
    (Essentials.HttpUrl(), Essentials.HttpUrl(isExtensible = true), "https://www.google.com"),
    (Essentials.HttpUrl(), Essentials.HttpUrl(isExtensible = true), "google.com:8080/a.?b"),
    (Essentials.Email(), Essentials.Email(isExtensible = true), "a.test@example.com"),
    (Essentials.HexColor(), Essentials.HexColor(isExtensible = true), "#abc"),
    (Essentials.HexColor(), Essentials.HexColor(isExtensible = true), "#AABBCC"),
    (Essentials.Date(), Essentials.Date(isExtensible = true), "2024-03-21"),
    (Essentials.Time(), Essentials.Time(isExtensible = true), "12:34"),
    (Essentials.Time(includeSeconds = true), Essentials.Time(includeSeconds = true, isExtensible = true), "12:34:56"),
    (Essentials.Uuid(), Essentials.Uuid(isExtensible = true), "550e8400-e29b-41d4-a716-446655440000")
  )

  "All essentials" should "not accept a trailing newline, but find the value before it" in {
    examples.foreach { case (pattern, _, value) =>
      pattern.matches(value) shouldBe true
      pattern.matches(value + "\n") shouldBe false
      pattern.findAllIn(value + "\n") shouldBe List(value)
    }
  }

  it should "match the same values as an extensible pattern that has to match the whole input" in {
    val char = Gen.oneOf("0129aAfz.-:/@#_ \n'!\u00FC\u662F".toSeq)
    def changed(value: String): Gen[String] = for {
      i <- Gen.choose(0, value.length)
      removed <- Gen.choose(0, 1)
      added <- Gen.stringOf(char).map(_.take(1))
    } yield value.take(i) + added + value.drop(i + removed)
    val input = for {
      (pattern, extensible, value) <- Gen.oneOf(examples)
      once <- changed(value)
      text <- Gen.oneOf(Gen.const(once), changed(once))
    } yield (pattern, InputStart + extensible + InputEnd, text)
    forAll(input, minSuccessful(20000)) { case (pattern, wholeInput, text) =>
      val isValid = wholeInput.findIn(text).isDefined
      pattern.matches(text) shouldBe isValid
      // A valid value is also found as a whole within a text
      if (isValid) pattern.findAllIn(s"see $text for more") shouldBe List(text) else succeed
    }
  }
}

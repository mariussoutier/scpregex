package com.mariussoutier.scpregex.core

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class WordleSpec extends AnyFlatSpec with Matchers {

  /**
   * Solve Wordle using PRegEx logic.
   *
   * @param green Maps 1-based position to the known letter.
   * @param yellow Maps 1-based position to letters known to be in the word but NOT at this position.
   * @param gray Letters known not to be in the word.
   * @param dictionary List of 5-letter words to search from.
   * @return List of matching words.
   */
  def solveWordle(
      green: Map[Int, Char],
      yellow: Map[Int, List[Char]],
      gray: List[Char],
      dictionary: List[String]
  ): List[String] = {

    // 1. Ensure all yellow letters are present somewhere in the word.
    // We collect all unique yellow letters.
    val yellowLetters = yellow.values.flatten.toSet

    // For each yellow letter, add a lookahead assertion:
    // "somewhere in the next 5 uppercase letters, this letter exists"
    // example uses (?=[A-Z]{,4}LETTER)
    val wordle: Pregex = yellowLetters.toList.sorted.foldLeft(Pregex("")) { (acc, letter) =>
      val lookahead = (AnyUppercaseLetter.atMost(4) + letter.toString).group
      acc.followedBy(lookahead)
    }

    // 2. Build the 5-letter pattern
    val mainPattern: Pregex = (1 to 5).foldLeft(Pregex("")) { (acc, i) =>
      if (green.contains(i)) {
        acc + green(i).toString
      } else {
        // Exclude gray letters, and yellow letters ruled out for this position.
        val excludedAtThisPos = (gray ++ green.values ++ yellow.getOrElse(i, Nil)).toSet
        acc + AnyButFrom(excludedAtThisPos.mkString)
      }
    }

    val finalPattern = wordle + mainPattern

    // Match against the dictionary.
    // Since dictionary is a list of words, we can just use pattern.matches(word)
    dictionary.filter(word => finalPattern.matches(word.toUpperCase))
  }

  "Wordle solver" should "find the correct word based on provided hints" in {
    // Example from the description:
    // Green: {4: 'T'}
    // Yellow: {1: ['A', 'R'], 3: ['P']}
    // Gray: ['L', 'I', 'S', 'E', 'N', 'O', 'U', 'C', 'H']

    val green = Map(4 -> 'T')
    val yellow = Map(1 -> List('A', 'R'), 3 -> List('P'))
    val gray = List('L', 'I', 'S', 'E', 'N', 'O', 'U', 'C', 'H')

    val dictionary = List(
      "ADAPT",
      "ABORT",
      "ADOPT",
      "PARTY",
      "CHART",
      "STARE",
      "LIGHT",
      "TREAT"
    )

    val results = solveWordle(green, yellow, gray, dictionary)

    // Let's trace:
    // Yellow letters: A, R, P
    // Lookaheads: (?=[A-Z]{0,4}A), (?=[A-Z]{0,4}P), (?=[A-Z]{0,4}R)
    // Pos 1: Not green. Exclude {L,I,S,E,N,O,U,C,H, T, A, R} -> [B-DF-GK-MP-QSV-Z]
    // Pos 2: Not green. Exclude {L,I,S,E,N,O,U,C,H, T} -> [A-DF-GK-MP-QSV-Z]
    // Pos 3: Not green. Exclude {L,I,S,E,N,O,U,C,H, T, P} -> [A-DF-GK-MP-QSV-Z]
    // Pos 4: Green 'T'
    // Pos 5: Not green. Exclude {L,I,S,E,N,O,U,C,H, T} -> [A-DF-GK-MP-QSV-Z]

    // Candidates:
    // ADAPT: Pos 1 'A' is excluded.
    // ABORT: Has A, R. Missing P.
    // ADOPT: Has A, P. Missing R.
    // PARTY: Pos 4 is 'T'. Has A, R, P.
    //   Pos 1 'P' (not in excluded {L,I,S,E,N,O,U,C,H, T, A, R}) - OK
    //   Pos 2 'A' (not in excluded {L,I,S,E,N,O,U,C,H, T}) - OK
    //   Pos 3 'R' (not in excluded {L,I,S,E,N,O,U,C,H, T, P}) - OK
    //   Pos 4 'T' - OK
    //   Pos 5 'Y' (not in excluded {L,I,S,E,N,O,U,C,H, T}) - OK
    //   All yellow letters A, R, P are present.
    // CHART: Missing P.
    // STARE: Missing P, Pos 4 not T.

    results shouldBe List("PARTY")
  }
}

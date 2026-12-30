* Project is cross-built in Scala 2.13 and Scala 3 LTS (currently 3.9)
* Use idiomatic, functional Scala-style code
* **Avoid** using `var` or mutable data structures
* don't use getters
* Add all new features to CHANGELOG.md
* Check ROADMAP.md before you suggest or add a feature. Add postponed ideas and rejected features there, with the reason, and remove ideas once they are implemented
* Before adding a workaround, a new abstraction or an API parameter, propose it first: the problem and how common it is, the options including "document it", and the cost of each. Wait for a decision
* Every new combinator needs a property test. Add it to `PregexGenerators` and `ReferenceMatcher` if possible
* Every bug fix starts with a test that fails without the fix
* Don't weaken or delete a test to make it pass. Say so if a test itself is wrong
* Run `sbt +test` before finishing. Run `sbt stryker` too after changing the main code, and add tests for new surviving mutants, unless they only affect error messages or don't change what the regex matches
* Run `sbt "scalafixAll; scalafmtAll; scalafmtSbt"` before finishing. Don't change the rules in `.scalafix.conf`, `.scalafmt.conf`, `stryker4s.conf` or the CI workflow to make a check pass
* Compiler warnings are errors. Fix the cause instead of suppressing them

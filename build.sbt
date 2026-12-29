val scala213 = "2.13.18"
val scala3 = "3.9.0"

lazy val root = (project in file("."))
  .settings(
    name := "scpregex",
    organization := "com.mariussoutier",
    version := "2.1.0",
    crossScalaVersions := Seq(scala213, scala3),
    scalaVersion := scala3,
    scalacOptions += {
      // Lets Scala 2.13 accept Scala 3 syntax such as `patterns*` and `String & Singleton`
      if (scalaVersion.value.startsWith("2.")) "-Xsource:3"
      // Rejects `f(1, 2)` if `f` expects a tuple. Scala 2.13 already does this with the flags of sbt-tpolecat.
      else "-language:noAutoTupling"
    },
    // The oldest supported JDK. Also rejects APIs that were added later.
    scalacOptions += "-release:17",
    // sbt-tpolecat enables strict warnings and turns them into errors. ScalaTest assertions return a value, which this
    // warning would report for all but the last one in a test.
    Test / tpolecatExcludeOptions += org.typelevel.scalacoptions.ScalacOptions.warnNonUnitStatement,
    // Some Scalafix rules need information from the compiler
    semanticdbEnabled := true,
    semanticdbVersion := scalafixSemanticdb.revision,
    libraryDependencies ++= Seq(
      "org.scalatest" %% "scalatest" % "3.2.20" % Test,
      "org.scalatestplus" %% "scalacheck-1-19" % "3.2.20.0" % Test
    ),
    description := "A human-readable regular expression library for Scala, ported from PRegEx.",
    licenses := List("MIT" -> uri("https://opensource.org/licenses/MIT")),
    homepage := Some(uri("https://github.com/mariussoutier/scpregex")),
    scmInfo := Some(
      ScmInfo(
        uri("https://github.com/mariussoutier/scpregex"),
        "scm:git:https://github.com/mariussoutier/scpregex.git",
        "scm:git:git@github.com:mariussoutier/scpregex.git"
      )
    ),
    developers := List(
      Developer(
        "mariussoutier",
        "Marius Soutier",
        "248811+mariussoutier@users.noreply.github.com",
        uri("https://github.com/mariussoutier")
      )
    ),
    versionScheme := Some("early-semver")
  )

val scala213 = "2.13.18"
val scala3 = "3.3.9"

// Stryker4s needs Scala 3.9 or 2.13. The sources are the same for all versions, so 2.13 is enough.
addCommandAlias("mutationTest", s"++$scala213; stryker; ++$scala3")

lazy val root = (project in file("."))
  .settings(
    name := "scpregex",
    organization := "com.mariussoutier",
    version := "2.0.0",
    crossScalaVersions := Seq(scala213, scala3),
    scalaVersion := scala3,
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

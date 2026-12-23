val scala213 = "2.13.18"
val scala3 = "3.3.7"

lazy val root = (project in file("."))
  .settings(
    name := "scpregex",
    organization := "com.mariussoutier",
    version := "1.1.2",
    crossScalaVersions := Seq(scala213, scala3),
    scalaVersion := scala3,
    libraryDependencies ++= Seq(
      "org.scalatest" %% "scalatest" % "3.2.20" % Test
    ),
    description := "A human-readable regular expression library for Scala, ported from PRegEx.",
    licenses := List("MIT" -> url("https://opensource.org/licenses/MIT")),
    homepage := Some(url("https://github.com/mariussoutier/scpregex")),
    scmInfo := Some(
      ScmInfo(
        url("https://github.com/mariussoutier/scpregex"),
        "scm:git:https://github.com/mariussoutier/scpregex.git",
        "scm:git:git@github.com:mariussoutier/scpregex.git"
      )
    ),
    developers := List(
      Developer(
        "mariussoutier",
        "Marius Soutier",
        "248811+mariussoutier@users.noreply.github.com",
        url("https://github.com/mariussoutier")
      )
    ),
    versionScheme := Some("early-semver")
  )

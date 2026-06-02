val scala213 = "2.13.18"
val scala3 = "3.3.7"

lazy val root = (project in file("."))
  .settings(
    name := "scpregex",
    organization := "com.mariussoutier",
    version := "1.1.0",
    crossScalaVersions := Seq(scala213, scala3),
    scalaVersion := scala3,
    libraryDependencies ++= Seq(
      "org.scalatest" %% "scalatest" % "3.2.20" % Test
    ),
    description := "A human-readable regular expression library for Scala, ported from PRegEx.",
    licenses := List("MIT" -> url("https://opensource.org/licenses/MIT")),
    homepage := Some(url("https://codeberg.org/mariussoutier/scpregex")),
    scmInfo := Some(
      ScmInfo(
        url("https://codeberg.org/mariussoutier/scpregex"),
        "scm:git:https://codeberg.org/mariussoutier/scpregex.git"
      )
    )
  )

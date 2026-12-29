// Releasing to Maven Central
//
//   1. Set the version in build.sbt and README.md, date the entry in CHANGELOG.md, commit
//   2. Unlock the GPG key (cached for about 10 minutes), outside the sbt shell:
//        export GPG_TTY=$(tty)
//        echo test | gpg --clearsign
//   3. sbt releaseUpload     checks, tests, signs and uploads both Scala versions
//   4. On https://central.sonatype.com under Deployments: wait for validation, check, press Publish.
//      This is permanent, a released version can't be changed or deleted.
//   5. sbt releaseTag        once the release is on Maven Central: tags it and pushes main and the tag
//
// One-time setup
//   - Namespace com.mariussoutier is verified on https://central.sonatype.com
//   - Portal user token in ~/.sbt/1.0/sonatype.credentials (host=central.sonatype.com, user=, password=)
//   - GPG key 59CAC60BE8B031574EE47AB20096CA1A6DF74AA0, expires 2028-12-22. To extend it:
//       gpg --quick-set-expire 59CAC60BE8B031574EE47AB20096CA1A6DF74AA0 2y
//       gpg --keyserver keyserver.ubuntu.com --send-keys 59CAC60BE8B031574EE47AB20096CA1A6DF74AA0

import scala.sys.process.{Process, ProcessLogger}

publishMavenStyle := true
publishTo := localStaging.value
pomIncludeRepository := { _ => false }

val centralCredentials = Path.userHome / ".sbt" / "1.0" / "sonatype.credentials"
credentials ++= (if (centralCredentials.exists) Seq(Credentials(centralCredentials)) else Nil)

lazy val releaseCheckSources = taskKey[Unit]("Checks that git, README and changelog are ready for this version")
lazy val releaseCheck = taskKey[Unit]("Checks everything needed before signing and uploading")
lazy val releaseCleanStaging = taskKey[Unit]("Deletes previously staged artifacts")
lazy val releaseCheckStaging = taskKey[Unit]("Checks that all artifacts are staged and signed")
lazy val releaseTag = taskKey[Unit]("Tags a version that is on Maven Central and pushes main and the tag")

def require(ok: Boolean, message: => String): Unit = if (!ok) throw new MessageOnlyException(message)

releaseCheckSources := Def.uncached({
  val base = baseDirectory.value
  val v = version.value
  def git(args: String*) = Process("git" +: args, base).!!.trim
  require(!isSnapshot.value, s"$v is a snapshot version")
  require(git("branch", "--show-current") == "main", "Not on branch main")
  require(git("status", "--porcelain").isEmpty, "There are uncommitted changes")
  require(git("tag", "--list", s"v$v").isEmpty, s"Tag v$v already exists")
  require(IO.read(base / "CHANGELOG.md").contains(s"## [$v] - "), s"CHANGELOG.md has no dated entry for $v")
  require(IO.read(base / "README.md").contains(s""""${name.value}" % "$v""""), s"README.md does not mention version $v")
})

releaseCheck := Def.uncached({
  releaseCheckSources.value
  require(centralCredentials.exists, s"$centralCredentials is missing")
  // Fails instead of asking for the passphrase, so a locked key is noticed before the tests run
  val sign = Process(Seq(
    "gpg",
    "--batch",
    "--pinentry-mode",
    "error",
    "--output",
    "-",
    "--detach-sign",
    (baseDirectory.value / "build.sbt").getPath
  ))
  require(sign.!(ProcessLogger(_ => ())) == 0, "The GPG key is locked, see step 2 in publish.sbt")
})

releaseCleanStaging := Def.uncached(IO.delete(baseDirectory.value / "target" / "sona-staging"))

releaseCheckStaging := Def.uncached({
  val v = version.value
  val staged = (baseDirectory.value / "target" / "sona-staging" ** "*").get().filter(_.isFile).map(_.getName).toSet
  val expected = for {
    scala <- crossScalaVersions.value
    artifact = s"${name.value}_${CrossVersion.binaryScalaVersion(scala)}-$v"
    suffix <- Seq(".pom", ".jar", "-sources.jar", "-javadoc.jar")
    signature <- Seq("", ".asc")
  } yield artifact + suffix + signature
  val missing = expected.filterNot(staged)
  require(missing.isEmpty, s"Not staged: ${missing.mkString(", ")}")
  streams.value.log.info(s"All ${expected.size} artifacts and signatures are staged")
})

releaseTag := Def.uncached({
  releaseCheckSources.value
  val base = baseDirectory.value
  val v = version.value
  crossScalaVersions.value.foreach { scala =>
    val artifact = s"${name.value}_${CrossVersion.binaryScalaVersion(scala)}"
    val pom = s"https://repo1.maven.org/maven2/${organization.value.replace('.', '/')}/$artifact/$v/$artifact-$v.pom"
    val status = uri(pom).toURL.openConnection.asInstanceOf[java.net.HttpURLConnection].getResponseCode
    require(status == 200, s"$artifact $v is not on Maven Central yet (HTTP $status)")
  }
  def git(args: String*) = require(Process("git" +: args, base).! == 0, s"git ${args.mkString(" ")} failed")
  git("tag", "-a", s"v$v", "-m", s"v$v")
  git("push", "origin", "main", s"v$v")
})

addCommandAlias(
  "releaseUpload",
  "releaseCheck; +testFull; releaseCleanStaging; +publishSigned; releaseCheckStaging; sonaUpload"
)

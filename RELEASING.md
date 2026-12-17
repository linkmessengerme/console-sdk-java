# Releasing

Use `Link Messenger <dev@linkmessenger.me>` for Git authors, committers and
taggers. Publish through the Link Messenger account or GitHub Actions. Review
source, history and built archives for personal names, paths and credentials.

1. Update the version in `pom.xml` and `LinkClient.VERSION` (the User-Agent);
   date the changelog.
2. Run the release checks on JDK 17 and JDK 21:

```sh
mvn -B verify
```

   This runs the tests, compiles with `-Xlint:all -Werror`, builds javadoc with
   doclint and fails on any checkstyle violation.
3. Install the built jar in a clean consumer project (`mvn -B install`, then a
   fresh Maven or Gradle project depending on `me.linkmessenger:link-console-sdk`)
   and verify its API from Java and Kotlin.
4. Commit the reviewed changes on a release branch and publish them to `main`.
   Create an annotated version tag (`v0.5.0`) and a GitHub release. Existing tags
   are never moved.
5. Publish to Maven Central (below), then verify the version resolves from
   Maven Central in a clean project.

## Maven Central

Publishing goes through the Central Publisher Portal (central.sonatype.com).

- The `me.linkmessenger` namespace must be verified for the Link Messenger
  account (DNS TXT record on `linkmessenger.me`) before the first release.
- Central requires sources, javadoc and GPG signatures for every artifact. The
  build already attaches `-sources.jar` and `-javadoc.jar`. Add signing
  (`maven-gpg-plugin`) and the upload (`central-publishing-maven-plugin`) in a
  `release` profile or in the publishing workflow; use a Link Messenger GPG key
  whose public key is on a public keyserver.
- Supply credentials only through the publishing process: the Central user
  token, the GPG private key and its passphrase come from CI secrets or
  environment variables (for example a generated `settings.xml` server entry
  that reads `${env.CENTRAL_TOKEN_USERNAME}` / `${env.CENTRAL_TOKEN_PASSWORD}`,
  and `MAVEN_GPG_PASSPHRASE`). Never commit them or put them in `pom.xml`.
- Published versions are immutable. Never try to overwrite or re-release a
  version; fix forward with a new version.

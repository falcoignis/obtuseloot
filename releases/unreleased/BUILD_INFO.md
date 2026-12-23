# Build info: 0.10.0 (draft, not released)

- **Build:** `mvn -B -ntp clean package -Pfull`, which runs every test
- **File:** `target/ObtuseLoot-0.10.0-dev.jar`
- **Java:** 25, to build and to run
- **API:** `org.purpurmc.purpur:purpur-api:26.2.build.2633-stable`
- **Checksum:** `release.yml` builds the published jar from the tag and publishes its SHA-256 next to it. A local build is
  not the published file.

To release, once the owner approves: set the version in `pom.xml`, `plugin.yml` and `config.yml`, move both files here to
`releases/v<version>/`, merge to `main`, then push the tag `v<version>`. The workflow stops if the tag, `pom.xml` and `plugin.yml`
disagree or these release notes are missing. A version with a `-` in it is published as a pre-release.

# Build info: v0.10.0-alpha

- **Build:** `mvn -B -ntp clean package -Pfull`, which runs every test
- **File:** `target/ObtuseLoot-0.10.0-alpha.jar`
- **Java:** 25, to build and to run
- **API:** `org.purpurmc.purpur:purpur-api:26.2.build.2633-stable`
- **Checksum:** `release.yml` builds the published jar from the tag and publishes its SHA-256 next to it. A local build is
  not the published file.

To release: merge to `main`, then push the tag `v0.10.0-alpha`. The workflow stops if the tag, `pom.xml` and `plugin.yml`
disagree or these release notes are missing. A version with a `-` in it is published as a pre-release.

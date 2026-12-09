# AGENTS.md

Conventions for anyone (human or AI agent) working in this repository. They are project-wide and
committed on purpose: follow them for every change.

quarkus-tandem is the Quarkus extension for [Tandem](https://github.com/alirux/tandem-transactional-outbox-kafka),
a transactional outbox library. It is **write side only** (`quarkus-tandem-producer`, a runtime and a
deployment module): the application inserts outbox rows in its own transaction, and the relay runs outside
it as the `tandem-relay` image, against the same database.

## Where the design lives

The design is in the Tandem repository, next to the library's:
[HLD-quarkus.md](https://github.com/alirux/tandem-transactional-outbox-kafka/blob/main/docs/HLD-quarkus.md) and
[LLD-quarkus.md](https://github.com/alirux/tandem-transactional-outbox-kafka/blob/main/docs/LLD-quarkus.md).
Section references in code and tests (`HLD-quarkus §5.2`, `LLD-quarkus §13.3`) point there. **A design change
lands there first, then here.** This repository holds the code and the user guide (`docs/`).

## Design rules

- **Write side only.** No relay, no Admin API, no Kafka client in the application (HLD-quarkus §1, §9).
- **Minimal client footprint** (Tandem HLD §1.3): the extension never brings the Kafka client, the
  CloudEvents SDK, or a JSON binding the application did not already choose. An optional integration
  (Jackson, OpenTelemetry, a migration tool) is used when present, never required.
  `integration-tests-minimal` proves it: keep it on the extension and the PostgreSQL driver only.
- **Built on the published library as it is.** The extension uses `tandem-core` and `tandem-jdbc` by
  published coordinate and asks no change of the schema, the relay, the published message or the library's
  API (HLD-quarkus §2). If something seems to need one, stop and raise it: it belongs in the Tandem repository.
- **The application owns its migrations.** The extension never applies the schema, in production or in dev
  mode (HLD-quarkus §6.3).
- **One configuration contract:** the `tandem.*` keys, with the meaning and defaults the Spring modules and
  the relay image already give them (HLD-quarkus §6). The javadoc of a config mapping method becomes the
  key's description in the generated reference, so write it for an operator, not for a Java reader.

## Versions, lines and the Tandem floor

- `main`: Quarkus 3.40 LTS (minimum 3.40.0), Java 17. `maven.compiler.release` overrides
  quarkiverse-parent's 21 on purpose. A `quarkus-4` branch (Java 21, Jackson 3) comes after the first
  release and then becomes `main` (HLD-quarkus §8).
- `tandem.version` in the root `pom.xml` is the **floor**: the oldest Tandem release the extension supports,
  resolved from Maven Central. CI also builds on the latest Tandem release (`latest-tandem` job). Raising the
  floor is a minor version of the extension, never a patch, and its release notes state it.
- The extension's semver covers its public types, the configuration keys, the Tandem floor and the Quarkus
  lines it supports (HLD-quarkus §7). Build steps and generated code are not part of it.

### When the floor brings a new Tandem schema version

The tests keep **verbatim copies** of Tandem's schema files for the Flyway route. A new schema version
`v<n>` is added everywhere in the same change:

| Place | What to do |
|---|---|
| `deployment/src/test/resources/db/flyway` | Copy `schema/postgres/changelog/v<n>-*.sql` from the Tandem tag, unchanged, as the next Tandem migration, before the application's own one (`TestApps.FLYWAY_MIGRATIONS`). |
| `deployment/src/test/resources/db/upgrade/flyway` | Shift the "before" state to `v<n-1>` plus the application's later migration, copy `v<n>` as the last migration, move `BEFORE_THE_UPGRADE` in `FlywayUpgradeTest`. |
| `deployment/src/test/resources/db/upgrade/liquibase-before.xml` | Include every version up to `v<n-1>`. |
| `OutboxRows.FLOOR_LAST_SCHEMA_*` | The new file name, and an object the new version creates or drops. |
| `RelayTopology.SCHEMA_FILES`, `TandemSchemaDatabase.SCHEMA_FILES` | Append the new file. |
| `tandem-relay.image.tag` in `integration-tests-e2e/pom.xml` | A relay release that reads the new schema. |

A copied file is never edited: an operator's migration history records its checksum.

## Testing

Tandem's test rules apply (LLD-quarkus §13):

1. **BDD method names** `GIVEN_..._WHEN_..._THEN_...`, markers upper case, the rest snake_case, **in the
   use case's business terms**, never Java method or class names.
2. **No mocks of any kind.** A real PostgreSQL (Dev Services or Testcontainers), real collaborators.
   Refactoring production code to make it testable without a mock is allowed.
3. **Test behaviours, not coverage.** A test that restates the implementation, tests the obvious, or only
   raises a number is wrong: don't write it, delete it if it exists.
4. **No fragile hardcoded strings:** format field names through constants, pass-through values asserted
   against the input object, test data used as both input and lookup key extracted into a named constant.
   Keep a literal only for a genuine transform output.
5. Every database is `postgres:18`, one constant per test module (`POSTGRES_IMAGE`), and Dev Services are
   pinned to it.

Where each kind of test runs (LLD-quarkus §13.1): `deployment` (`QuarkusExtensionTest`, JVM only, build-time
and configuration scenarios), `integration-tests` (`*Test` on the JVM, the same scenarios as `*IT` in native
mode), `integration-tests-minimal` (no optional integration, JVM and native), `integration-tests-e2e` (the
`tandem-relay` image and Kafka, JVM only). All of them need Docker.

Commands:

- `mvn verify`: the whole build, all modules, JVM. It also formats the code (Quarkus formatter and import
  sorter); commit the formatted files. CI builds with `-Dno-format`, which fails on unformatted code.
- `mvn verify -Dnative -Dquarkus.native.container-build=true`: the native tests, slow; CI runs them on every
  pull request.

## Logging

JBoss Logging (`org.jboss.logging.Logger`), already on every Quarkus classpath; the extension ships no
logging configuration (LLD-quarkus §11.3). Tandem's message rules apply: pass the `Throwable`, never only its
message; fixed text first, then a flat `name:value` tail (`Tandem outbox open for writes dataSource:<name>,
bucketCount:<n>`); level by frequency (once per start `INFO`, never anything per insert); never log payloads,
headers, credentials or bound SQL values; every message starts with a capital letter. Exceptions are thrown,
not logged and rethrown. A new message goes in the catalogue of LLD-quarkus §11.

## Javadoc

Every public type gets a javadoc comment: what it is and, where useful, the HLD/LLD section it implements.
No javadoc on self-explanatory members. Every public interface states its kind: **SPI** (the application
implements it, so a new method is always `default`) or **Provided** (the extension implements it, so a minor
may add abstract methods); copy the closing paragraph of `OutboxCollector`.

## Git and pull requests

- `main` is protected: every change goes through a pull request. Never push to `main`, never force push
  anything but your own pull request branch. Branches are named `<type>/<description>`.
- Pull requests are merged by a maintainer, usually with "Rebase and merge"; no auto-merge.
- **Commits by another contributor are never rewritten** (no squash, amend or rebase of them).
- **Commit subject:** Conventional Commits, `<type>: <description>`, no scope (the repository is one
  extension). `type` is one of `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `build`, `ci`.
  Description imperative, lower case first letter, no trailing period, the whole subject at most 100
  characters. A breaking change takes `!` before the colon.
- **Commit body:** what changed and why, in a few lines at most. No implementation detail (the diff says
  it), no chronicle of dead ends, no commentary on the previous state.
- No AI attribution in commits or pull requests (no "Generated with" line, no AI `Co-Authored-By`). A human
  who contributed to the change gets a `Co-Authored-By` trailer.
- **Before every commit:** `mvn verify` green, and the docs (`docs/`, `README.md`, `AGENTS.md`) consistent with
  the change, updated in the same commit.

## Releases (hard rule)

The repository uses the standard Quarkiverse release flow: `release-prepare.yml` runs when a merged pull
request touches `.github/project.yml`, and `release-perform.yml` runs on **any** tag push and deploys to Maven
Central. A careless change releases by accident.

- Touch `.github/project.yml` **only** in a dedicated "Release X.Y.Z" pull request that changes nothing
  else, opened or approved by a maintainer. A pull request showing a **Pre-Release** check is a release pull
  request: stop and ask.
- **Never push a tag.** Never start a release without a maintainer's explicit yes for that release.
- A release raising the Tandem floor or the minimum Quarkus version is a minor version at least, and its
  notes say so.

## Public content

Issues, pull requests, comments and docs are in plain English. Do not name or compare competing projects.
The one exception is `quarkiverse/quarkus-messaging-outbox`, which may be named in a neutral "which one to
choose" section shared with its maintainers, never as "better than".

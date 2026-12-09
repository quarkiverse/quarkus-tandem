<div align="center">

<img src="docs/modules/ROOT/assets/images/tandem-logo.svg" alt="Tandem logo" height="70" />
<img src="https://raw.githubusercontent.com/quarkiverse/.github/main/assets/images/plus-sign.svg" alt="Plus sign" height="70" />
<img src="https://raw.githubusercontent.com/quarkiverse/.github/main/assets/images/quarkus.svg" alt="Quarkus logo" height="70" />
<img src="docs/modules/ROOT/assets/images/arrow-sign.svg" alt="Arrow" height="70" />
<img src="docs/modules/ROOT/assets/images/quarkiverse-tandem-logo.svg" alt="Quarkus Tandem logo" height="70" />

# Quarkus Tandem

[![Build](https://github.com/quarkiverse/quarkus-tandem/actions/workflows/build.yml/badge.svg)](https://github.com/quarkiverse/quarkus-tandem/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg?style=flat-square)](LICENSE)
[![Quarkus](https://img.shields.io/badge/Quarkus-3.40%20LTS-4695eb.svg?style=flat-square&logo=quarkus)](https://quarkus.io)
[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg?style=flat-square)](#)

</div>

A Quarkus extension for [Tandem](https://tandem.codingful.com), the transactional outbox library: reliable,
ordered event delivery from your database to Kafka, with no CDC infrastructure.

The extension writes your events to the Tandem outbox in the same JTA transaction as the business change, so
they commit or roll back together. The `tandem-relay` image, deployed beside your service against the same
database, publishes them in order per aggregate. The extension never brings the Kafka client into your
application.

**Status:** not released yet. The first release targets Quarkus 3.40 LTS and Java 17, and follows Tandem 1.0.0
on Maven Central.

## Documentation

- The guide: [docs/modules/ROOT/pages/index.adoc](docs/modules/ROOT/pages/index.adoc), published at
  <https://docs.quarkiverse.io/quarkus-tandem/dev/> once released.
- The design: [HLD-quarkus](https://github.com/alirux/tandem-transactional-outbox-kafka/blob/main/docs/HLD-quarkus.md)
  and [LLD-quarkus](https://github.com/alirux/tandem-transactional-outbox-kafka/blob/main/docs/LLD-quarkus.md),
  in the Tandem repository.

## Building

```bash
mvn verify
```

The integration tests need Docker, for PostgreSQL, Kafka and the relay image.

## License

[Apache License 2.0](LICENSE)

# 1. Kotlin everywhere, organised by feature

## Context

One person maintains an Android app, a web app and a server that share many rules, for example when gear has to be
checked. Offline work requires those rules on the phone as well as on the server.

## Decision

Kotlin Multiplatform with Compose for both apps and Ktor for the server. Code is grouped by feature ("slice") inside a
few Gradle modules. `contract` holds the records and rules of all slices. ArchUnit tests enforce the boundaries:

- `core` knows no slice, and `contract` knows neither client nor server code.
- Slices in `client` and `server` use each other only through their `api` package.
- A contract is the public part of its slice, so contracts may use each other. The allowed connections are listed in
  the `ArchitectureSpec` of the module. `inventory` and `gearconfig` need each other: a check date depends on the
  material, and a checklist question belongs to a category.

## Consequences

- A rule is written and tested once.
- Compose for the web is still in beta. Screens stay thin, so they could be replaced without touching the rest.
- All versions of the build toolchain have to fit together and are updated as one set.

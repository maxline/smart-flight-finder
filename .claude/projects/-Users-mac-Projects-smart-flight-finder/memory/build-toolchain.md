---
name: build-toolchain
description: Build requires JDK 21; JDK 25 breaks Lombok, and one Spring test fails under the sandbox
metadata:
  type: project
---

The project pins `java.version=21` with Lombok `1.18.36` (pom.xml).

- Build with **JDK 21**. On JDK 25, Lombok 1.18.36 silently fails annotation
  processing, so every `@Data`/`@Builder` getter/builder reports "cannot find
  symbol". Updating Lombok to 1.18.42 is open question Q30 (out of scope).
- `FlightScannerApplicationTests.contextLoads` fails in this sandbox with
  "Could not initialize plugin: org.mockito.plugins.MockMaker" — ByteBuddy
  can't self-attach to the JVM here. It is pre-existing and environmental, not
  a code bug; the other ~29 tests pass.
- In this sandbox, `~/.m2` is unreadable and `/tmp` is blocked. Use
  `-Dmaven.repo.local=$HOME/.m2/repository` (sandbox HOME) and keep temp files
  under the project `target/` directory.

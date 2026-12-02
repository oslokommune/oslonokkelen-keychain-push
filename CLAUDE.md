# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Client libraries and a test CLI for Oslonøkkelen's keychain push API, which lets third party systems give people (identified by phone number) access to doors. Two API versions live side by side:

- **v2**: protobuf over HTTP (`keychain-push-v2.proto`), authenticated with an api secret.
- **v3**: JSON under `/api/push/v3/systems/{systemId}`, authenticated with an API client id + secret (`X-Client-Id` / `X-Client-Secret` headers).

Libraries are published through JitPack.

## Commands

```bash
./gradlew test                                             # all tests (what CI runs)
./gradlew :oslonokkelen-keychain-push-client-v3:test       # one module
./gradlew :oslonokkelen-keychain-push-cli:test --tests '*DateTimeParserTest'   # one test class
./gradlew ktlintCheck                                      # lint; ktlintFormat to fix
./gradlew addKtlintFormatGitPreCommitHook                  # install the formatting pre-commit hook
./gradlew :oslonokkelen-keychain-push-cli:shadowJar        # build the CLI jar, then run it with ./keychain-pusher
./gradlew :oslonokkelen-keychain-push-docs:asciidoctor     # render docs to ./docs (needs graphviz, seqdiag3, blockdiag3, svgbob_cli on PATH)
```

The JDK version comes from `.sdkmanrc` (read by the build, CI, and JitPack); bytecode targets Java 21 regardless.

## Architecture

Gradle multi-module build. Shared configuration lives in convention plugins under `build-logic/src/main/kotlin/` (`keychain-push.java-base`, `.kotlin-library`, `.protobuf`, `.publishing`); modules apply these instead of configuring things themselves. Dependency versions are in `gradle/libs.versions.toml`, and modules reference each other via type-safe accessors (`projects.oslonokkelenKeychainPushClient`).

Each API version is split into an HTTP-client-agnostic module and a Ktor implementation:

- `-protobuf` → `-client` (v2 domain types, `OslonokkelenPushClient` interface, `ProtoMarshaller`) → `-client-ktor`
- `-client-v3` (request/answer types, `PushV3Json`, `OslonokkelenPushV3Client` interface) → `-client-v3-ktor`

v3 answers must be read tolerantly, the way integrators are asked to: `PushV3Json` ignores unknown properties, and unknown enum values (member status, event type, error code) decode to `UNKNOWN`. Keep that property when adding types.

Publishable modules list `id("maven-publish")` in their own plugins block alongside `keychain-push.publishing`, otherwise JitPack injects its own copy.

### CLI (`oslonokkelen-keychain-push-cli`)

Clikt app (`keychain-pusher`) wired together in `KeychainPushCli.kt`. Config is a YAML file at `~/.config/oslonokkelen/keychain-pusher.yaml` holding profiles; a profile can have v3 credentials, a v2 api secret, or both.

- `CliService.activeSession(api)` resolves the active profile and API version (v3 if the profile has an API client, unless `--api v2` is given). Commands then branch on `session.apiVersion` and call `withV2Client` / `withV3Client`, which also turn client/network exceptions into `CliException` messages.
- `push` reads a single YAML format (`ListFile`, see `sample-list.yaml`) that is the v3 `PUT /lists/{id}` body plus `id`; `ListFile.toV2()` / `toV3()` convert it for each API.
- `edit` is the interactive way to change the members of a list: it starts from a `ListFile`, a new list, or (`--list`) the list as backend holds it, runs `MemberMenu` over a `ListEditor` (pure state and diff, no I/O), then offers to save and push. Questions go through `Prompter` so the menu is tested with scripted answers. Both `push` and `edit` push through `CliService.pushList`. `edit` and `report` keep their files in `./data` by default (`DataFolder`; git-ignored, since lists and reports hold phone numbers): a bare name given to `edit` is `data/<name>.yaml`.
- `report` writes one html file. `fetchReport` reads everything, `ReportInsight` / `ListInsight` work out what to say about it (access state, findings, time windows; pure, so that is where the logic is tested), and `HtmlReport` renders it with the stylesheet and script in `ReportAssets.kt`. An event is shown by its `type` and `member`, never by what its title says: the icon per type is in the stylesheet (`.ev-<type>`), and its label in `ReportInsights.kt`. `SampleReportTest` writes a report of made-up data to `build/sample-report/` to look at without a backend. The system and each list link to Keystudio (`KeystudioLinks`, paths as in backend's `ExternalUriGenerator`): prod's Keystudio for a profile in prod, otherwise only with `--keystudio-uri`.
- Tab completion: `./install-zsh-completion` generates a static zsh script (re-run after adding commands/options). Profile and list ids complete from plain-text files in `~/.config/oslonokkelen/keychain-pusher-completion/` maintained by `CompletionLists`, so completion never starts a JVM; commands that learn about list ids (`lists`, `push`, `delete`) keep those files up to date.

### Docs

AsciiDoc sources are in `oslonokkelen-keychain-push-docs/src/docs/asciidoc`; rendered HTML is committed under `docs/` (served via GitHub Pages). The docs embed the `.proto` file, so regenerate them after changing the protobuf API.

## Code style

ktlint with the `intellij_idea` style, configured in `.editorconfig`: no star imports, no trailing commas, max line length 300.

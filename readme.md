Oslonøkkelen - Keychain push 
============================
[![](https://jitpack.io/v/oslokommune/oslonokkelen-keychain-push.svg)](https://jitpack.io/#oslokommune/oslonokkelen-keychain-push)
[![Test](https://github.com/oslokommune/oslonokkelen-keychain-push/actions/workflows/testing.yml/badge.svg)](https://github.com/oslokommune/oslonokkelen-keychain-push/actions/workflows/testing.yml)

Users of Oslonøkkelen get access to doors via keychains. Other systems can an API to push keychains
to users who have verified their phone number. 


Docs
----
Full documentation: 
https://oslokommune.github.io/oslonokkelen-keychain-push/
 
We use Asciidoctor for our documentation. Follow these steps to submit changes. You will need some cli tools installed,
but the build tasks will tell you if any of them are missing. 

1. Update the [asciidoc files](https://github.com/oslokommune/oslonokkelen-keychain-push/tree/main/oslonokkelen-keychain-push-docs/src/docs/asciidoc)
2. Generate updated html files by running `./gradlew :oslonokkelen-keychain-push-docs:asciidoc`
3. Commit and push your changes.

Anti bikeshedding
-----------------
Please install the Ktlint git pre-commit hook to auto format changed files before 
submitting pull requests to this repository.

    ./gradlew addKtlintFormatGitPreCommitHook




Modules
-------

### :oslonokkelen-keychain-push-docs
Asciidoc documentation. Run `./gradlew :oslonokkelen-keychain-push-docs:asciidoc` to render the documentation as html 
under `docs`. It depends on having a few chart / diagram utils available on `$PATH`. The build script should detect if
any of those are missing and print instructions on how to install them. 

### :oslonokkelen-keychain-push-protobuf
Protobuf messages used in the api. Gradle tasks for compiling `.proto` to `.java`. Our documentation embeds the protobuf
so please remember to re-generate the docs after updating the protobuf api. 


### :oslonokkelen-keychain-push-client
Kotlin client not tied to a specific http client implementation. You can either use the `oslonokkelen-keychain-push-client-ktor`
implementation for Ktor or provide your own implementation of `OslonokkelenKeychainPushClient` if you want to use a 
different http client.

### :oslonokkelen-keychain-push-client-ktor
Kotlin / Ktor client implementation.

### :oslonokkelen-keychain-push-client-v3
Kotlin client for push API v3 (JSON, `/api/push/v3/systems/{systemId}`), not tied to a specific http client. It holds
the request and answer types, `PushV3Json` for reading and writing them, and the `OslonokkelenPushV3Client`
interface. Answers are read the way integrators are asked to: unknown properties are ignored, and an unknown member
status or error code is read as `UNKNOWN`.

### :oslonokkelen-keychain-push-client-v3-ktor
Ktor implementation of `OslonokkelenPushV3Client`.

### :oslonokkelen-keychain-push-cli
Simple cli application for testing the api. It speaks both push API v2 and v3, which both run on
`https://api.prod.citykey.oslo.systems` (the default `--backend-uri`). A profile can have an API client (v3), an api
secret (v2) or both, and commands use v3 when the profile has an API client unless given `--api v2`.

    keychain-pusher config add --system-id <system> --client-id <id> --client-secret <secret>
    keychain-pusher config add-legacy --system-id <system> --api-secret <secret>   # v2, adds to the same profile
    keychain-pusher system                            # GET    /             the system, its assets and limits
    keychain-pusher lists                             # GET    /lists        the system's lists and their versions
    keychain-pusher push sample-list.yaml             # PUT    /lists/{id}   the same file works with both versions
    keychain-pusher edit booking-4711                 # interactive: add/remove members and who may invite guests in data/booking-4711.yaml, then save and/or push
    keychain-pusher edit --list booking-4711          # the same, starting from the list in Oslonøkkelen with each member's status   v3 only
    keychain-pusher show booking-4711                 # GET    /lists/{id}
    keychain-pusher events booking-4711               # GET    /lists/{id}/events   v3 only
    keychain-pusher delete booking-4711 --api v2      # DELETE /lists/{id}
    keychain-pusher report                            # html report in ./data: what needs attention, who has joined each list, its rules and events   v3 only

The file `push` reads is the body of `PUT /lists/{listId}` in yaml, with the list's `id` added, see
[sample-list.yaml](oslonokkelen-keychain-push-cli/sample-list.yaml). With `--api v2`, rules with the same `from` and
`until` are pushed as one permission, and members as recipients.

`./keychain-pusher` runs the cli from this checkout once the jar is built.

#### Tab completion (zsh)

    ./install-zsh-completion

builds the jar, writes the completion script to `~/.config/oslonokkelen/keychain-pusher-completion.zsh` and adds a line
sourcing it to `~/.zshrc` (only once). Re-run it after commands or options have been added: the script is a static
snapshot, and sourcing a file avoids starting a JVM in every new shell. It completes `keychain-pusher` and
`./keychain-pusher`.

Profile ids and list ids complete from plain-text lists in `~/.config/oslonokkelen/keychain-pusher-completion/`, so
pressing tab never starts a JVM or calls backend. Profile ids are written whenever the configuration is read or changed.
List ids are written by `lists`, and kept up to date by `push` and `delete`, so a list id completes once a command has
seen it. 
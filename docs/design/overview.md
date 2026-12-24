# Overview of Development

This guide is the entry point for developing FreeRails. It describes the repository, the
architecture in brief, the code style, the development environment, and the build. The
implementation and tests are the source of truth when older design notes differ from the current
behavior.

## Design documents

Together, these documents are the authoritative source for the design of FreeRails.
`AGENTS.md` points here rather than duplicating their guidance.

- `overview.md` (this document) — repository layout, the top-level packages and their
  dependencies, library rules, development and code style, setting up the development
  environment, and build guidance.
- [architecture_core.md](architecture_core.md) — the packages of the `core` project, the
  persistence and game-state contracts, moves, and the track model.
- [architecture_client.md](architecture_client.md) — the layers of the desktop client, their
  dependencies and threads, and the desktop application.
- [client_server.md](client_server.md) — how client and server work together: the protocol,
  trust rules, lobby, host, seats, and keeping a client in sync.
- [open_questions.md](open_questions.md) — planned features, known gaps, and options that are
  not decided or not done yet.
- [specification.md](specification.md) — the game design: the game's rules and the player
  experience.
- [user_interface.md](user_interface.md) — the intended design of the screens and controls.
- [artwork.md](artwork.md) — the graphics and sounds, their origins, and their licenses.
- [inspiration_railroad_tycoon_1.md](inspiration_railroad_tycoon_1.md) and
  [inspiration_railroad_tycoon_2.md](inspiration_railroad_tycoon_2.md) — descriptions of
  *Railroad Tycoon* and *Railroad Tycoon II*, which are not binding.

## Repository layout

Paths in this guide are relative to the repository root. The build has two Gradle projects,
and each is a Java module (`module-info.java`):

- `core` (module `freerails.core`) — everything that has no user interface: the game
  model, moves, networking, persistence, the server, and shared utilities
  (`freerails.util`, `model`, `move`, `network`, `server`, `io`) and the server side of
  `freerails.app`. It does not use JavaFX, so it also runs as the headless server
  (`freerails.app.ServerMain`).
- `client` (module `freerails.client`) — the JavaFX desktop client (`freerails.client`) and
  the desktop application `freerails.desktop.Start`, which starts the client and, when the
  player hosts a game, the server of `core`. It depends on `core`; `core` never depends on it.
- `<project>/src/main/java/freerails` — Java application code of that project.
- `<project>/src/main/resources` — game graphics, sounds, interface content (`client`) and
  scenario data (`core`).
- `<project>/src/test/java` and `src/test/resources` — automated tests and their supporting
  data.
- `core/src/testFixtures` — test helpers that the tests of both `core` and `client` use, such
  as `WorldGenerator`, `TestUtils`, and the server test case.
- `client/src/tools` — tools that generate resources, such as the track tiles.
- `client/src/jpackage` — the application icon of the native packages.
- `docs/design` — the design documents listed above; the Sphinx player manual is in
  `docs/user`.
- `build.gradle`, `settings.gradle`, `core/build.gradle`, `client/build.gradle`, and `gradle` —
  Gradle build configuration and the Gradle wrapper; the versions of the libraries and
  plugins are in `gradle/libs.versions.toml`.
- `docs/user/history.md` — project history.

A package belongs to exactly one module, so the `freerails.app` package, which the headless
server uses, is in `core` and the desktop application has its own package, `freerails.desktop`.
Each module exports its packages explicitly and opens to Gson only those packages whose
classes it reads reflectively (the records of the scenario and game files, the settings in `client.settings`, the
track tile index in `client.render.asset`); add an `opens` when a new class is read that way.
`ModulePathServerTest` and `ModulePathClientTest` run the server and the client as modules,
because the other tests run on the class path, where the encapsulation of modules, such as of
resources, does not show.

## Architecture in brief

FreeRails separates game state and rules from interaction, presentation, and
infrastructure:

- `freerails.util` is a general-purpose Java library without any knowledge of FreeRails.
- `freerails.model` contains the game domain, the world state, and the game rules.
- `freerails.move` represents player actions and other changes of the world as moves.
- `freerails.network` contains the protocol between client and server.
- `freerails.server` holds the authoritative world, runs the game, and manages the lobby.
- `freerails.io` contains the file formats of scenarios and saved games.
- `freerails.client` is the desktop client, split by layer.
- `freerails.app` is the composition root of the headless server.
- `freerails.desktop` is the composition root of the desktop application.

[architecture_core.md](architecture_core.md) and
[architecture_client.md](architecture_client.md) describe the responsibilities of each package.

### Dependencies between packages

Each package may depend only on the packages listed for it:

- `freerails.util`: nothing else in FreeRails.
- `freerails.model`: `util`.
- `freerails.move`: `model`, `util`.
- `freerails.network`: `model`, `move`, `util`.
- `freerails.server`: `model`, `move`, `network`, `util`.
- `freerails.io`: `model`, `server.storage`, `util`; nothing else in `server`.
- `freerails.client`: `model`, `move`, `network`, `util`.
- `freerails.app`: everything but `client` and `desktop`.
- `freerails.desktop`: everything. `app` and `desktop` are the composition roots; no other
  package may depend on them.

The architecture documents list the rules within
[`util`, `model`, `move`, and `server`](architecture_core.md#dependencies-within-packages)
and within [`client`](architecture_client.md#dependencies-between-layers).

### Libraries

Libraries may be used only where they are listed:

- JavaFX outside `javafx.beans` and `javafx.collections` (the scene graph, stages, the
  application, geometry, and events): only `client.view`.
- `javafx.beans` and `javafx.collections`: only `client.view` and `client.viewmodel`.
- AWT (`java.awt.*`, including Java2D) and `javax.imageio`: only `client.render`.
- Java Sound (`javax.sound.*`): only `client.audio`.
- Ikonli (`org.kordamp.ikonli.*`) with the Material Design Icons pack: only `client.view`.
- Gson: `util.json`, `io`, and two client packages that read and write their JSON with
  `util.json.JsonFiles` and their own Gson instance: `client.settings` (`SettingsStore`, which
  maps the old keys of the settings file, and `ServerTokens`) and `client.render.asset`
  (`TerrainColors`, `TrackTiles`).

No package outside these may use them, not even for simple value types such as
`Rectangle`, `Point`, `Dimension`, or `Color`: use `IntPoint2D` and `IntRectangle` from
`util.geometry` and `ARGBColor` from `util.color` instead, and convert to AWT or JavaFX
types where they are allowed.

JavaFX is the production desktop UI framework, in `client.view` and, for properties
and collections, `client.viewmodel`. Java2D remains for map rendering and image
processing in `client.render`. The icons of the user interface come from Ikonli (see the
[specification](specification.md#visual-and-interaction-style)).

### Checking the rules

There are no cycles between packages, except inside the `viewmodel` and `view` layers of the
client. Code in `src/test` and `src/tools` may use any package.

`freerails.PackageDependencyTest` checks the rules of this document and of the two
architecture documents on the compiled classes of both projects with
[ArchUnit](https://www.archunit.org/): the dependencies between top-level packages and within
`util`, `model`, `move`, `server`, and `client`, the library rules, and the libraries `util`
uses. Every type a class uses counts, also one that its source does not name. Compile-time
constants and references in Javadoc are not found, as they leave no trace in the classes; the
rules apply to them all the same. The test holds its own copy of these lists, so change both
together, and fix new violations rather than extending the lists.

## Development and code style

### Code and tests

- Follow the existing package structure and nearby code conventions, preserving the
  architecture and package boundaries described in these documents.
- Prefer `Math.clamp()` over nested `Math.max()`/`Math.min()` when constraining a value
  to a range.
- Add or update tests for behavior changes, especially game rules, moves,
  and serialization.
- Prefer applicable assertion helpers from `freerails.util.TestUtils` over
  duplicating their logic in tests.
- For now, do not test the JavaFX views themselves (for example with TestFX or a
  headless JavaFX toolkit). Keep decisions out of the views instead, in the view models,
  which tests can use without the JavaFX toolkit, and test those. The views
  then only pass input on and display results.

### Diagnostics and errors

- Production source under `src/main/java` must not write directly to the
  console. The only exception is the command line of the server: `ServerMain` and
  `ServerRunner` may write to the console, solely to answer the user who runs them there,
  such as with the usage, a failure to start, or the result of `--stop`. Use the project
  logger for diagnostics, which are written to `freerails.log` in the user's
  `FreeRails User Data` folder. Avoid swallowed errors. Logged
  exception traces omit frames from configured Java runtime and
  dependency package prefixes while keeping application frames, exception
  messages, causes, and suppressed exceptions. The configured prefixes are
  explicit; frames from other third-party packages remain in the trace.

### Documentation

- Add concise Javadoc to every class and every method, including private
  classes and methods, in newly written or generated Java code. Add a brief
  one-line comment before longer logical code sections when their purpose is
  not obvious. Update relevant pages under `docs` when behavior or
  architecture changes.
- Keep Markdown prose wrapped to roughly 80-100 characters so the source stays
  readable in editors, reviews, and git diffs.
- Never use tables in Markdown documentation, with no exceptions. Use lists
  instead, for example one item per row with the first column as the lead-in.
  Long table rows cannot be wrapped, which makes them hard to read and to diff.

### Scope

- Keep changes focused and preserve existing behavior unless a change is
  intentional.

## Development environment

Gradle, JavaFX, and the other libraries come with the build: the Gradle wrapper downloads the
Gradle version it names, and Gradle downloads the libraries, including JavaFX with the natives of
the operating system, from Maven Central. What needs to be installed:

- **Git**, to clone the repository.
- **JDK 21 or newer**, for example Eclipse Temurin, which the GitHub workflow uses. The project
  targets Java 21, so a newer JDK also works for compiling, testing, and running. Gradle uses the
  JDK in `JAVA_HOME`, or the `java` on the `PATH` when `JAVA_HOME` is not set.
- **An IDE** (optional), such as IntelliJ IDEA or Eclipse: open the repository as a Gradle
  project, so the IDE takes the projects, modules, and dependencies from the build.

Only for some tasks:

- **WiX Toolset 3** (Windows), for the `msi` and `exe` installers of
  `:client:jpackageInstaller`. jpackage, which comes with the JDK that runs Gradle, hands the
  installer to WiX. Install WiX 3.14 (for example with `choco install wixtoolset`, as the
  workflow does) and put its `bin` folder, the one with `candle.exe` and `light.exe`, on the
  `PATH`. jpackage of JDK 21 to 23 does not recognize WiX 4 or newer, which has only `wix.exe`.
  Without WiX, jpackage fails with "WiX tools (light.exe, candle.exe) not found", and Gradle
  reports only that `jpackage.exe` finished with exit value 1. After changing the `PATH`, open a
  new terminal and stop the Gradle daemon (`.\gradlew.bat --stop`), which keeps the old `PATH`.
  `:client:jpackageImage` does not need WiX.
- **fakeroot** (Linux), for the `deb` package of `:client:jpackageInstaller`, and `rpm-build`
  for `-PinstallerType=rpm`. macOS needs nothing more for the `dmg` or `pkg`.
- **Xvfb** (Linux without a display), to run the tests and builds under `xvfb-run -a`, as the
  workflow does.
- **Python 3** with the packages in `docs/user/requirements.txt`, to build the player manual
  with Sphinx; see `docs/README.md`.

## Build and run

Use the included Gradle wrapper from the repository root:

```shell
.\gradlew.bat test
.\gradlew.bat check
.\gradlew.bat :client:run
.\gradlew.bat :client:run --args="--client"
.\gradlew.bat :core:run --args="--port 55000"
```

On Unix-like systems, use `./gradlew` instead of `.\gradlew.bat`. `:client:run` starts the
desktop application and `:core:run` the headless server; a plain `run` starts only the desktop
application.

All build output is in the `build` folder of the repository root, in a folder for each project,
`build/core` and `build/client`: the class files, test reports, distributions, and packages.

`.\gradlew.bat :client:generateTrackTiles` draws the track tiles and writes them
over the game's track graphics in
`client/src/main/resources/freerails/client/graphics/track`: a sheet for each track type, with
a row for each shape and a column for each rotation, and the index `tiles.json`, which says which
track configuration is in which cell. Run it after changing the valid configurations in
`track_types.json`.
`.\gradlew.bat :client:generateCursors` does the same for the map cursors in `graphics/cursor`.
`.\gradlew.bat :client:generateTrains` does the same for the engines and wagons on the map in
`graphics/trains/overhead`.
`.\gradlew.bat :client:generateAppIcon` draws the application icon: the window icons in
`graphics/app_icon` and those of the native packages in `client/src/jpackage`.

The interface icons that the Material Design Icons lack are SVG files in `graphics/icons`, edited
by hand or in a vector editor: a `viewBox` of 0 0 24 24 and a single filled `<path>` without
colors or transforms, in the style of the Material Design Icons (`Icons.drawn` shows them).

### Distributions

- **Headless server:** `.\gradlew.bat :core:distZip` builds `build/core/distributions/
  freerails-server-<version>.zip`. It holds the module jars and the start script
  `bin/freerails-server [--port <port>] [--local-only]`, needs a Java 21 runtime but no
  JavaFX, and runs on any operating system. The server is open to the network unless
  `--local-only` is given, and writes its host token to the file `running-server` in
  `FreeRails User Data` in the user's home folder. It runs until Ctrl+C or `kill`, until the
  host presses "Shut down server" in the server console, or until `bin/freerails-server
  --stop` is run by the same user, which reads the port and token from that file, logs on as the
  host, and sends `ShutdownCommandToServer`. All of these run the shutdown hook, which stops the
  server, removes that file, and releases the lock.
- **Desktop application:** `.\gradlew.bat :client:distZip` builds
  `build/client/distributions/freerails-<version>-<os>.zip` with the start script
  `bin/freerails [--both|--client|--server]`. The zip contains the JavaFX natives of the
  operating system that built it, so build it on each operating system. It needs a Java 21
  runtime.
- **Native package:** `.\gradlew.bat :client:jpackageImage` builds a folder with the
  application and its own Java runtime, so that nothing needs to be installed;
  `.\gradlew.bat :client:jpackageInstaller` builds an installer from it (`msi` on Windows, which
  needs the WiX Toolset 3, `dmg` on macOS, `deb` on Linux, which needs `fakeroot`; `-PinstallerType=exe`,
  `pkg`, or `rpm` choose another type). Both build for the operating system they run on. The
  GitHub workflow `.github/workflows/build.yml` runs the tests and builds all of these on Linux,
  Windows, and macOS.

There is no single "fat" jar: the dependencies stay separate jars on the module path, which
keeps JavaFX and its natives working.

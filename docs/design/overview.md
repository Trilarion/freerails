# Overview of Development

This guide is the entry point for developing FreeRails. It describes the repository, the
architecture in brief, the development environment, and the build. The
implementation and tests are the source of truth when older design notes differ from the current
behavior.

## Design documents

Together, these documents are the authoritative source for the design of FreeRails.
The other guidelines for the development work are in [AGENTS.md](../../AGENTS.md). Each rule is in
one place only.

- `overview.md` (this document) — repository layout, the top-level packages and their
  dependencies, library rules, setting up the development environment, and build guidance.
- [style.md](style.md) — the style of code, comments, and documentation.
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
- [translation.md](translation.md) — the languages of the user interface, the files with the texts,
  and how to translate.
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
  `docs/manual`.
- `build.gradle`, `settings.gradle`, `core/build.gradle`, `client/build.gradle`, and `gradle` —
  Gradle build configuration and the Gradle wrapper; the versions of the libraries and
  plugins are in `gradle/libs.versions.toml`.
- `docs/images` — images for the documents, such as the screenshot in the `README.md` and the manual.
- `docs/manual/history.md` — project history.
- `docs/manual/credits.md` — credits for the artwork, shown to the players.
- `licenses` — the license texts of the libraries in the packages.
- `licenses.info` — authors, sources, and licenses of the artwork in a folder and the folders below it.
- `CREDITS.md` — authors and licenses of the libraries and tools by others.
- `.editorconfig` and `.gitattributes` — basic formatting for all editors, and line endings.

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
rules apply to them all the same. The test holds its own copy of these lists.

## Development and code style

The style of code, comments, and documentation is described in [style.md](style.md). The other
guidelines for the development work, such as for tests, errors, and git, are in
[AGENTS.md](../../AGENTS.md). Both apply to everyone who works on FreeRails, not only to agents.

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
- **Python 3** with the packages in `docs/manual/requirements.txt`, to build the player
  manual with Sphinx, which the distributions of the desktop application need; see
  `docs/README.md`.

## Build and run

Use the included Gradle wrapper from the repository root:

```shell
.\gradlew.bat test
.\gradlew.bat check
.\gradlew.bat coverageReport
.\gradlew.bat :client:run
.\gradlew.bat :client:run --args="--client"
.\gradlew.bat :core:run --args="--port 55000"
```

`coverageReport` runs the tests and writes `build/reports/coverage/index.html`, which shows the code
that no test runs. It helps to find gaps, first in the rules, then in loading and saving. It does not
show whether the tests check the results, so there is no required percentage. The views are not
tested, and the code of the servers and clients that some tests start as processes is not counted.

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
`graphics/trains/overhead`, and for their side views in `graphics/trains/sideon`, which
`.\gradlew.bat :client:generateTrainSideViews` draws alone.
`.\gradlew.bat :client:generateAppIcon` draws the application icon: the window icons in
`graphics/app_icon` and those of the native packages in `client/src/jpackage`.

The interface icons that the Material Design Icons lack are SVG files in `graphics/icons`, edited
by hand or in a vector editor: a `viewBox` of 0 0 24 24 and a single filled `<path>` without
colors or transforms, in the style of the Material Design Icons (`Icons.drawn` shows them).

### Version and log

The version of the program is only written in `build.gradle` in the root of the repository. The
build puts it into `freerails.app.Version` and the manual. The launcher, Help > About, saved games,
and the first entry of the log show it. Before a release, also check the [protocol
version](client_server.md#protocol-version).

The log is `freerails.log`, see [the files of the user](#files-of-the-user). `ApplicationLog` starts
it with an entry about the versions of FreeRails and Java and the operating system. The
option `--debug` of the game and the server also logs debug messages. Do not log tokens, and names
or addresses of users only where they are needed.

### Files of the user

`UserFolders` is the only place that decides where the files of the user are:

- Windows: all in `%LOCALAPPDATA%\FreeRails User Data`
- macOS: `~/Library/Application Support/FreeRails`, the log in `~/Library/Logs/FreeRails`
- Linux: `freerails` in `$XDG_CONFIG_HOME` (`~/.config`) for the settings and the server tokens, in
  `$XDG_DATA_HOME` (`~/.local/share`) for saved games, and in `$XDG_STATE_HOME` (`~/.local/state`)
  for the log, the server lock, and the file about the running server

The option `--data-folder <folder>` of the game and the server puts all of them in one other
folder. Use it for tests and for trying something out. `freerails-server --stop` needs the same
option as the server it stops.

`settings.json`, `server-tokens.json`, and the game files contain the version of their format. Since
version 0.5.0, files of released versions stay readable: a program that changes a format or a folder
has to convert or move the old files.

### Distributions

No distribution contains the [test scenario](architecture_core.md#persistence-and-game-state-contracts),
which is only for testing: the build leaves it out by itself. The game has it when it is started with
`run` or from an IDE that uses the resource folders.

The desktop application and its native packages contain the player manual as HTML pages, which
Help > Manual opens in the system browser. Build it first with `.\gradlew.bat :client:buildManual`,
which runs `docs/manual/build.py`; `-Ppython=<command>` chooses the Python (`py` on Windows and
`python3` elsewhere by default). The tasks that build the distributions and packages, and so also
`assemble` and `build`, do not build the manual: they only check that it is there and fail
otherwise. The manual is next to the jars, in `lib/manual`, and not in them. In a native package,
whose jars are part of the runtime, it is in the application folder, and the system property
`freerails.manual` names its place, as it does for `:client:run`.

- **Headless server:** `.\gradlew.bat :core:distZip` builds
  `build/core/distributions/freerails-server-<version>.zip`. It holds the module jars and the
  start script
  `bin/freerails-server [--port <port>] [--local-only] [--debug] [--data-folder <folder>]`, needs
  a Java 21 runtime but no JavaFX, and runs on any operating system. The server is open to the
  network unless `--local-only` is given, and writes its host token to the file `running-server`
  in [the user's folder](#files-of-the-user). It runs until Ctrl+C or `kill`, until the host
  presses "Shut down server" in the server console, or until `bin/freerails-server --stop` is
  run by the same user, which reads the port and token from that file, logs on as the host, and
  sends `ShutdownCommandToServer`. All of these run the shutdown hook, which stops the server,
  removes that file, and releases the lock.
- **Desktop application:** `.\gradlew.bat :client:distZip` builds
  `build/client/distributions/freerails-<version>-<os>.zip` with the start script
  `bin/freerails [--both|--client|--server] [--debug] [--data-folder <folder>]`. The zip contains
  the JavaFX natives of the operating system that built it, so build it on each operating system.
  It needs a Java 21 runtime.
- **Native package:** `.\gradlew.bat :client:jpackageImage` builds a folder with the
  application and its own Java runtime, so that nothing needs to be installed;
  `.\gradlew.bat :client:jpackageInstaller` builds an installer from it (`msi` on Windows, which
  needs the WiX Toolset 3, `dmg` on macOS, `deb` on Linux, which needs `fakeroot`; `-PinstallerType=exe`,
  `pkg`, or `rpm` choose another type). Both build for the operating system they run on.
  The Windows installer installs for the current user, without administrator rights, into
  `%LOCALAPPDATA%\FreeRails`. It must never be the folder of the [user's files](#files-of-the-user),
  because removing the program deletes its folder. A nested folder, such as `Programs\FreeRails`, does
  not work: jpackage does not register the folder in between for removal, and WiX rejects the `msi`
  with the error ICE64.

The GitHub workflow `.github/workflows/build.yml` runs the tests on Linux and Windows for every push,
and also builds all of these for `master`, version tags, and pull requests from forks. Pull requests
from branches of this repository have no run of their own, because the push already tests them. If a
run fails, the test reports are attached to it.

The current releases do not target macOS: the workflow neither tests nor builds packages on it. The
code and the Gradle tasks for macOS stay, but they are not tested.

All of them contain `LICENSE.txt`, `CREDITS.md`, and the license texts of the libraries from the
folder `licenses`; in a native package they are in the application folder. The task `checkLicenses`,
part of `check`, fails if a library has no license text. For a new library add the text, its entry in
`build.gradle`, and the one in `CREDITS.md`.

There is no single "fat" jar: the dependencies stay separate jars on the module path, which
keeps JavaFX and its natives working.

### Making a release

1. Check the [protocol version](client_server.md#protocol-version) and the version in `build.gradle`.
2. Go through the commits since the last release, and bring the manual and its
   [changelog](../manual/changelog.md) up to date. The entry of the version is also the text of the
   release: first what stops working, then what is new, in the words of the players.
3. Commit, and tag the commit as a candidate, such as `v0.5.0-rc1`. The workflow builds the packages
   for each system; they are attached to its run.
4. Try each package on a computer without development tools: install it, play, install it over the
   last version, and remove it. Saved games and settings must stay. Correct what is wrong and make
   the next candidate.
5. Enter the date in the changelog, commit, and tag the commit with the version, such as `v0.5.0`.
6. Publish the packages of this tag with the text and their SHA-256 checksums on the page of the
   releases. Never replace a published file; correct it with a new version.

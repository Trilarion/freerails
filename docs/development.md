# Overview of Development

This guide describes the architecture and working conventions for developing FreeRails.
The implementation and tests are the source of truth when older design notes differ from
the current behavior.

This document is the authoritative source for FreeRails architecture, design
principles, development and code style, repository layout, and build guidance.
`AGENTS.md` points here rather than duplicating that guidance. The game's rules and
player experience are defined by the game design document,
[specification.md](specification.md).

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
  data. The tests of `client` use the test helpers of `core`.
- `client/src/tools` — tools that generate resources, such as the track tiles.
- `docs` — the game design document (`specification.md`), this development guide, and
  the non-binding *Railroad Tycoon* inspiration documents
  (`inspiration_railroad_tycoon_1.md`, `inspiration_railroad_tycoon_2.md`); the Sphinx
  player manual is in `docs/user`.
- `build.gradle`, `settings.gradle`, `core/build.gradle`, `client/build.gradle`, and `gradle` —
  Gradle build configuration and the Gradle wrapper.
- `docs/user/history.md` — project history.

A package belongs to exactly one module, so the `freerails.app` package, which the headless
server uses, is in `core` and the desktop application has its own package, `freerails.desktop`.
Each module exports its packages explicitly and opens to Gson only those packages whose
classes it reads reflectively (the scenario types, the settings); add an `opens` when a new
class is read that way. `ModulePathServerTest` and `ModulePathClientTest` run the server and
the client as modules, because the other tests run on the class path, where the encapsulation of
modules, such as of resources, does not show.

## Architecture and design principles

FreeRails separates game state and rules from interaction, presentation, and
infrastructure:

- `freerails.util` is a general-purpose Java library that supports the
  application, such as geometry, colors, collections, and serialization. It must not
  depend on any other FreeRails package, and it must not contain or depend on
  application-specific values or logic: no game rules, FreeRails names, file
  locations, settings, or knowledge of which classes the application uses. All
  general-purpose code, meaning code that could be used unchanged in any other
  application, belongs here. Moving such code into `util` is encouraged, also
  when only part of a class is general: collection, serialization, I/O, parsing,
  and algorithm helpers, or a generic algorithm behind an application-specific
  front end. Split such a class so that the general part goes to `util` and the
  application-specific part stays where it is, and reuse a `util` helper rather
  than writing a private copy of it in another package. General-purpose code
  stays in `util` even if the application does not use it (yet); it is kept and
  tested like the rest. Outside the JDK, `util` may use only the JetBrains
  annotations, and Gson only in `util.json`. Elsewhere only `io` and two `client` packages
  use Gson (see the library rules below); `model` stays free of serialization annotations. Code in `util` does no
  logging; it reports problems to its callers through return values and
  exceptions. Its subpackages are listed below.
- `freerails.model` contains the game domain and world state, and owns as much
  of the game-specific calculation and logic as possible: game rules, costs,
  prices, cargo, train and station behavior, and reports. Moving such code into
  `model` is encouraged, also when only part of a class is game logic: when code
  in `move`, `server`, `network`, `io`, or `client` computes something from the
  game state alone, move that computation to `model` and leave the other
  package to do only its own job, such as building moves, scheduling them,
  transferring, storing, or presenting.
- `freerails.move` represents player actions as moves that can be checked and
  applied to the world, and the move generators that produce them. The moves only
  the server makes as the game runs (building ordered trains, moving trains, and the
  month-end and year-end changes) are created in `move.automation`.
- `freerails.network` contains the client/server protocol: the log-on types, the
  two kinds of connection (`ConnectionToServer` and `ConnectionToClient`), the
  messages in `network.message`, and `NetworkLimits`, the deserialization filter
  and log-on timeout for the messages that client and server exchange over a
  `util.net.Connection`.
- `freerails.server` holds the authoritative world in its `GameServer`, which
  processes game actions and starts, loads, and saves games. Its `Lobby` keeps
  who is logged on, the host, and the seats of the one running game (a server
  runs one game at a time), and decides log-ons and seats; `ConnectedClients` keeps the connections of the logged-on users and sends
  messages to them. `ServerHost` runs a server: it updates it at a fixed interval
  and lets clients connect over the network. `server.simulation` advances a running game: its
  `GameSimulation` decides which of the server's own moves are due and hands them
  to the server, which applies them; it never changes the world itself. What the
  server needs from storage is defined in `server.storage`: `ScenarioSource`,
  `SavedGameStore`, `SavedGame`, and the `PlayerAccount`s it contains.
- `freerails.io` contains the file formats of persisted game data and implements
  `server.storage` with them: `io.scenario` holds the scenario JSON format
  (`ScenarioFiles`, `ScenarioJson`) and `ClasspathScenarioSource`, `io.savegame` the
  save-game format (`FileSavedGameStore`). The root package is empty. Neither the server
  nor the client knows these formats: the server sees only `server.storage`, and the
  client has no dependency on `io`.
- `freerails.client` is the desktop application, split by layer:
  - `client.view`: the JavaFX views, which build the controls, bind them to the view
    models, and pass the input on. `view.launcher` holds the launcher wizard, `view.game`
    the game window (`GameWindow` with `GameMenus`, `SidePanel`, `BuildPanel`, and the
    `Shortcuts`), `view.map` the `MapView` and its key bindings, and `view.dialog` one
    class per game dialog. The root holds `FxUiExecutor`.
  - `client.viewmodel`: the state and commands of the views as JavaFX bean properties,
    confined to the JavaFX application thread and without `Platform` calls.
    `viewmodel.launcher` holds the `LauncherViewModel` with its `LaunchForm`,
    and `GameChoice`; `viewmodel.game` the `ServerViewModel` (lobby, seats, and
    server console), the
    `GameViewModel`, the game window's view of a running client, and the
    `GameViewModelSet` of each new game with the view models of the build panel, train
    list, tile texts, status bar, train orders, and dialogs; `viewmodel.map` the
    `MapViewModel` (the cursor, the map input, the frames, and the map names), the
    `GameOptions`, and the scrolling arithmetic (`MapViewport` and `MapGeometry`);
    `viewmodel.report` the broker and report view models and the HTML templates. The
    root holds `UiResults`, which hands service results to the user interface thread.
  - `client.runtime`: the running client without a user interface. `GameClient` owns the
    session, the game thread, and the game loop, creates the services and renderers of
    each new world, and reports what happens to a `GameClientListener`.
  - `client.service`: what the view models ask of the game, all running on the
    `GameExecutor` and returning futures. `service.construction` holds the
    `ConstructionService` (planning and building track and stations) and the
    `BuildSettings` it shares; `service.game` the `GameActions` (speed, engine shops,
    industries, trains, schedules, and broker), the `ServerCommands` (new, saved, and
    loaded games and their seats), and `GameQueries` (immutable snapshots of the game as
    data, without display text); `service.notification` the `GameEvent`s of applied
    moves, the sounds and messages they cause, and the `MapMessages` the map shows; and
    `service.host` the `LocalServer`, which only starts a local server.
  - `client.render`: Java2D drawing of the maps. The root holds the `GraphicsAssets` of a
    game; `render.asset` loads images and tile geometry; `render.tile` and `render.track`
    draw single tiles and track pieces; `render.map` the layers and overlays of a map.
    The detail map draws everything that is not part of the world, such as the cursor, the planned track, and the messages, from one immutable
    `MapOverlay` per frame, so the renderers read no client state of their own.
    `render.frame.MapFrameRenderer` renders whole frames of both maps on the game thread
    from a `MapFrameRequest` and returns their pixels as a `RenderedFrame`.
  - `client.session`: the connection to the server and the local game: the
    `ClientSession`, which tells `SessionListener`s about new worlds, rejections,
    messages, game lists, and a lost connection; the `GameSession` that the services
    read; the pre-commitment of moves; and the `MoveDispatcher` that hands applied
    moves to listeners.
  - `client.concurrent`: the threading interfaces `UiExecutor` and `GameExecutor`, the
    `GameThread` of a game, and the `GameLoop` that updates the game on it every 25 ms.
  - `client.audio`: the `SoundService` and the `Sound`s.
  - `client.format`: the text formats of money and game dates.
  - `client.settings`: the user's `ClientSettings` and the `SettingsStore` that reads
    and writes them as JSON.
  - the root package with the composition root `ClientApplication`, which loads the
    settings, creates the launcher's view model and, for each connection, the
    `GameClient` and its `GameViewModel`, and starts the launcher.

  Each client layer uses only the layers below it, in the order `concurrent`,
  `settings`, `audio`, and `format`, then `session`, `service`, `render`, `runtime`,
  `viewmodel`, `view`, root.

  Threads (see also "Threads" under the client/server design): the view models run on
  the JavaFX application thread and reach the game only through the services, whose
  work runs on the `GameExecutor`. Each game has one
  `concurrent.GameThread` ("FreeRails game", not a daemon), which is the `GameExecutor`
  and runs the `GameLoop`; the session, its world, the pre-committed moves, the
  services, the network sends, and the renderers are confined to it, so the client
  needs no lock. A task submitted on the game thread itself runs at once. Each tick
  updates the session and then runs the tick participants: the track search, the
  refresh of the status bar, train list, and tile texts, and the rendering of the
  newest map frame that `MapViewModel` requested from the `MapFrameRenderer`. Results
  reach the view models through the `UiExecutor`; an exception in a tick stops the loop
  and is shown in the status bar. A game ends in this order: the view closes, the loop
  stops, the session disconnects, the game thread ends, and the sound service closes.
- `freerails.app` (in `core`) holds the composition root of the headless server, `ServerMain`,
  the `ServerRunner` that runs a server for both applications, the `UserDataFolder` (the
  settings, log, and saved-game locations), and the generated build `Version`.
  `freerails.desktop` (in `client`) holds the composition root of the desktop application,
  `Start`, which alone creates the `io` implementations and the local server and passes them to
  `ClientApplication.launch` as `LocalServer`. The root `freerails` package holds no production
  code.

Each package may depend only on the packages listed for it:

- `freerails.util`: nothing else in FreeRails.
- `freerails.model`: `util`.
- `freerails.move`: `model`, `util`.
- `freerails.network`: `model`, `move`, `util`.
- `freerails.server`: `model`, `move`, `network`, `util`. Within it, `server.storage`
  uses no other `server` package, `server.simulation` uses neither another `server`
  package nor `network`, and the `server` root may use both.
- `freerails.io`: `model`, `server.storage`, `util`; nothing else in `server`.
- `freerails.client`: `model`, `move`, `network`, `util`.
- `freerails.app`: everything but `client` and `desktop`.
- `freerails.desktop`: everything. `app` and `desktop` are the composition roots; no other
  package may depend on them.

Within `util`, each package may depend only on the packages listed for it:

- `util` (root): `Identifiable` and `IdentifiableUtils` (lookups by identifier);
  no subpackage.
- `util.geometry`: points, rectangles, segments, and 2D arrays; nothing.
- `util.color`: `ARGBColor`; nothing.
- `util.collections`: `CollectionUtils`, iterators, and `Pair`; nothing.
- `util.text`: `Templates`, `Html`, and `BinaryNumberFormatter`; nothing.
- `util.serialization`: `SerializationUtils` and `SerializationFilter`; nothing.
- `util.io`: `FileUtils`; nothing.
- `util.graph`: `Graph` (integer vertices, edges reported to a callback) and incremental A*
  search; nothing.
- `util.concurrent`: `DirectExecutor`, `Subscription`, `Listeners` (listeners called on
  their own executors), and `FixedRateLoop`; nothing.
- `util.net`: socket `Connection` and `ServerSocketAcceptor`; `util.serialization`.
- `util.json`: JSON files, including values such as records whose missing properties
  take defaults, and Gson adapters; the `util` root and `util.color`.

Within `model`, the packages form three layers: game elements, which do not read the
world; the world, which holds all game elements; and activities, which read and change
the world. Each package may depend only on the packages listed for it:

- `model` (root): package documentation only; nothing.
- Game elements:
  - `simulation` (`Clock`, `Time`, `Speed`, and time-bounded `Activity`), `player`,
    `city` (cities with their names and locations), `map` (tile grid geometry and paths
    over tiles), `economy` (money, stock prices, and economic constants), and
    `train.schedule`: nothing.
  - `cargo`: `economy`, `simulation`.
  - `economy.transaction` (transaction records): `cargo`, `economy`, `simulation`.
  - `terrain` (terrain types): `cargo`, `economy`.
  - `track` (track pieces, configurations, and types): `economy`, `map`, `terrain`.
  - `train.motion`: `map`, `simulation`.
  - `train` (engines, trains, and consists): `cargo`, `economy`, `map`, `simulation`,
    `track`, and its subpackages.
  - `station` (stations and engine shops): `cargo`, `map`, `train`.
  - `game` (the game rules): `track`.
- `world` (`World`, its views, and the map cells): all game-element packages.
- Activities, each of which may use `world` and all game-element packages, and also:
  - `routing` (paths along existing track): nothing else.
  - `construction` (where new track, stations, engine shops, and industries may be
    built, and what they cost): `routing`.
  - `citygrowth` (city development): nothing else.
  - `operations` (train stops, cargo handling, and station logic): `routing`, `citygrowth`.
  - `finance.aggregator` (transaction aggregation): nothing else.
  - `finance` (broker, maintenance, statistics, and stock prices): `finance.aggregator`.
  - `finance.reporting` (financial reports): `finance`, `finance.aggregator`.
  - `scenario` (scenario data and the initial world): all other activities.

Within `move`, simple moves are grouped by the state they change, and moves of different
packages are combined only in `move.generator` and `move.automation`. Each package may
depend only on the packages listed for it:

- `move` (root): what a move and a move generator are (`Move`, `MoveGenerator`, and
  the client-sendable variant of a move, `ClientMove`), how moves are
  combined and checked (`CompositeMove`, `CheckMove`, `ContainerMove`), the result of a
  check (`MoveStatus`), refused actions (`RefusedMove`), and the move sink
  (`MoveReceiver`); nothing.
- Simple moves, each of which may use the `move` root:
  - `move.finance` (transactions and the funds check): nothing else.
  - `move.game` (players, clock, and game speed): nothing else.
  - `move.train` (one train: its existence, motion, consist, cargo, and schedule):
    nothing else.
  - `move.station` (stations and engine shops): nothing else.
  - `move.map` (terrain and track on map tiles, and the track connection check):
    `move.station` and `move.train`, because `DemolishStationMove` removes station
    track together with its station and the schedule stops at it. It is the one dedicated
    move that combines moves of other packages.
- `move.generator` (move generators and their helpers): the `move` root and all simple
  move packages it combines: `move.finance`, `move.train`, `move.station`, and
  `move.map`.
- `move.automation` (the moves only the server makes; none of them are move generators,
  and clients may not send them): the same as `move.generator`.

How client and server exchange moves is not part of `move`: the client's pre-commitment
(`MovePrecommitter`) and `MoveExecutor` are in `client`, and the messages that carry moves,
move generators, and the server's answers to them (`MoveReplyToClient`) are in
`network.message`.

Within `client`, the packages form the layers listed in the `freerails.client` entry
above. Each layer may use only the layers listed for it, with their subpackages:

- `client.concurrent`, `client.settings`, `client.audio`, and `client.format`: no other
  client package.
- `client.session`: `concurrent`.
- `client.service` (root): package documentation only; nothing.
  - `service.host`: nothing.
  - `service.construction` and `service.game`: `session`, `concurrent`.
  - `service.notification`: `session`, `concurrent`, `audio`, `format`.
- `client.render`, whose packages each have their own rule:
  - `render.asset`: nothing.
  - `render.tile` and `render.track`: `render.asset`.
  - `render` (root): `render.asset`, `render.tile`, `render.track`.
  - `render.map`: the three above and the `render` root, `service.construction`.
  - `render.map.detail`: `render.map`, the `render` root, `render.asset`, `render.track`,
    `service.construction`.
  - `render.map.overview`: `render.map`.
  - `render.frame`: `render.map`, `render.map.detail`.
- `client.runtime`: `render`, `service`, `session`, `concurrent`, `audio`.
- `client.viewmodel`: `runtime`, `service`, `render`, `session`, `concurrent`,
  `settings`, `audio`, `format`, and its own packages. The view models reach the game
  through the `GameClient` and the services and use `render` for types, such as the
  `MapFrameRequest`.
- `client.view`: `viewmodel`, the types of `service` and `render` (such as `BuildMode`
  and `RenderedFrame`), `concurrent`, `settings`, `audio`, and its own packages; not
  `session`.
  Views reach the game only through view models.
- the `client` root (`ClientApplication`): every layer.

Inside `viewmodel` and `view` the packages may use each other.

Libraries may be used only where they are listed:

- JavaFX outside `javafx.beans` and `javafx.collections` (the scene graph, stages, the
  application, geometry, and events): only `client.view`.
- `javafx.beans` and `javafx.collections`: only `client.view` and `client.viewmodel`.
- AWT (`java.awt.*`, including Java2D) and `javax.imageio`: only `client.render`.
- Java Sound (`javax.sound.*`): only `client.audio`.
- Gson: `util.json`, `io`, and two client packages that read their JSON with
  `util.json.JsonFiles` and their own Gson instance: `client.settings` (`SettingsStore`
  maps the old keys of the settings file) and `client.render.asset` (`TerrainColors`).

No package outside these may use them, not even for simple value types such as
`Rectangle`, `Point`, `Dimension`, or `Color`: use `IntPoint2D` and `IntRectangle` from
`util.geometry` and `ARGBColor` from `util.color` instead, and convert to AWT or JavaFX
types where they are allowed.

There are no cycles between these packages, except the ones inside the client layers
named above. Code in `src/test` and `src/tools` may use
any package. `freerails.PackageDependencyTest` checks the rules of this section on the
sources in `src/main/java` of both projects: the dependencies between top-level packages and within `util`,
`model`, `move`, `server`, and `client`, the library rules, and the libraries `util` uses. A reference counts
when code names a class fully qualified, including imports, or a Javadoc `@link`, `@see`,
or `@throws` does. The test holds its own copy of these lists, so change both together,
and fix new violations rather than extending the lists.

Further notes:

- JavaFX is the production desktop UI framework, in `client.view` and, for properties
  and collections, `client.viewmodel`. Java2D remains for map rendering and image
  processing in `client.render`.
- `freerails.desktop.Start` composes the JavaFX desktop client and optional local server.
  (The headless server, `freerails.app.ServerMain`, composes only the server.)
  Run with no arguments or `--both` for the local server and interactive client
  setup (the default local-game option connects the client to that server, while
  the client can also join another server). Use `--client` to launch remote-client
  setup, or `--server` to launch server-only setup. The server-only setup starts the
  server and logs a host client on to it, which chooses the scenario or saved game in
  the lobby like any host and does not show the game. The standalone
  server starts open to remote clients and a locally hosted game starts closed; both
  are one setting of the launcher ("Allow other computers to join"), which decides
  between listening on all network interfaces and on loopback only. Only one server runs
  per user: `--both` and `--server` take an exclusive lock on `server.lock` in the user
  data folder (`InstanceLock`), held until the application ends and released by the
  operating system after a crash, and a second one exits with a message. Clients are not
  limited, so a `--client` can join the running server on the same computer.
- The JavaFX gameplay shell includes the map,
  overview, terrain and station details, track and station building, train
  production and schedule editing, save/load and exit dialogs, broker
  transactions, and HTML-backed financial reports.
- Build the
  executable JAR separately on each supported platform so it includes that
  platform's JavaFX runtime, including the WebView module used for HTML display.

Scenario configuration is represented by `freerails.model.scenario.ScenarioData`. It
aggregates the definition data and terrain map, and converts explicitly to and from
`World.Builder` and a world's terrain-only configuration.
`freerails.model.scenario.ScenarioWorldInitializer` builds the initial world from that
data, with a player for each name it is given; `PlayerSetup` adds a player with the
starting finances of a new player, and `AddPlayerMove` uses it too. Player names, like
usernames on the server, must differ in more than case. Scenario JSON layout and
classpath resource access belong to
`freerails.io.scenario`; the server requests scenarios through its `ScenarioSource`
interface, implemented by the I/O layer and wired by `freerails.desktop.Start`. Save-game
persistence implementations belong to `freerails.io.savegame`, while the server-facing
`SavedGameStore` contract remains in `freerails.server.storage`. Player-specific live
state remains outside
scenario configuration and is handled by game setup or save-game persistence.

Economic value types belong under `freerails.model.economy` and transaction records
under `freerails.model.economy.transaction`. Calculations over the game world, such as
the broker, maintenance, statistics, and stock prices, belong under
`freerails.model.finance`, transaction aggregation in its `aggregator` subpackage, and
financial reports in its `reporting` subpackage. Reports are typed values, such as the
`BalanceSheet` and `IncomeStatement` records, the `Leaderboard`, and the `NetWorthHistory`;
they hold model values such as `Money`, not display text. Turning them into text or HTML
is the client's job (`client.viewmodel`).
The stock valuation formula and its share-count weighting are documented in the
`StockPrice` class Javadoc; keep that as the reference when changing stock-pricing behavior.

Simulation-wide time primitives (`Clock`, `Time`, and `Speed`) belong to
`freerails.model.simulation`, rather than the gameplay-specific
`freerails.model.game` package. Train activities and motion remain under
`freerails.model.train`; their time offsets and durations use simulation
ticks and may be fractional for smooth interpolation. `Time` represents whole tick
boundaries. `Clock` converts times to years and months but does not format
dates; the client formats them for display (`GameDateFormatter`).

Transport model state is in three packages: `freerails.model.train` holds engines and
train consists, with schedules, activities, and motion in its subpackages;
`freerails.model.station` holds stations, their cargo supply and demand, and engine
shops; and `freerails.model.cargo` holds cargo types, batches, and bundles. These packages
do not read the world. Logic that does, such as a train stopping at a station and
cargo handling, is in `freerails.model.operations`. Moves that change this state
are in `freerails.move.station` and `freerails.move.train`; cargo delivery transactions remain in
`freerails.model.economy.transaction` as accounting records.

### Client/server design

The server keeps the authoritative full game model. Each client is a thick
client built on the model-view-viewmodel pattern:

- The views are JavaFX only: they build the controls, bind them to the view
  models, and pass the user input on. They hold no game state and make no
  decisions.
- The view models hold the state of the views as JavaFX beans properties and
  turn the input into calls of the client services. They stay on the JavaFX
  application thread and receive the services' results through the `UiExecutor`.
- The services and the session form the model side. The services propose
  changes, expressed as moves, and read immutable snapshots of the game for the
  view models; their API is asynchronous, and their work, like the session and
  its world, is confined to the game thread (see Threads below).
- `render` draws the map frames on the game thread from a request of the map
  view model; the view shows the finished pixels.
- The client keeps its own full copy of the game model. The model signals
  changes to the session's listeners.

Proposed moves go from the client's model to the server. The client
pre-commits them locally (see `MovePrecommitter`), so the player sees the effect
at once; a move that is not applicable locally waits, unapplied, until the
server answers it. The server checks each move with `applicable`, applies the
accepted ones, sends them to all other clients, and answers the sender with a
status. The server answers in the order it received the messages, which is how
the client matches each answer to the move it sent.

The server never trusts player identity supplied by a client. It accepts from
clients only moves that implement `ClientMove` and move generators, and rejects
everything else, such as moves only the server makes. Every `MoveGenerator` may
be sent by a client; the server creates its own moves with the helpers in
`move.automation`, which are not move generators,
and it only ever sends moves to clients, never generators. Before it checks or applies one, it replaces every
player reference in it, including in contained moves, with the player of the
connection the message arrived on (`withPlayer`). The moves it forwards to
other clients are the rebound ones, so a player stored in an accepted move can
be trusted. A new type that clients may send must implement `ClientMove` or
`MoveGenerator` and declare its own `withPlayer`; `ClientMoveTest` checks this.
Owner IDs inside track pieces describe the world, not the sender, and are not
rebound; the track rules check them against the acting player.

Clients send what the player wants to do, never the result or its price. The
server works out the effects and costs from its own world: every action that
costs money is a move generator that runs on the server (track building,
removal and upgrades, stations, engine shops, industries, share trades, and
bonds), and every cost a player starts fails if the player cannot pay for it.
Trains ordered at an engine shop are paid when the server builds them
(`BuildTrainMoves`). The server builds a shop's ordered trains in order
while the money lasts and then clears all the shop's orders; a train the player
cannot afford is not built and not kept for later (`TrainProduction`). The player
gets one message per shop about the trains that were not built
(`StandardSimulation.buildTrains`).
The share and bond rules live in `Broker`, which the broker dialog also uses.
The few moves clients send directly check their own content:
`ChangeEngineShopProductionMove` checks the train templates,
`ChangeTrainScheduleMove` only changes a schedule and only with the player's own
stations, and `ChangeGameSpeedMove` is only accepted from the host, which the server checks.
`ClientMoveTest` lists the complete set of types clients may send; anything a
client sends that the server cannot generate or check is refused.

Besides moves, client and server exchange commands (`CommandToServer`,
`CommandToClient`). Moves are checked changes to an existing game world.
Commands control the session: starting, loading, and saving games, updating
the lists of connected clients, scenarios, and saved games, replacing a
client's whole world, and showing one player a message from the server
(`ShowMessageCommandToClient`). The game simulation reports such messages
through a `PlayerMessageReceiver`, and the server sends them only to that
player's connection; a player whose seat is free does not get them.
Commands are not moves, because they may act on state
outside the world or replace the world itself, which a move cannot do and
which must bypass move pre-commitment. Commands get no reply. When a command
from a client fails, such as loading or saving a game, the server logs the
failure and shows the reason to that client's player with a
`ShowMessageCommandToClient`; a failed command does not stop the server.

A connection starts with the log-on: the client sends a `LogOnRequest`, and the
server answers with a `LogOnResponse`. The server waits for the request without
holding its lock, so a client that connects but does not log on cannot hold up
the game or other clients, and `ServerHost` hands each accepted socket to the server
on its own virtual thread. Each side waits at most `NetworkLimits.LOG_ON_TIMEOUT`
for the other's part. A log-on that times out, or a client that sends anything
else first, only closes that one connection.

#### Architectural decision: local and remote servers are equal

A server is a server, wherever it runs. A server started inside the application
(the local server) and a server on another machine are treated absolutely equally,
and a client that plays on the local server follows the same protocol as a client
on a remote one.

- **One way in.** A client reaches every server through a socket and the
  protocol in `network.message`: log-on, lobby, seats, commands, moves. The client
  has no in-process shortcut to a server, and nothing in `client` may use a type
  of `server`.
- **No privileged local caller.** The application that starts a server gets no
  rights over it that a client of another machine could not get through the protocol.
  Starting, loading, and saving games, choosing scenarios and saved games, and
  seeing who is logged on are protocol features that every user with the right
  role has, local or not.
- **Roles belong to the server, not to the place.** Who may do what (the host)
  is decided by the server's own rules and configuration, applied the same way to
  every connection. Being local, or connecting over loopback, is never a role.
- **Same server behavior.** A server does not know whether it is embedded.
  Its game, lobby, seat, and security rules, its limits (`NetworkLimits`), and
  its use of its scenario source and saved-game store are the same. What differs
  is only what the application passes in when it composes the server (the stores,
  the port, and whether it listens on loopback only or on all interfaces; the launcher's
  option "Allow other computers to join" decides that for every role, and
  `Start.serverSocketAddress` knows no role).
- **Starting a server is not a server operation.** The only thing the application
  may do with a local server beyond composing it is to start and stop it
  (`LocalServer.start`: create the server with a new host token, listen on an address).
  Everything else goes through a client.
- **Same testing.** A game test that must hold for remote play runs over the
  protocol as a client would, and does not call `GameServer` methods that no message
  reaches.

The server-only role is the same server, controlled by a host client that does not show
the game: its launcher logs on with the host token, chooses the game in the lobby, and
starts it through the protocol, as any host does; it does not join the game. The host token is part of the server's configuration
(`GameServer`'s constructor), made new at every start, and is the same rule for every
server.

The launcher has one way to reach a server: joining it by address (`LauncherViewModel.join`).
Hosting only starts the local server first and then joins the loopback address like any
client. `PackageDependencyTest` keeps the decision: `client` and `network` name no type of
`freerails.server`, and `LobbyProtocolTest` starts, saves, and loads games through two
clients over the protocol only.

Not yet done: the host token travels unencrypted at log-on, like tokens, so on a server
open to the network it protects against other users but not against someone who can read
the traffic.

#### Lobby, host, and seats

**One game per server.** A server runs at most one game at a time; starting or loading a
game replaces it. Several games need several servers.

**Logging on and joining are two actions.** Logging on enters the server's lobby
(`server.Lobby`): the user gets a user id, in the order of the log-ons, but no player. The
user then joins the game with `JoinGameCommandToServer`, and may leave it again with
`LeaveGameCommandToServer` while staying logged on. Users without a seat stay connected
but get neither the world nor moves, only a `NoSeatCommandToClient` with the text
`GameServer.NO_SEAT`; there is no watching a game. The server sends each seated user the
world with that user's player id (`SetWorldCommandToClient`, `ResyncWorldCommandToClient`),
and the client finds its player by that id.

**Tokens, not passwords.** At the first log-on the server issues a random token
(`LogOnResponse.token`). The client keeps it per server address (`client.settings.ServerTokens`,
the file `server-tokens.json` next to the settings) and sends it with every later log-on
(`LogOnRequest.token`). The server stores only its SHA-256 hash. The token is the identity of
the user: a log-on with a known token is the same user again and replaces a stale connection
that the server has not yet noticed; a token the server does not know is refused with
`LogOnResponse.UNKNOWN_TOKEN`, on which the client logs on once more as a new user. The log-on
name is only a label: it is unique regardless of case, at most 32 characters, and can be
changed at any time with `RenameCommandToServer`, without logging on again (the server answers
with `SetNameCommandToClient`). Tokens travel unencrypted, like the host token.

**Seats.** The seats are the players of the running game, and a seat's index is the player id.
Each seat has a state, shown to everyone in `SetSeatsCommandToClient`: *open* (no owner),
*held* (its owner is logged on) or *reserved* (its owner has lost the connection). A seat is
owned by the token hash of its owner, kept in the seat's `PlayerAccount` and saved with the
game. A user holds at most one seat.

- A user who joins takes an open seat by name, or the first open one. Nobody creates a
  player by joining; a latecomer can only take a seat that is open, so the host starts a
  game with extra open seats (`NewGameCommandToServer.extraSeats`, named "Open seat N").
- A seat whose owner loses the connection stays reserved for that owner until the host
  releases it. The owner comes back by logging on with the token; even a log-on after a
  restart of the server finds the seat in a loaded game, since the hash is saved.
- A user who leaves opens the seat at once. A rename changes the name of the player, too
  (the server's `RenamePlayerMove`, which clients may not send).
- The host releases a seat with `ReleaseSeatCommandToServer`; with *kick* the user is also
  barred from taking that seat again.

**The host** is the user who logs on with the host token of the server (the `hostToken` of
`GameServer`'s constructor, a secret that `LocalServer.start` makes new at every start).
`LogOnRequest` carries it as an optional field. A log-on without a token is an ordinary
user; a wrong token is refused ("Incorrect host token."). The host is a normal player: there
is no reserved seat, and the host joins like everybody else.

A server has at most one host at a time, and that is an invariant of the server, not a
convention of the clients. `Lobby` keeps a single host user id: it is set only by a log-on
with the right token and cleared when that user logs off, whatever the reason. A log-on with
the token while a host is logged on is refused ("A host is already logged on."), unless the
user logs on again with their own token and so replaces their own stale connection. The host
role never moves to another user, and the server without a host stays without one until the
token is presented again. The token is compared in constant time and never appears in a log
(`LogOnRequest.toString` prints the user name only). Only the host may start, load, save,
and prepare games, release and kick users, ask for the server statistics
(`RequestServerStatsCommandToServer`), and change the game speed (checked in
`GameServer.applyClientMove`); other users get "Only the host may do that." (or the matching
text). `LogOnResponse` tells the client whether it is the host, and
`SetConnectedPlayersCommandToClient` tells everyone who is logged on and who the host is. A
server without a host token, as created in tests, has no host and can only start and load
games through the `GameServer` methods.

The host token reaches the host in the way that suits the place. The application's own
launcher gets it from `LocalServer.start` and uses it automatically, so a player who
hosts a game becomes its host. The application also writes it to the file `host-token-<port>`
in the user data folder (`HostTokenFile`), readable by its owner only and removed when the
server stops, so that another process of the same user, such as a `--client` joining a
`--server` on this computer, can read it; the launcher's join page has a "Host token"
field for it. An operator of a remote server gets the token from that server's machine the
same way. The file is only how the token is handed over: the server knows nothing about it.

**Games and their seats.** Before a game, the lobby shows a roster: the users who joined the
next new game (`SetSeatsCommandToClient.Phase.ROSTER`). A new game gives a player to each
holder of a seat of the running game who is logged on, in seat order, then to the roster in
the order they joined, then one open seat per extra seat. A saved game is first prepared: the
host sends `PrepareLoadGameCommandToServer`, the server reads the game and sends everyone its
seats (`Phase.PREPARED`). Users whose token owns a seat hold it; the others take open seats
or change seats, and the host releases reserved ones. When the host loads the game, each
seat goes to the user who holds it. A game loaded without being prepared seats only the users
whose token owns a seat. Games saved before tokens remembered passwords instead, which are
ignored: they load with open seats.

**The server console** (`client.view.game.ServerConsole`, from the Server menu and the
launcher's lobby page) shows the seats and users of the server, lets everyone join, leave, take
a seat, and rename, and lets the host release, kick, and see the statistics (uptime, users,
seats, game ticks, memory). It is a view of `ServerViewModel`, which only uses the protocol,
so it works the same for a local and a remote server.

The launcher follows the same path for hosting and joining: the player enters a
name and the server (for hosting and the server-only role, the local server's port; the
local server is then started and the client logs on to it with its host token), the client
logs on, and the lobby page shows who is logged on and the seats. Hosting joins the game
automatically; a guest presses "Join game". The host chooses a scenario or saved game from the
server's lists and starts it with the number of extra seats; selecting a saved game prepares
it. The launcher closes when the client's world arrives. In the server-only role it stays on
the lobby page until the user closes it.

The lobby messages are, to the server: `JoinGameCommandToServer` (a seat name, or none for
the first open seat), `LeaveGameCommandToServer`, `RenameCommandToServer`,
`ReleaseSeatCommandToServer` (seat name and whether to kick; host only),
`RequestServerStatsCommandToServer` (host only), `ShutdownCommandToServer` (host only; the
server stops only if its owner allows it: the headless `ServerMain` does, the server inside the
desktop application refuses, through `GameServer.setShutdownHandler`), and `NewGameCommandToServer` (scenario and
extra seats). To the client: `SetSeatsCommandToClient` (phase, saved game name, and the
seats with their holders and states), `SetNameCommandToClient` (confirms the user's name),
`SetServerStatsCommandToClient` (uptime, users, connections, seat counts, ticks, memory),
`SetConnectedPlayersCommandToClient`, and `NoSeatCommandToClient`. A command that fails
comes back as a `ShowMessageCommandToClient` to its sender only. The server handles all
commands one at a time on its update path, so of two simultaneous claims of one seat the
first processed wins and the other gets that message.

The two sides hold different kinds of connection: the client a
`ConnectionToServer`, the server a `ConnectionToClient` per client. Both wrap a
`util.net.Connection`, apply `NetworkLimits.MESSAGE_FILTER`, carry out the
log-on, and afterwards only send messages of their own direction and only
return received messages of the other.

After log-on, everything client and server exchange is a message of
`network.message`: a client sends only `MessageToServer`s and the server only
`MessageToClient`s. Both interfaces are sealed, and the messages are plain
records without behavior: commands do not execute themselves. Each side handles
what it receives in one exhaustive `switch` (`GameServer.handle`,
`ClientSession.processMessage`), so a new kind of message does not compile
until both sides handle it. Moves travel wrapped: `MoveToServer` and
`MoveGeneratorToServer` from a client, `MoveToClient` from the server, which
answers each move and move generator of a client with a `MoveReplyToClient`. A
received object that is not a message of its direction is logged and dropped by
the connection. Records run their canonical constructor when they are
deserialized, so the checks in those constructors also apply to every message
received over the network.

A `Connection` sends each message, move or command, as its own block: its
length, then the message serialized by its own object stream. The receiver
refuses a block that is too long before reading it and decodes each block with
its own stream, so the deserialization limits (`SerializationFilter`) apply to
each message. The JDK counts references and bytes over the whole life of a
stream, so with one stream per connection a long game would eventually exceed
the limits and lose its connection.

#### Keeping a client in sync

The server's world is authoritative. Moves cannot be undone, so a client cannot
take back a pre-committed move that the server rejects; its world then contains
a change the server's does not. The precommitter reports itself out of sync
when this happens, and when the server accepts a move that the client still
cannot apply. The client then sends a `RequestWorldCommandToServer` once, and
the server answers that connection with its whole world
(`ResyncWorldCommandToClient`). The client replaces its world with it as it is.
The server handled everything the client sent before the request first, so
the moves still unanswered when the world arrives are exactly the ones the
server handles after it; the client pre-commits them again on the new world,
in order (`MovePrecommitter.carryOverTo`). This applies to every world the
server sends, including new and loaded games (`SetWorldCommandToClient`).
When the server rejects a move the player already saw happen, the client also
shows the server's reason in the status bar for a few seconds
(`ClientSession.moveRejected`).

A resync swaps the world in place: the services and renderers read the session's
world (`ClientSession.getWorld`), a `ReplaceableWorld` that keeps its identity
and reads from the client's current world, so they keep their state, such as
the map position and the build mode. The client then
reports every tile as changed, which redraws the maps and labels, and cancels a
track route being dragged, because it was planned on the old world. Open
dialogs are modal and keep showing what they read when they opened; their
actions use the current world. The swap needs a world of the same game: the
renderers must fit it, the map size must be the same, and the local player
must be in it; otherwise, and for new and loaded games, the client rebuilds
its game views. So views may read data that is fixed for a game (the map size
and the terrain, track, cargo, and engine types) once, at construction, but
must read everything else from the game session's world when they need it.

Not yet done: moves the server sends to a client (other players' moves and the
server's own, such as time and trains) are checked on the client, but only to
log a warning when they are not applicable; they are applied either way. A
server move that is not applicable on the client is also a sign that the worlds
differ, and the proposal is to skip it instead of applying it and mark the
client out of sync, which requests the server's world. The risk is that some
server moves might not pass their own check on clients even in a normal game,
for example because of pre-committed moves the server has not answered yet;
each of them would then request the whole world. Before turning this on, use
the logged warnings of a game session to see how often such moves occur.

#### Threads

The rule that matters most: **only the game thread touches a client's `World`**, and
only the server's lock guards the server's.

- **JavaFX application thread:** the views and the view models. They never read the
  world; they get immutable snapshots and results from the services, through the
  `UiExecutor` (`FxUiExecutor` in the application, a direct executor in tests).
- **Game thread** ("FreeRails game", one per game, not a daemon): the `GameExecutor`
  (`concurrent.GameThread`). The session, its world, the move pre-commitment, the services,
  the network sends, and the `MapFrameRenderer` are confined to it, and the `GameLoop`
  ticks on it. A task submitted on the game thread runs at once.
- **Connection reader** ("Connection Inbound Message Reader", a daemon, one per
  connection, in `util.net.Connection`): reads and decodes the incoming messages and
  queues them; it touches no game state. The game thread takes the queued messages in
  each tick, and the server in each update.
- **Virtual threads of `LocalServer`** (`Start.EmbeddedLocalServer`): start the local
  server for the launcher, so it never waits for the server; their futures
  complete on those threads, and the launcher moves the results to the JavaFX
  application thread.
- **Server threads** (daemons, in `ServerHost`): "Game Server" updates the server at a
  fixed interval; "Server Connection Acceptor" and "Server Connection Dispatcher" accept
  sockets and hand each to a virtual "Client Log-on" thread, which waits for the log-on
  without holding the server's lock. Every other server method runs under the
  `GameServer` lock.
- **Audio:** Java Sound calls `ClipSoundService` on its own threads when a clip stops;
  the service keeps its own synchronization.


## Persistence and game-state contracts

The default on-disk saved-game store (`FileSavedGameStore`) lists, loads, and writes `.sav`
files in the user's `FreeRails User Data` folder. The `.sav` suffix is its own concern: the
names it lists and accepts are plain game names, and the client never adds or strips a
suffix. A save-game file contains a `SavedGame`: the world and the players' accounts
(`PlayerAccount`). The game simulation holds no state that needs saving.

### Savegame compatibility

FreeRails is currently in active development. Changes to persisted game state do not need
to support pre-existing savegames; development should always assume that no pre-existing
savegames need to be loaded.

Instead, incompatible savegames must be rejected cleanly. `FileSavedGameStore` writes a
gzipped Java object stream containing a magic number, the `FORMAT_VERSION`, the build
version that wrote the file (informational only), and the `SavedGame`. Loading rejects
files with a different magic number or format version with an `IOException` that names
both builds. Saves are written to a temporary file and then moved into place, so a failed
save never damages an existing savegame.

`SaveGameFormatTest` describes the serialized structure of every FreeRails class that can
be stored in a savegame and compares it with
`core/src/test/resources/freerails/io/savegame/savegame-format.txt`. When it fails, the
savegame structure changed: bump `FileSavedGameStore.FORMAT_VERSION` and regenerate the
golden file with
`./gradlew :core:test --tests freerails.io.savegame.SaveGameFormatTest -Dfreerails.updateSaveGameFormat=true`.
Do not edit the golden file by hand or regenerate it without bumping the version. A class
that is only reachable through a field of type `Object` or `Serializable` is not found
automatically; add it to `SaveGameFormatTest.EXTRA_ROOTS`.

Because this test decides compatibility, all `serialVersionUID`s are `1L`; do not use
generated values. Savegames and network connections are deserialized through the shared
`SerializationFilter` allowlist (FreeRails classes plus standard value and container
classes). A new serializable type outside `freerails.*` must be added there.

A future option is to replace Java serialization for savegames with an explicit,
non-Java-serialization format such as JSON with a versioned schema. It would make savegames
readable and diffable, decouple them from class internals, remove the deserialization attack
surface, and allow migrations should savegame compatibility become a goal. It is not
pursued while compatibility with older savegames is not required.

### Moves and world state

Treat a `Move` as one coherent game action. Moves cross the client/server boundary, so
they should be serializable, immutable, logically comparable, and refer to world objects
through stable identifiers or positions. `applicable` checks a move against an
`UnmodifiableWorld` without changing the state; `apply` performs the change on `World`.
The caller checks a move with `applicable` before it applies it, and `apply` does not
check again: applying a move that is not applicable is a programming error. Checking
once also keeps the rule of `CompositeMove`, whose components are checked against the
world before the action, not against the world the earlier components have changed.
A move holds its result: applying it must have the same effect in every world it is
applied to. Random choices, such as how the cities grow at the end of a year, are made
by the generator on the server, and the move only carries the resulting changes.

Prefer simple moves as building blocks, and build complex effects by combining
them in a `CompositeMove`, usually in a move generator. For example, buying a
train, building an industry or an engine shop, and building track are each the
effect moves plus `AddTransactionMove`s for the charges, combined into one
`CompositeMove`.

A `CompositeMove` checks every component against the same original world and
then applies them in order, so a component cannot rely on an earlier one to
become applicable, and the components must not interfere with each other.
Avoid overlapping effects, such as track changes on the same or neighboring
tiles, terrain and track changes on the same tile, or updates to the same
field of the same train. Which moves may be combined is a semantic contract,
not a property that can be reliably inferred from move classes; the generator
that combines them is responsible for it. A `CompositeMove` has at least two
components, contains no `CompositeMove`, and has at least one component that
is not a check. `CompositeMove.of` combines moves: it takes the components of
composite moves in their place, and returns a single move as it is.

Conditions on the action as a whole are `CheckMove`s among the components: a
check may fail, but applying it changes nothing, and the composite move does
not apply it again after the other components. `RequireFundsMove` checks that
a player can afford the total of an action's charges, which the charges cannot
check one by one because each is checked against the balance before any of them
is applied. `RequireTrackConnectionMove` checks that a new track section
connects to existing track, if the rules require it; `TrackMoves`
builds a section as the track changes on both tiles plus this check.

Prefer a `CheckMove` among the components over a flag or an extra condition
inside a simple move. A check keeps the simple move simple, says what is checked
in its type, and can cover several components at once. For example,
`AddTransactionMove` only adds a transaction; a charge the player must afford is
`AddTransactionMove.affordable`, which combines the charge with a
`RequireFundsMove` for its amount.

`CompositeMove`s are generated on the server and trusted; clients send move
generators instead. If clients ever need to send composite moves, the server
must check them component by component on a copy of its world, which is not
implemented. Write a dedicated move class only when the parts would be invalid
on their own, such as `DemolishStationMove`, which checks that its track
change, station removal, and the owner's train-schedule updates form one
consistent station removal, or when a client sends the move and it has a rule
to enforce, such as `ChangeTrainScheduleMove`.

Containers implement `ContainerMove`, which gives read-only access to the
component moves. Code that inspects moves, such as the client's `MoveDispatcher` and
`GameEventNotifier`, uses `ContainerMove.leaves` to look into nested containers
instead of checking for one container class. The client reports cargo
deliveries from the `CargoDeliveryTransaction`s inside the train moves the server
broadcasts, and plays a whistle when the player's train moves away from a station stop.

`UnmodifiableWorld` collection getters return live, unmodifiable views: changes made
through the world are visible through previously obtained views, but the views do not
allow adding or removing elements. This is a shallow read-only boundary, not a deep
immutable snapshot. Returned entities and state objects (including trains and stations)
may be mutable and may expose the underlying world state.

Preserve game-state invariants when applying moves. For example, a track connection is
represented on both neighboring tiles, so track changes must use the appropriate paired
track operations rather than changing one side alone. Likewise, station track and
its station are removed together: a `ChangeTrackPieceMove` on its own refuses to
remove station track, and `DemolishStationMove` checks that the track change,
station removal, and schedule updates belong together. Consider scenario loading and saving when
changing persisted data, and serialization compatibility for data transmitted between
clients and servers.

Track ownership is checked against the player making a track change, by
`Rules.checkTrackChange` from `ChangeTrackPieceMove`. Track moves never transfer
ownership: new track belongs to its builder, and existing track keeps its owner
through every change. A player may change their own track freely. On another
player's track, a player may only add connections if
`canConnectToOtherPlayersTracks` is set, and only remove connections or whole
pieces if `canRemoveOtherPlayersTracks` is set; changing its track type
(upgrading it or building a station on it) is never allowed, and only the owner
may remove a station. The track-piece calculations behind track moves live in
`TrackPiece`; `TrackMoves` builds the moves from them.

Track bookkeeping and prices are calculated by `model.construction.TrackCosts` and added to
track moves by `TrackCharges`. For
every player and track type, the `TRACK` transaction quantities add up to the
length of that type on the tiles the player owns; yearly maintenance, the
balance-sheet track value, and `Statistics.hasAnyTrackBeenBuilt` rely on
this. Quantities are booked on the owner of the track, also when another player
changes it, and a change of track type moves the length from the old type to the
new one. The acting player pays: the purchasing price and terrain construction cost
for added length; half the purchasing price back for removed length; and, for a
change of track type (upgrade, station, or bridge), the difference in purchasing
price if the new type costs more. Each tile that gets a track type it did not have
before, built new or changed, also pays that type's `fixedCost` from
`track_types.json` once (stations, bridges, and tunnels have one; removal refunds
none of it). The player must be able to afford all charges of a track change
together: one `RequireFundsMove` covers their total.
`TrackBookkeepingTest` checks the quantities against the map.

### Track model

The map is a rectangular grid of square tiles. Every tile that is not on the
map border has exactly eight neighbors. A neighbor can be named either by its
compass direction from the center tile or by its grid offset. With a tile at
column `x` and row `y`, north is `(x, y - 1)`, east is `(x + 1, y)`, south is
`(x, y + 1)`, and west is `(x - 1, y)`; the diagonal neighbors combine these
offsets. `model.map.TileTransition` defines the eight directions, their offsets, and their
configuration bits.

The track network consists of track pieces. Each piece connects two
neighboring tiles. A diagonal connection is about 1.41 (the square root of 2)
times as long as a horizontal or vertical one. Track pieces have no direction:
any train can use them both ways.

Each tile stores its track as a track configuration, an 8-bit mask with one bit
per neighbor that the tile connects to. Bit zero is north and the bits increase
clockwise:

- North: bit 0, value 1
- North-east: bit 1, value 2
- East: bit 2, value 4
- South-east: bit 3, value 8
- South: bit 4, value 16
- South-west: bit 5, value 32
- West: bit 6, value 64
- North-west: bit 7, value 128

Scenario templates use standard binary string order, with the least-significant
bit at the right. For example:

- `00010001`: straight north-south track
- `00011001`: north-south track with a branch to the south-east
- `10000010`: a V shape opening upward, connecting north-west and north-east

The renderer draws each tile from its configuration. A tile without a track
piece has no track. A station replaces existing track and requires at least one
directional connection.

Track configurations on neighboring tiles depend on each other. When a tile
connects toward a neighbor, that neighbor must also connect back to the tile.
Code must therefore never change a configuration directly. It adds or removes
whole track pieces, which update both tiles together.

Train path finding works on a graph whose nodes are tiles and whose edges are
track pieces. When the player builds a longer stretch of new track, the route
is also planned by path finding over candidate track pieces.

### Planned: train crashes

Train crashes are not modelled yet. Trains currently pass through each other,
which matches the "No Collision Operation" mode of the original *Railroad Tycoon*
(`docs/inspiration_railroad_tycoon_1.md`). Collisions belong to dispatcher operation, where
trains obey block signals, so crashes depend on signals being implemented first.
`TrainState.CRASHED` exists (and is part of the savegame format) but is never set.
The explosion frames (`graphics/explosion/explode1.png` to `explode15.png`) and the
sound `sounds/traincrash.wav` are kept as resources but are not loaded by any code.

A crash feature needs:

- Detection on the server: find conflicts between trains (and other causes such
  as washed-out bridges) while trains move, and apply a move that sets the
  affected trains to `CRASHED` and records the game time of the crash.
- Terrain changes that remove track, such as a flood turning land into water:
  combine the track (and station) removal moves with a `ChangeTileMove`.
  `ChangeTileMove` itself never changes track and is refused when the kept
  track is not allowed on the new terrain.
- Crash state in the motion model: carry the crash and its time in `TrainMotion`
  and `TrainPositionOnMap` so that every client sees the same state.
- Time-based animation: the client derives the explosion frame from the game time
  since the crash, never from a counter changed while painting, so the animation
  does not depend on the repaint rate.
- One-time sound: play the crash sound once per crash event, for example when the
  client receives the move, not from the paint loop.
- Rendering: a crash painter in `TrainRenderer` that loads the explosion frames
  through `GraphicsAssets` and draws them along the train's position.
- Consequences: decide what happens to a crashed train afterwards (removal,
  lost cargo, costs, a newspaper headline) and how players are notified.

## Development and code style

### Code and tests

- Follow the existing package structure and nearby code conventions, preserving the
  architecture and package boundaries described above.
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
  console. Use the project logger for diagnostics, which are written to
  `freerails.log` in the user's `FreeRails User Data` folder. Avoid swallowed
  errors. Logged exception traces omit frames from configured Java runtime and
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

## Build and run

The project targets JDK 21. Install a JDK 21 or newer and use the included Gradle wrapper
from the repository root:

```shell
.\gradlew.bat test
.\gradlew.bat check
.\gradlew.bat :client:run
.\gradlew.bat :client:run --args="--client"
.\gradlew.bat :core:run --args="--port 55000"
```

On Unix-like systems, use `./gradlew` instead of `.\gradlew.bat`. `:client:run` starts the
desktop application and `:core:run` the headless server.

`.\gradlew.bat :client:generateTrackTiles` draws the track tile images and writes them
over the game's track graphics in
`client/src/main/resources/freerails/client/graphics/track`.

### Distributions

- **Headless server:** `.\gradlew.bat :core:distZip` builds `core/build/distributions/
  freerails-server-<version>.zip`. It holds the module jars and the start script
  `bin/freerails-server [--port <port>] [--local-only]`, needs a Java 21 runtime but no
  JavaFX, and runs on any operating system. The server is open to the network unless
  `--local-only` is given, and writes its host token to the file `host-token-<port>` in
  `FreeRails User Data` in the user's home folder. It runs until Ctrl+C or `kill`, until the
  host presses "Shut down server" in the server console, or until `bin/freerails-server
  --stop [--port <port>]` is run by the same user, which reads the token file, logs on as the
  host, and sends `ShutdownCommandToServer`. All of these run the shutdown hook, which stops the
  server, removes the token file, and releases the lock.
- **Desktop application:** `.\gradlew.bat :client:distZip` builds
  `client/build/distributions/freerails-<version>-<os>.zip` with the start script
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

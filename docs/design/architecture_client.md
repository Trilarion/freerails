# Client Architecture

This document describes the `client` project: the desktop client `freerails.client` and the
desktop application `freerails.desktop`. The [overview](overview.md) lists which top-level
packages may depend on each other and where libraries may be used, and
[client_server.md](client_server.md) describes how the client works together with the server.

## Design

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
  its world, is confined to the game thread (see [Threads](#threads)).
- The runtime, `GameClient`, runs the model side without a user interface: it
  owns the session and the game thread, creates the services of each game, and
  tells the view models what happens. The view models reach the model side only
  through it and the services.
- `render` draws the map frames on the game thread from a request of the map
  view model; the view shows the finished pixels.
- The client keeps its own full copy of the game model. The model signals
  changes to the session's listeners.

## Layers

`freerails.client` is split by layer:

The classes named here are the main ones of each package, not a complete list.

- `client.view`: the JavaFX views, which build the controls, bind them to the view
  models, and pass the input on. `view.launcher` holds the launcher window, `view.game`
  the game window (`GameWindow` with `GameMenus`, `SidePanel`, its tabs `BuildPanel`,
  `BrokerPanel`, and `ReportsPanel`, the `TrainReportDialog`, the `ServerConsole`, and the
  `Shortcuts`), `view.map` the `MapView` and its
  key bindings, and `view.dialog` one class per game dialog. The root holds `FxUiExecutor`
  and `AppIcon`, which every window that is not a dialog adds.
- `client.viewmodel`: the state and commands of the views as JavaFX bean properties,
  confined to the JavaFX application thread and without `Platform` calls.
  `viewmodel.launcher` holds the `LauncherViewModel` with its `LaunchForm`, `ServerChoice`,
  and `GameChoice`; `viewmodel.game` the `ServerViewModel` (lobby, seats, and
  server console), the
  `GameViewModel`, the game window's view of a running client, the `DiagnosticsViewModel`
  (the [load](client_server.md#measuring-the-load) of the client in the status bar), `Manual`,
  which finds the player manual next to the jars, and the
  `GameViewModelSet` of each new game with the view models of the build panel, status
  bar, tile texts, train list, station list, station report, train report, and dialogs (building trains,
  engine shops, and industries, and saving and loading games); `viewmodel.map` the
  `MapViewModel` (the cursor, the map input, the frames, and the map names), the
  `GameOptions`, and the scrolling arithmetic (`MapViewport` and `MapGeometry`, which
  holds the zoom level);
  `viewmodel.report` the broker and report view models, which lay out the
  figures for display. The root holds `UiResults`, which hands service results to the user
  interface thread.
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
  game; `render.asset` loads images and holds the tile geometry of each `ZoomLevel`;
  `render.track` draws single track pieces; `render.terrain` draws the terrain with its towns and
  industries in the background (see [Terrain](#terrain)); `render.map` the layers and overlays of a
  map.
  The detail map draws everything that is not part of the world, such as the cursor
  and the planned track, from one immutable `MapOverlay` per frame, so the
  renderers read no client state of their own.
  `render.frame.MapFrameRenderer` renders whole frames of both maps on the game thread
  from a `MapFrameRequest` and returns their pixels as a `RenderedFrame`.
  Scrolling does not wait for frames: `MapView` places each frame where it belongs on the map,
  and the scroll pane moves it. A frame therefore covers more than the visible part. What moves,
  such as trains and the cursor, may be some frames old while the map scrolls, but is at the
  right place on the map. The texts of `MapMessages` come with the frame, and the view keeps them
  in place.
- `client.session`: the connection to the server and the local game: the
  `ClientSession`, which tells `SessionListener`s about new worlds, rejections,
  messages, game lists, and a lost connection; the `GameSession` that the services
  read; the pre-commitment of moves; and the `MoveDispatcher` that hands applied
  moves to listeners.
- `client.concurrent`: the threading interfaces `UiExecutor` and `GameExecutor`, the
  `GameThread` of a game, and the `GameLoop` that updates the game on it every 25 ms.
- `client.audio`: the `SoundService` and the `Sound`s.
- `client.format`: the text formats of money and game dates.
- `client.i18n`: the texts of the user interface in the chosen language (`Messages`) and the
  translated names from the scenarios (`ScenarioNames`), see [translation.md](translation.md).
- `client.settings`: the user's `ClientSettings` with the `Language`, and the `SettingsStore` that
  reads and writes them as JSON. If the settings file is damaged when the application starts, the
  defaults are used and the file is renamed (`settings.json.damaged`). A file that cannot be read
  or renamed, or that has a later version of the format, is left alone, and the settings are not
  saved in that session. The launcher tells the user.
- the root package with the composition root `ClientApplication`, which loads the
  settings, sets the language, creates the launcher's view model and, for each connection, the
  `GameClient` and its `GameViewModel` with the `GameOptions`, which keep their changes in the
  settings, and starts the launcher.

Each client layer uses only the layers below it, in the order `i18n`, `concurrent`,
`settings`, `audio`, and `format`, then `session`, `service`, `render`, `runtime`,
`viewmodel`, `view`, root.

## Dependencies between layers

Each layer may use only the layers listed for it, with their subpackages:

- `client.i18n`, `client.concurrent`, `client.settings`, and `client.audio`: no other client
  package.
- `client.format`: `i18n`.
- `client.session`: `i18n`, `concurrent`.
- `client.service` (root): package documentation only; nothing.
  - `service.host`: nothing.
  - `service.construction`: `i18n`, `session`, `concurrent`, `format`.
  - `service.game`: `i18n`, `session`, `concurrent`.
  - `service.notification`: `i18n`, `session`, `concurrent`, `audio`, `format`.
- `client.render`, whose packages each have their own rule:
  - `render.asset`: nothing.
  - `render.track` and `render.terrain`: `render.asset`.
  - `render` (root): `render.asset`, `render.track`.
  - `render.map`: the three above and the `render` root, `service.construction`.
  - `render.map.detail`: `render.map`, the `render` root, `render.asset`, `render.terrain`,
    `render.track`, `service.construction`.
  - `render.map.overview`: `render.map`.
  - `render.frame`: `render.asset`, `render.map`, `render.map.detail`.
- `client.runtime`: `i18n`, `render`, `service`, `session`, `concurrent`, `audio`.
- `client.viewmodel`: `i18n`, `runtime`, `service`, `render`, `session`, `concurrent`,
  `settings`, `audio`, `format`, and its own packages. The view models reach the game
  through the `GameClient` and the services and use `render` for types, such as the
  `MapFrameRequest`. From `session` they use only the `SessionListener` interface and
  its types, to follow the server; they subscribe through the `GameClient`, which calls
  them on the JavaFX application thread, and never call the session.
- `client.view`: `i18n`, `viewmodel`, the types of `service` and `render` (such as `BuildMode`
  and `RenderedFrame`), `concurrent`, `settings`, `audio`, and its own packages; not
  `session`.
  Views reach the game only through view models.
- the `client` root (`ClientApplication`): every layer.

Inside `viewmodel` and `view` the packages may use each other.

## Writing a view model

A view model is a plain Java class that tests can create without the JavaFX toolkit (see
[Code and tests](../../AGENTS.md#code-and-tests)). It follows these rules:

- **State.** It keeps its state in private `ReadOnly…Wrapper`s and exposes them as
  `ReadOnly…Property`s or unmodifiable observable lists, which the views bind to. Only
  the user's input is exposed as writable properties, such as the fields of the launch
  form, the game options, or the broker's target; the views bind them bidirectionally.
- **Display text.** It turns the data of the services into what the views show:
  formatted money and dates (`client.format`), labels, and tables. The services return
  data without display text, and the views add no text of their own beyond fixed
  captions.
- **Commands.** The input arrives as plain public methods, such as `join()`,
  `buildIndustry(choice)`, or `setSpeed(speed)`. A method checks the input, calls a
  service, and hands the result to the user interface thread with `UiResults.handle`. A
  failure becomes a message for the player: in a game it is passed to the
  `Consumer<String>` of errors the view model was given, which shows it in the status
  bar, and the launcher shows it in its `statusProperty`. A command does not throw an
  exception at the view for a rejected input.
- **Choices and dialogs.** A command that needs the player to choose first takes a
  callback that shows the choices, such as `chooseIndustry(Consumer<List<IndustryChoice>>)`;
  `UiResults.offer` calls it, or reports the error if there is nothing to choose. The view
  passes a callback that opens the dialog, and the dialog calls the next command with the
  choice. A dialog that stays open, such as the train report, gets its own view model,
  created when it opens and dropped when it closes.
- **Updates.** View models start no timers or threads of their own. The game loop has
  `GameClient` report a refresh about every 250 ms, and `GameViewModel` passes it to the
  `GameViewModelSet`, which
  reads new snapshots from `GameQueries` and gives them to the view models through
  methods such as `show(snapshot)`. Expensive figures are read only while they are shown
  (`setShown`). Events, such as messages and a lost connection, arrive through the
  `GameClientListener` and the `SessionListener` in the same way.
- **Lifetime.** The view models of a game live in one `GameViewModelSet`, which
  `GameViewModel.viewModelsProperty` replaces for each new or loaded game. The views
  unbind from the old set and remove their listeners before they bind to the new one, as
  `GameWindow.showGame` does. View models only listen to each other within one set, so
  the old set is dropped as a whole and needs no closing. A view model that listens to
  something that outlives its set must remove that listener itself.
- **The views.** A view keeps no state that a decision depends on. It may keep only what
  belongs to the display: the controls and their layout, the focus order, the scroll
  position, and its bindings to the current view models.

## Terrain

The detailed map shows the terrain as one continuous picture, not as a grid of tile images.
`render.terrain` draws it from the terrain types and the track alone:

- **No random state.** What looks random, such as the bends of a river or the place of a tree, is
  calculated from the position on the map (`Noise`). So the same map always gives the same picture,
  and neighboring blocks fit together.
- **Blocks.** `BlockPainter` draws squares of 384 x 384 pixels, with a margin of two tiles that is
  calculated but not kept. It draws the ground first (`TerrainFields`, `Ground`), which takes most
  of the time and depends on the terrain only, and then the trees, towns, and industries, for which
  the track matters too. After track was built, the ground can be used again.
- **Kinds.** `TerrainKind` says by the name of a terrain type what is drawn. An unknown type is
  drawn by its category.
- **Looks.** A `TerrainStyle` has a `Palette` and is drawn either with light and shadow or with ink
  lines. The player's choice is a `MapStyle` in the `ClientSettings`, which cannot use `render`;
  `GameViewModel` translates it, and `GameClient` gives it to `TerrainBlocks` in the next tick. All
  blocks are then drawn again.
- **Variants.** The variant of a tile (see [Where game data and logic
  belong](architecture_core.md#where-game-data-and-logic-belong)) is not used.
- **Order and memory.** `TerrainBlocks` has the visible blocks drawn first, then the whole map at the
  farthest zoom level, then the margin around the visible part. The farthest level is kept and is
  shown enlarged where a closer block is missing. Of the closer levels about 100 MB are kept.
- **Changes.** `TerrainBlocks` compares changed tiles with its own copy of the map and has only the
  blocks drawn again that show a difference. Until then the old picture stays. How far a change can
  be seen is set by `TERRAIN_REACH` and `TRACK_REACH`, which `BlockPainterTest` checks.

## Desktop application

`freerails.desktop` holds the composition root of the desktop application, `Start`, which alone
creates the `io` implementations and the local server and passes them to
`ClientApplication.launch` as `LocalServer`.

- `freerails.desktop.Start` composes the JavaFX desktop client and optional local server. (The
  headless server, `freerails.app.ServerMain`, composes only the server.) Run with no arguments or
  `--both` to choose in the launcher between a server on this computer, which the launcher starts,
  and another server. `--client` offers only another server and `--server` only one on this
  computer, where the user does not play unless they choose to in the lobby. That server starts
  open to remote clients with `--server` and closed otherwise; this is a setting of the launcher
  ("Let other computers join"), which decides between listening on all network interfaces and on
  loopback only. Only one server runs per user and `--data-folder`: `--both` and `--server` take
  an exclusive lock on `server.lock` in the user's folder (`UserFolders`, `InstanceLock`), held
  until the application ends and released by the operating system after a crash. Clients are not
  limited. If the lock is taken, `--server` exits with a message, while a start with no arguments
  or `--both` continues as a client: `Start` gives the launcher a lookup of the running server
  (`RunningServer`, read from `RunningServerFile`), which the launcher joins as the server of this
  computer. An explicit `--client` gets no lookup, so it offers only another server.
- The JavaFX gameplay shell includes the map,
  overview, terrain and station details, track and station building, train
  production and schedule editing, save/load and exit dialogs, broker
  transactions, and financial reports.
- Build the distributions separately on each supported platform, so that they include that
  platform's JavaFX runtime (see
  [Distributions](overview.md#distributions)).

## Threads

The rule that matters most: **only the game thread touches a client's `World`**. The server's
world is guarded by the server's lock (see the
[server threads](client_server.md#threads)).

- **JavaFX application thread:** the views and the view models. They never read the
  world; they reach the game only through the services and get immutable snapshots and
  results from them, through the `UiExecutor` (`FxUiExecutor` in the application, a direct
  executor in tests).
- **Game thread** ("FreeRails game", one per game, not a daemon): the `GameExecutor`
  (`concurrent.GameThread`). The session, its world, the pre-committed moves, the services,
  the network sends, and the renderers are confined to it, so the client needs no lock. A
  task submitted on the game thread itself runs at once.
- **Terrain threads** ("FreeRails terrain", up to four): draw the blocks of the terrain for
  `TerrainBlocks`. They have the normal priority: with a low one they get no processor time while
  other programs are busy and cannot reach a safepoint, for which the whole virtual machine waits. In
  December 2026 that stopped the game for 2 to 5 seconds at a time, compared with at most
  0.12 s with the normal one. They never touch the world: the game thread gives them unchangeable
  copies of the tiles (`TerrainSnapshot`) and takes the finished pictures from a queue in each tick.
  `GameClient` creates them and ends them with the game.
- **Connection reader:** reads and queues the incoming messages (see the
  [threads of the connection](client_server.md#threads)). The game thread takes the queued
  messages in each tick.
- **Virtual threads of `LocalServer`** (`EmbeddedLocalServer`): start and stop the local
  server for the launcher, so it never waits for the server; their futures
  complete on those threads, and the launcher moves the results to the JavaFX
  application thread.
- **Audio:** Java Sound calls `ClipSoundService` on its own threads when a clip stops;
  the service keeps its own synchronization.

The `GameLoop` ticks on the game thread. Each tick updates the session and then runs the tick
participants: the track search, the refresh of the status bar, train list, tile texts, and
station report, and the rendering of the newest map frame that `MapViewModel` requested from the
`MapFrameRenderer`. An exception in a tick stops the loop and is shown in the status bar.

The broker and the reports are calculated from all transactions, so they are only read while
their tab is shown: at once when it is opened and then about every two seconds.

A game ends in this order: the view closes, the loop stops, the session disconnects, the game
thread ends, and the sound service closes. When the application ends, `Start` then stops the
server this process runs, releases the server lock, and exits, also if the client failed. It
waits for the server, which first finishes its current update and so a game being saved, but at
most 10 seconds. A shutdown hook does the same if the program is stopped from outside. A server
that runs on its own is not stopped when a client ends.

## Replacing the world

When the client is out of sync, the server sends its whole world again (see
[Keeping a client in sync](client_server.md#keeping-a-client-in-sync)).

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

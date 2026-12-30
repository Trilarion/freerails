# Core Architecture

This document describes the `core` project: the game model, moves, networking, persistence,
the server, and the shared utilities. The [overview](overview.md) lists which top-level
packages may depend on each other, and [client_server.md](client_server.md) describes how the
server works together with its clients.

## Packages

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
  use Gson (see the [library rules](overview.md#libraries)); `model` stays free of
  serialization annotations. Code in `util` does no logging; it reports problems to its
  callers through return values and exceptions. Its subpackages are listed below.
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
  runs one game at a time), and decides log-ons and seats; `ConnectedClients` keeps the
  connections of the logged-on users and sends messages to them. `ServerHost` runs a server:
  it updates it at a fixed interval and lets clients connect over the network.
  `server.simulation` advances a running game: its
  `GameSimulation` decides which of the server's own moves are due and hands them
  to the server, which applies them; it never changes the world itself. What the
  server needs from storage is defined in `server.storage`: the `GameStore` with its
  `GameEntry` list, the `GameData` of a scenario or saved game, and the `PlayerAccount`s it
  contains.
- `freerails.io` contains the file formats of persisted game data and implements
  `server.storage` with them: `io.scenario` holds the scenario JSON format
  (`ScenarioFiles`, `ScenarioJson`, `DefinitionFiles`) and the bundled scenarios (`ClasspathScenarioSource`);
  `io.game` holds the game files, which add the game state to that format (`GameArchive`,
  `StateFiles`, `WorldState`), and the `FileGameStore`, which offers both to the server.
  `io.game` uses `io.scenario`, not the other way round. The root package is empty. Neither the
  server nor the client knows these formats: the server sees only `server.storage`, and the
  client has no dependency on `io`.
- `freerails.app` holds the composition root of the headless server, `ServerMain`, the
  `ServerRunner` that runs a server for both applications, the `UserFolders` (the locations of the
  settings, the saved games, and the log), and the generated build `Version`. The root `freerails`
  package holds no production code.

## Dependencies within packages

Within `util`, each package may depend only on the packages listed for it:

- `util` (root): `Identifiable` and `IdentifiableUtils` (lookups by identifier);
  no subpackage.
- `util.geometry`: points, rectangles, segments, and 2D arrays; nothing.
- `util.color`: `ARGBColor`; nothing.
- `util.collections`: `CollectionUtils`, iterators, and `Pair`; nothing.
- `util.text`: `BinaryNumberFormatter`; nothing.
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
  - `move.game` (players, railroad names, clock, and game speed): nothing else.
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

Within `server`, `server.storage` uses no other `server` package, `server.simulation` uses
neither another `server` package nor `network`, and the `server` root may use both.

## Where game data and logic belong

Scenario configuration is represented by `freerails.model.scenario.ScenarioData`. It
aggregates the definition data and terrain map, and converts explicitly to and from
`World.Builder` and a world's terrain-only configuration.
`freerails.model.scenario.ScenarioWorldInitializer` builds the initial world from that
data, with a player for each name it is given; `PlayerSetup` adds a player with the
starting finances of a new player and an unused railroad name of the scenario
(`RailroadNames`), and `AddPlayerMove` uses it too. Player names, like
usernames on the server, must differ in more than case. Scenario JSON layout and
classpath resource access belong to
`freerails.io.scenario`, and the files of the game state to `freerails.io.game`. The server
requests both through its `GameStore` interface in `freerails.server.storage`, implemented by
the I/O layer and wired by the composition roots. The live state of a game is not part of
`ScenarioData`: a saved game has it in addition, as the `World` in its `GameData`.

A terrain type can have variants, which only look different: `variants` in
`terrain_types.json` is their number, 1 if missing. Each `TerrainTile` states its variant.
The server chooses it, each variant with the same probability: for all tiles when a game
starts, and for the tiles a city adds when it grows. An industry that a player builds gets the
first variant. Changing track keeps the variant. The client does not
use it at present: it draws [the terrain](architecture_client.md#terrain) as one picture in which no
two towns look the same anyway.

Economic value types belong under `freerails.model.economy` and transaction records
under `freerails.model.economy.transaction`. Calculations over the game world, such as
the broker, maintenance, statistics, and stock prices, belong under
`freerails.model.finance`, transaction aggregation in its `aggregator` subpackage, and
financial reports in its `reporting` subpackage. Reports are typed values, such as the
`BalanceSheet` and `IncomeStatement` records, the `Leaderboard`, and the `NetWorthHistory`;
they hold model values such as `Money`, not display text. Turning them into text
is the client's job (`client.viewmodel`).
How share prices are calculated is described in [Share prices](#share-prices).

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

### Share prices

`StockPriceCalculator` (in `freerails.model.finance`) gathers the inputs of each company,
and `StockPrice` (in `freerails.model.economy`) calculates its prices from them:

- **Net worth** at the start of the current year: the stock issued plus all transactions that
  are not purchases of items. Bonds and traded shares do not count. Items bought, such as track
  pieces, trains, and industries, keep their cost in the net worth, while the other construction
  costs, such as stations, bridges, engine shops, and the right of way, lower it.
- **Profit last year**: the transactions of the last year that do not involve items, without
  the stock issued, so those construction costs
  lower the profit of the year they were spent in. In the year of the company's
  first transaction it is `EconomyConstants.FIRST_YEAR_PROFIT`.
- **Weighted shares**: the shares held by the public count fully, those held by other
  railroads half, and the company's own treasury shares not at all.

The price per share is the book value per share plus five times the earnings per share:

```
price = (max(net worth, 0) + 5 × max(profit last year, 0)) / weighted shares
```

Losses lower the price only through the net worth, so the price never becomes negative. It is
calculated in cents, as a `SharePrice`, because `Money` counts whole units, and it is never less
than `EconomyConstants.MIN_STOCK_PRICE`, 5 cents, a hundredth of the issue price of $5. If
there are no weighted shares left, which the trade of the last bundle can cause, the price is
calculated as if one bundle were public.

Shares are traded in bundles of 10,000 at the price after the trade: buying raises the price
and selling lowers it. A company that buys back its own shares removes them from the
weighted shares, so its treasury prices move twice as much as the prices of shares traded with
other railroads. A bundle at any price in cents is worth whole units of `Money`, so the
transactions keep recording `Money`.

The income statement shows the gains on shares of other railroads sold (`IncomeStatement`), but
they count in neither the profit nor the net worth of the price: the trades are item transactions.
Counting them would make each railroad's price depend on the prices of the railroads it holds
shares of, and with shares held in each other, on its own.

`StockPrice` is the reference for the formula in the code; change it and this section together.

## Persistence and game-state contracts

A scenario and a saved game have the same format; a saved game is a scenario with game state.
`GameData` holds the `ScenarioData` and, for a saved game, the world and the players' accounts
(`PlayerAccount`). A saved game can be continued, and a new game can start from either. The game
simulation holds no state that needs saving.

One bundled scenario, "Test Scenario (only for testing)", is a game in progress: a medium map with
all kinds of terrain, track, and stations, and four railroads with 86 trains. It is **only for testing and
not part of a released build**: `core/build.gradle` leaves its file, `test_scenario.freerails.zip` in
`core/src/main/resources/freerails/data/scenario`, out of the jar unless Gradle starts the game, as
with `run`, and builds no distribution. Without the file the scenario is not offered.
`TestScenarioBuilder` in the tests of `core` builds it. After a change of
`FORMAT_VERSION` or of the scenario definitions, `TestScenarioTest` fails until the file is written again:

```shell
.\gradlew.bat :core:test --tests freerails.io.game.TestScenarioTest -Dfreerails.updateTestScenario=true
```

`FileGameStore` offers the bundled scenarios, which cannot be replaced, and the files ending in
`.freerails.zip` in the user's folder for saved games
([locations](overview.md#files-of-the-user)). The suffix is its own concern: the
names it lists and accepts are plain game names, unique among scenarios and saved games, and the
client never adds or strips a suffix. A game file is a zip file with these JSON files:

- `game.json`: the `FORMAT_VERSION`, the build that wrote the file (informational only), and the
  game speed.
- The scenario files of `ScenarioFiles`: `engines.json`, `cargo_types.json`,
  `terrain_types.json`, `track_types.json`, `rules.json`, `sentiments.json`, `cities.json`,
  `railroad_names.json` (the names railroads can get at the start), `map.json` (the terrain types
  of the tiles), and `scenario_settings.json` (clock, current
  sentiment, city growth). The bundled scenarios share these files, except for the map and the
  cities, whose resources have the name of the map in front.
- `tiles.json`: the terrain variants and the track. This file makes a game file a saved game.
- `players.json`: the players in the order of their ids, with the token hashes of the seat
  owners, whether the computer controls the player, and the name of the railroad.
- `player_<id>.json` for each player: stations, engine shops, trains, and transactions. The
  balance is the sum of the transactions.

Without `tiles.json`, as for the bundled scenarios, a new game takes the terrain from `map.json`
and gives each city random town, industry, and resource tiles (`ScenarioWorldInitializer`). With it,
the map stays exactly as it is.

All files are defined by records that mirror the JSON, not by the model classes: the scenario
files by those in `DefinitionFiles`, which also convert the definitions, and the state files by
those in `StateFiles`, which `WorldState` converts from and to the world. Gson sees only these
records, so model values are always created and checked by their constructors. A definition that
lacks a property is refused, except for the `variants` and the `industryBuildCost` of a terrain
type.

### Savegame compatibility

FreeRails is currently in active development. Changes to persisted game state do not need
to support pre-existing savegames; development should always assume that no pre-existing
savegames need to be loaded.

Instead, incompatible savegames must be rejected cleanly. `GameArchive` rejects files with a
different format version with an `IOException` that names both builds, and files with missing or
invalid content with one that names the problem. It also refuses to unpack more than 4 GB. Saves
are written to a temporary file and then moved into place, so a failed save never damages an
existing savegame.

`GameFormatTest` describes the files of a savegame and the structure of every FreeRails type
written to them and compares it with
`core/src/test/resources/freerails/io/game/game-format.txt`. When it fails, the format changed:
bump `GameArchive.FORMAT_VERSION` and regenerate the golden file with
`./gradlew :core:test --tests freerails.io.game.GameFormatTest -Dfreerails.updateSaveGameFormat=true`.
Do not edit the golden file by hand or regenerate it without bumping the version. State that is
added to the world must also be added to `StateFiles` and `WorldState`; `WorldStateTest` checks
that a restored world equals the original and continues identically, so extend its world, too.

Java serialization is used only between client and server. All `serialVersionUID`s are `1L`; do
not use generated values. Network connections are deserialized through the shared
`SerializationFilter` allowlist (FreeRails classes plus standard value and container
classes). A new serializable type outside `freerails.*` must be added there.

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

Clients can never send `CompositeMove`s; they must always send move generators instead.
`CompositeMove`s are generated on the server and trusted, so `CompositeMove` must not
implement `ClientMove`, and the server refuses one that arrives from a client.

Write a dedicated move class only when the parts would be invalid on their own,
such as `DemolishStationMove`, which checks that its track change, station removal, and the
owner's train-schedule updates form one consistent station removal, or when a client sends
the move and it has a rule to enforce, such as `ChangeTrainScheduleMove`.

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
new one. The acting player pays: the purchasing price and the terrain's right-of-way
cost (`trackConstructionCostPerMile` in `terrain_types.json`) for added length; half the
purchasing price back for removed length; and, for a change of track type (upgrade,
station, or bridge), the difference in purchasing price if the new type costs more.
Each tile that gets a track type it did not have before, built new or changed, also pays
that type's `fixedCost` from `track_types.json` once (stations, bridges, and
tunnels have one; removal refunds none of it). The player must be able to afford all
charges of a track change together: one `RequireFundsMove` covers their total.
The client shows the price of planned track with `TrackCharges.priceOf`, which uses the same
calculation. `TrackBookkeepingTest` checks the quantities against the map.

`BuildStationMoveGenerator` also upgrades a station in place, to a type with a larger radius
(`PlacementRules.checkStationUpgrade`): the move changes the track piece and, with
`UpdateStationCargoPolicyMove`, the supply and demand of the station, which stays the same
`Station`.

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

Train crashes are [planned](open_questions.md#train-crashes) but not modelled yet.

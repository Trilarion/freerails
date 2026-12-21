# Open Questions

This document collects planned features, known gaps, and options that are not decided or not
done yet, and the gaps between the design documents and their implementation. Remove an entry
when it is settled, and describe the result in the document it belongs to.

## Train crashes

Train crashes are not modelled yet. Trains currently pass through each other,
which matches the "No Collision Operation" mode of the original *Railroad Tycoon*
([inspiration_railroad_tycoon_1.md](inspiration_railroad_tycoon_1.md)). Collisions belong to
dispatcher operation, where trains obey block signals, so crashes depend on signals being
implemented first. `TrainState.CRASHED` exists (and is part of the savegame format) but is never
set. The explosion frames (`graphics/explosion/explode1.png` to `explode15.png`) and the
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

## Newspaper

The newspaper page for important events
([user_interface.md](user_interface.md#newspaper)) is not built yet. Its "News Weekly" masthead
(`graphics/newspaper.png`) is kept as a client resource but is not loaded by any code. Which
events get a headline is not decided.

## Ferries and signal towers

The sheets `graphics/track/ferry-boat_route.png` and `graphics/track/signal_tower.png` are drawn
by `TrackTilesGenerator`, but no track type in `track_types.json` uses them, so the game does not
load them. When they become track types, they also need icons in `graphics/icons`, drawn in the
style of the other track type icons (`IconsTest` checks that every track type has one).

## Slums

`graphics/terrain/slums.png` holds two variants of slums. No code loads them, as there is no such
terrain type; we want to use them later. Open is whether slums become a terrain type of their own,
with its own production and demand, or further variants of the city.

## Server moves that are not applicable on the client

This concerns [keeping a client in sync](client_server.md#keeping-a-client-in-sync).

Moves the server sends to a client (other players' moves and the
server's own, such as time and trains) are checked on the client, but only to
log a warning when they are not applicable; they are applied either way. A
server move that is not applicable on the client is also a sign that the worlds
differ, and the proposal is to skip it instead of applying it and mark the
client out of sync, which requests the server's world. The risk is that some
server moves might not pass their own check on clients even in a normal game,
for example because of pre-committed moves the server has not answered yet;
each of them would then request the whole world. Before turning this on, use
the logged warnings of a game session to see how often such moves occur.

## Unencrypted tokens

The host token and the tokens of the users (see
[Lobby, host, and seats](client_server.md#lobby-host-and-seats)) travel unencrypted at log-on.
On a server open to the network they protect against other users but not against someone who
can read the traffic.

## Lost connections

The server keeps the seat of a user who loses the connection (it becomes *reserved*), and a
log-on with the same token takes the seat back and replaces a stale connection (see
[Lobby, host, and seats](client_server.md#lobby-host-and-seats)). Two parts are missing:

- **Reconnecting.** The client does not try again: when the connection is lost,
  `ClientSession` stops and the game shows an error, and the user has to join again from the
  launcher. The client could retry the log-on with its kept token a few times before it gives
  up, and then resynchronize from the world the server sends.
- **Detecting a dead connection.** There is no heartbeat and no read timeout after log-on. A
  connection counts as lost only when reading or writing fails, so a peer that disappears
  without closing the connection (a network change, a sleeping laptop) may go unnoticed for a
  long time, and its seat stays held. A periodic ping in both directions, or a read timeout
  with messages sent while idle, would let both sides notice it.

Neither matters much for a local game or one on a local network.

## Savegames without Java serialization

An option is to replace Java serialization for savegames with an explicit,
non-Java-serialization format such as JSON with a versioned schema. It would make savegames
readable and diffable, decouple them from class internals, remove the deserialization attack
surface, and allow migrations should savegame compatibility become a goal. It is not
pursued while compatibility with older savegames is not required.

This concerns the [savegame compatibility](architecture_core.md#savegame-compatibility).

## Scenarios and saved games in one format

The idea is that there is no difference between a scenario and a saved game: a saved game is a
scenario whose players are already chosen, and a scenario is a saved game without players. Every
save could then serve as a scenario, and any scenario could start a game.

Today the two are separate. A scenario (`ScenarioData`, read and written as JSON by
`ScenarioFiles`) holds only definitions, the terrain map, the clock, the sentiment, and the
city-growth setting; `ScenarioWorldInitializer` builds a new world from it and adds the players.
A saved game is the whole live world in Java serialization (`FileSavedGameStore`). The server
reaches them through two contracts, `ScenarioSource` and `SavedGameStore`, and the lobby shows
them in two lists.

One format would allow:

- **Starting positions.** A scenario that starts from a world already built up, with track,
  stations, trains, or rival companies, as the scenarios of *Railroad Tycoon II* do
  ([inspiration_railroad_tycoon_2.md](inspiration_railroad_tycoon_2.md)).
- **A scenario editor**, which builds a scenario from a library of parts (rules, engines, cargo,
  terrain types, maps and cities) and can export edited parts back into the library.

How it could be done:

1. Write the live world as JSON (see
   [Savegames without Java serialization](#savegames-without-java-serialization)), as an archive
   or a folder that holds the scenario files of `ScenarioFiles` plus files for the game state:
   track, stations, trains, players and their finances, and cargo.
2. Make the game state optional: without it the files are a scenario as today, with it they are a
   saved game. Starting a game fills the free seats; existing players keep their seats.
3. Merge `ScenarioSource` and `SavedGameStore` into one source of games, and decide whether the
   lobby keeps two lists or shows one.

Open is how saved players are bound to users: a file anyone can read and edit cannot hide
anything, so ownership has to rest on the server's tokens (see
[Lobby, host, and seats](client_server.md#lobby-host-and-seats)), not on the file.

See [issue #21](https://github.com/Trilarion/freerails/issues/21).

## Balancing right-of-way costs

The right-of-way costs of the terrains (`trackConstructionCostPerMile` in `terrain_types.json`)
are first estimates, between 1000 on clear land and 10000 on mountains, next to 10000 for a
tile of standard track. They still have to be balanced.

## Cargo destinations and delivery earnings

Cargo has no destination of its own. A `CargoBatch` records only its cargo type, the location
and identifier of the station where it originated, and its creation time.
`CargoHandling.prepareCargoTransfer` drops cargo off at the first stop whose station demands its
type, unless that station is the batch's original station. Cargo that no stop demands stays on
the train and earns nothing. The train's schedule is therefore the only routing of cargo: the
player decides where cargo goes by choosing the stops, and demand decides at which of them it
leaves the train. Passengers and mail, which nearly every city demands, leave at the next city
stop.

`CargoBatch.deliveryEarnings` pays `amount × ln(distance) × CARGO_DELIVERY_EARNINGS_FACTOR`,
where `distance` is the straight-line distance in tiles from the batch's original station to the
delivering station. The route the train actually took does not count. Open questions:

- **Distance measure.** The straight-line distance between origin and destination is
  probably right: paying for the distance travelled would reward detours and loops.
- **Growth with distance.** The logarithm grows slowly: 10 tiles pay about 2.3 times the base
  rate, 100 tiles about 4.6 times. A route ten times as long earns twice as much per load but
  takes about ten times as long, so short hops earn far more per train and year than long
  routes. A linear or slightly sublinear growth would reward long-distance service, as the
  [specification](specification.md) asks.
- **Time.** The specification asks that some cargo benefit more from speed and that cargo
  may lose value over time (see *Delivery needs of cargo* in the
  [implementation gaps](#implementation-gaps)). Earnings could fall with the time since pickup,
  at a rate that depends on the cargo type. A batch does not record its pickup time, however:
  `creationTime` is when the station produced it, and the production of a month is merged into
  one batch per station and cargo type. Either batches record when they were loaded, or the time
  waited at the station counts too, which would also reward serving stations often.
- **Cargo type.** Earnings do not depend on the cargo type, so a load of coal pays as much as
  a load of passengers or goods over the same distance.
- **Desired destinations.** Cargo could be given destinations, so that passengers or mail
  want to reach a particular city. This would change cargo batches, station demand, cargo
  transfer and the reports, and departs from the demand-based model of the
  [*Railroad Tycoon* inspiration](inspiration_railroad_tycoon_1.md). It is not planned unless
  the demand-based model proves insufficient.

See [issue #69](https://github.com/Trilarion/freerails/issues/69).

## Visual identity of players

Players need a visual identity, so that everyone can see who owns what. Today nothing on the map
depends on the owner: the stations, track, and trains of all players look alike, and so does the
mini map. Which parts show the owner is open:

- **Means.** A color per player is the obvious cue, but not the only one: badges or emblems,
  flags on stations, liveries or markings on trains, and the company name in reports and lists.
  Colors alone are hard to tell apart for players with color vision deficiencies and when many
  players take part, so a second cue such as a badge helps.
- **Where it shows.** Stations and their borders, trains, track, the mini map, and the lists and
  reports that name other railroads, such as the broker.
- **Choice.** Players may choose their identity, for example when they take a seat, within limits
  that keep the identities of the players of a game distinct. A chosen identity belongs to the
  player in the model, so that every client shows the same and it is saved with the game; how it
  is drawn stays in the client. Without a choice, the client assigns an identity by a stable key
  of the player, such as the player's ID, never by position in a list.

## Sound and music

The client plays sounds through the `SoundService` interface in `client.audio`, which depends on
no other client package; `SoundEffects` in `service.notification` turns game events into sounds.

- **Decoupling the player from the sounds of the game.** `ClipSoundService` still knows which
  sounds the game has: its constructor preloads every value of the `Sound` enum, and `Sound`
  hard-codes the resource folder. The player could instead receive the sounds to load from the
  outside, which would make it a generic player and let tests use their own sounds. This is
  worth doing when the sounds no longer fit a fixed enum, for example when music is added.
- **Background music next to sound effects.** We want two kinds of sound. Sound effects are
  short and must start without delay, so they are loaded into memory in advance; this is what
  `ClipSoundService` does for all sounds today. Background music is long, so it is streamed from
  its file, for example through a `SourceDataLine` fed by a thread of its own, and may start with
  some delay. Music needs a playlist or a choice of pieces, fading between them, and its own
  switch and volume in the settings: `ClientSettings` has only `playSounds` for everything. Open is
  the format of the music: Java Sound reads WAV and AIFF without further libraries, while
  compressed formats such as Ogg Vorbis need one.
- **More sounds and music.** The client has four sound effects (`cash.wav`, `buildtrack.wav`,
  `removetrack.wav`, `whistle.wav`) plus the unused `traincrash.wav` (see
  [Train crashes](#train-crashes)), and no music. Sounds have to be selected for more events,
  such as a train arriving, a station being built, a new train, a rejected move, and messages
  from the server, and pieces of music have to be selected. All of them need a license
  compatible with the GPL, and their sources and licenses should be recorded.

## Retiring and re-equipping trains

A player cannot get rid of a train or change its engine and wagons once it is built. The model
can do both: `World.removeTrain` removes a train, and `World.updateTrainConfiguration` replaces its
configuration. But only tests call them. No move in `move.train` wraps them, so a client cannot
ask for either, and the client offers neither. There is no trainyard: the engine shop is the only
station improvement (see *Station improvements* in the [implementation gaps](#implementation-gaps)).

This is a real gap, not only a convenience: every train costs the same maintenance each year
(`EconomyConstants.TRAIN_MAINTENANCE_PER_YEAR`), so a player who has built too many trains, or
keeps one on a route that loses money, can never stop paying for it.

The inspirations answer what the feature should look like. In *Railroad Tycoon* the player can
change a train's locomotive and consist as the network and cargo mix develop
([inspiration_railroad_tycoon_1.md](inspiration_railroad_tycoon_1.md)); in *Railroad Tycoon II*
engines age, need maintenance, and may break down
([inspiration_railroad_tycoon_2.md](inspiration_railroad_tycoon_2.md)), which gives a reason to
replace them. The feature has two parts:

- **Retiring a train.** A move that removes a train, which also frees the track it occupies
  (`OccupiedTracks`), and a button in the train report or the train list. Open is whether the
  player gets money back: nothing, a fixed fraction of the price, or a value that falls with the
  train's age once trains have one. A refund needs a transaction of its own, as
  `TransactionCategory.TRAIN` records only purchases and trains do not depreciate.
- **Re-equipping a train.** A move that changes a train's engine or wagons at an engine shop,
  charging the difference in price. A better engine changes nothing yet, as train motion ignores
  the engine (see *Train performance* in the [implementation gaps](#implementation-gaps)), so this
  part waits for engine-dependent performance.

See [issue #35](https://github.com/Trilarion/freerails/issues/35).

## Implementation gaps

A comparison of all binding design documents with the code (December 2026) found the parts of the
design below that the code does not implement yet. The design is settled for them: the code has
to follow it. Features described in their own section above, such as the [newspaper](#newspaper),
are not repeated.

### Game rules

These concern the [specification](specification.md).

Building and stations:

- **Station improvements** other than engine shops (operations, maintenance, storage, return on
  selected cargo) do not exist.

Trains and cargo:

- **Train performance** is to depend on engine, consist, cargo, and terrain.
  `TrainMotion.calculateMotionForNextSegment` uses only the number of wagons. The engine's
  `maximumSpeed` and `maximumThrust` and the cargo's `unitWeight` are defined in the scenario data
  but not used; neither is the engine's `upkeep`, as every train costs the same maintenance.
- **Delivery needs of cargo.** Some cargo is to benefit more from speed, and cargo may lose value
  over time. `CargoBatch.deliveryEarnings` depends only on the amount and the distance, not on
  the cargo type or the age of the cargo. Only the amount waiting at a station shrinks over time.
- **Shared track capacity.** Trains are to contend for track, but `OccupiedTracks` counts only the
  trains of one player, so trains of different players never block each other.
- **Priority services** are to have precedence on contested routes. Trains have no priority:
  moving trains merely go before stopped ones. An "urgent stop" in the train orders only changes
  the order of the stops.

Economy and competition:

- **Changing economic conditions.** The `Sentiment` of the world sets the interest rate of new
  bonds, but nothing changes it during a game, and it does not affect the cost of investment.
- **Control of rival railroads.** Shares can be traded, but holding them gives no influence, and a
  railroad cannot be acquired.
- **Computer-controlled railroads** do not exist.
- **Difficulty levels** do not exist. A new game sets only its scenario and its number of seats
  (`NewGameCommandToServer`). The starting finances are constants: `Broker.startingTransactions`
  founds every railroad with one bond at `EconomyConstants.INITIAL_BOND_INTEREST_RATE` and an
  initial public offering of `IPO_SIZE` shares at `INITIAL_STOCK_PRICE`. The starting sentiment
  is fixed by the scenario, and `CargoBatch.deliveryEarnings` has no revenue factor.
- **Cities and industries.** `CityGrowth` lets a city with a station grow at random, by at most one
  tile a year and up to 16 tiles. Growth does not depend on the traffic delivered or on the
  surroundings, and nothing ever declines or moves.

Interaction:

- **Localized help.** All texts are fixed English texts in the code.

### Screens and controls

These concern the [user interface design](user_interface.md).

Screens that are missing altogether:

- **Cargo chart**, including printing it.

World view and cursor:

- **Zoom levels.** There is one fixed scale of 48 × 48 pixels per tile instead of the four zoom
  levels, and the mini map is always visible.

Trains and stations:

- The **train roster and train list** show each train with a picture of its engine and wagons,
  but not which wagons are full or empty, its speed, or its destination. A click centers the map on
  the train; double-clicking a train there or on the map and Enter do nothing; the Train report
  button opens the report of the selected train.
- The **station report** is one text below the station list in the Station tab, with the demand,
  supply, and waiting cargo. The tabs "Trains" and "Improvements" and the rows of wagon icons are
  missing. Cargo that waits but is neither demanded nor supplied is left out.
- The **station list** sits above the station report in the Station tab rather than being a
  screen of its own. Its waiting cargo leaves out the same cargo as the report, and its revenue
  counts only the cargo delivered to the station, not the cargo picked up there.
- **Select station** is a plain choice dialog without the simplified map, the stop numbers, the
  route, and the side panel.

Broker and reports:

- The **broker tab** has no portrait of the president. The player's own share price and holdings
  are not in the part of the own company but only in the stocks part, when the own railroad is
  selected there. Shares are bought and sold with buttons below the figures, not next to the
  holdings.
- The **balance sheet** also lists "Treasury stock" and "Other railroads' stock", which the design
  does not mention.
- The **net worth graph** always spans 100 years from the start year, so a longer game is not shown
  completely.

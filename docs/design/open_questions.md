# Open Questions

This document collects planned features, known gaps, and options that are not decided or not
done yet, and the gaps between the design documents and their implementation. Remove an entry
when it is settled, and describe the result in the document it belongs to.

The entries are grouped by topic. The last section, [Implementation gaps](#implementation-gaps),
lists the parts of the settled design that the code does not follow yet.

## Trains

### Train crashes

Train crashes are not modelled yet. Trains currently pass through each other, which matches the
"No Collision Operation" mode of the original *Railroad Tycoon*
([inspiration_railroad_tycoon_1.md](inspiration_railroad_tycoon_1.md)). Collisions belong to
dispatcher operation, where trains obey block signals, so crashes depend on signals being
implemented first. `TrainState.CRASHED` exists (and is part of the savegame format) but is never
set. The sound `sounds/traincrash.wav` is there but is not loaded by any code. Images of an explosion
are missing; new ones need a known origin and license (see [artwork.md](artwork.md)).

A crash feature needs:

- **Detection on the server.** Find conflicts between trains (and other causes such as
  washed-out bridges) while trains move, and apply a move that sets the affected trains to
  `CRASHED` and records the game time of the crash.
- **Terrain changes that remove track,** such as a flood turning land into water. Combine the
  track (and station) removal moves with a `ChangeTileMove`. `ChangeTileMove` itself never
  changes track and is refused when the kept track is not allowed on the new terrain.
- **Crash state in the motion model.** Carry the crash and its time in `TrainMotion` and
  `TrainPositionOnMap` so that every client sees the same state.
- **Time-based animation.** The client derives the explosion frame from the game time since the
  crash, never from a counter changed while painting, so the animation does not depend on the
  repaint rate.
- **One-time sound.** Play the crash sound once per crash event, for example when the client
  receives the move, not from the paint loop.
- **Rendering.** A crash painter in `TrainRenderer` that loads frames of an explosion through
  `GraphicsAssets` and draws them along the train's position.
- **Consequences.** Decide what happens to a crashed train afterwards (removal, lost cargo,
  costs, a newspaper headline) and how players are notified.

### A source of coffee

Harbors and landings demand coffee, and a factory makes export goods from it, but no terrain type
in `terrain_types.json` supplies it, nor does an industry make it. The cargo chart shows it as "not
supplied". Either a source is missing, such as a plantation, or the cargo type should be removed.

### Retiring and re-equipping trains

A player cannot get rid of a train or change its engine and wagons once it is built. The model
can do both: `World.removeTrain` removes a train, and `World.updateTrainConfiguration` replaces
its configuration. But only tests call them. No move in `move.train` wraps them, so a client
cannot ask for either, and the client offers neither. There is no trainyard: the engine shop is
the only station improvement (see *Station improvements* in the
[implementation gaps](#implementation-gaps)).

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
  the engine (see *Train performance* in the [implementation gaps](#implementation-gaps)), so
  this part waits for engine-dependent performance.

See [issue #35](https://github.com/Trilarion/freerails/issues/35).

## Economy and cargo

### Cargo destinations and delivery earnings

Cargo has no destination of its own. A `CargoBatch` records only its cargo type, the location and
identifier of the station where it originated, and its creation time.
`CargoHandling.prepareCargoTransfer` drops cargo off at the first stop whose station demands its
type, unless that station is the batch's original station. Cargo that no stop demands stays on
the train and earns nothing. The train's schedule is therefore the only routing of cargo: the
player decides where cargo goes by choosing the stops, and demand decides at which of them it
leaves the train. Passengers and mail, which nearly every city demands, leave at the next city
stop.

`CargoBatch.deliveryEarnings` pays `amount × ln(distance) × CARGO_DELIVERY_EARNINGS_FACTOR`,
where `distance` is the straight-line distance in tiles from the batch's original station to the
delivering station. The route the train actually took does not count. Open questions:

- **Distance measure.** The straight-line distance between origin and destination is probably
  right: paying for the distance travelled would reward detours and loops.
- **Growth with distance.** The logarithm grows slowly: 10 tiles pay about 2.3 times the base
  rate, 100 tiles about 4.6 times. A route ten times as long earns twice as much per load but
  takes about ten times as long, so short hops earn far more per train and year than long
  routes. A linear or slightly sublinear growth would reward long-distance service, as the
  [specification](specification.md) asks.
- **Time.** The specification asks that some cargo benefit more from speed and that cargo may
  lose value over time (see *Delivery needs of cargo* in the
  [implementation gaps](#implementation-gaps)). Earnings could fall with the time since pickup,
  at a rate that depends on the cargo type. A batch does not record its pickup time, however:
  `creationTime` is when the station produced it, and the production of a month is merged into
  one batch per station and cargo type. Either batches record when they were loaded, or the time
  waited at the station counts too, which would also reward serving stations often.
- **Cargo type.** Earnings do not depend on the cargo type, so a load of coal pays as much as a
  load of passengers or goods over the same distance.
- **Desired destinations.** Cargo could be given destinations, so that passengers or mail want
  to reach a particular city. This would change cargo batches, station demand, cargo transfer
  and the reports, and departs from the demand-based model of the
  [*Railroad Tycoon* inspiration](inspiration_railroad_tycoon_1.md). It is not planned unless
  the demand-based model proves insufficient.

See [issue #69](https://github.com/Trilarion/freerails/issues/69).

### Balancing right-of-way costs

The right-of-way costs of the terrains (`trackConstructionCostPerMile` in `terrain_types.json`)
are first estimates, between 1000 on clear land and 10000 on mountains, next to 10000 for a tile
of standard track. They still have to be balanced.

### Resources and jungle in new games

Since new games keep the terrain of their scenario, they also have the villages and resources drawn on
the map, in addition to the random tiles of the cities. *South America* has 132 oil wells and 88
lumber mills this way, many of them far from any city. It also has large connected areas of jungle,
where the right-of-way costs 4000 instead of 1000 on clear land, so that a tile of standard track
costs about a quarter more. Before, the random terrain replaced nearly all of this. After some games
it has to be decided:

- whether the resources drawn on the maps stay, or whether a new game leaves them out;
- whether the start is still affordable for railroads in or near the jungle (see [Balancing
  right-of-way costs](#balancing-right-of-way-costs)).

## Presentation

### Visual identity of players

Players need a visual identity, so that everyone can see who owns what. Today nothing on the map
depends on the owner: the stations, track, and trains of all players look alike, and so does the
mini map. Which parts show the owner is open:

- **Means.** A color per player is the obvious cue, but not the only one: badges or emblems,
  flags on stations, liveries or markings on trains, and the company name in reports and lists.
  Colors alone are hard to tell apart for players with color vision deficiencies and when many
  players take part, so a second cue such as a badge helps.
- **Where it shows.** Stations and their borders, trains, track, the mini map, and the lists and
  reports that name other railroads, such as the broker.
- **Choice.** Players may choose their identity, for example when they take a seat, within
  limits that keep the identities of the players of a game distinct. A chosen identity belongs
  to the player in the model, so that every client shows the same and it is saved with the game;
  how it is drawn stays in the client. Without a choice, the client assigns an identity by a
  stable key of the player, such as the player's ID, never by position in a list.

### Portraits to choose from

The broker tab shows every president as a silhouette with initials. To be done:

- **Collect portraits:** a number of free historical portraits, and pictures of men and women in
  suitable outfits of the time. Their licenses must be suitable, and their sources are recorded,
  see [artwork.md](artwork.md#adding-artwork).
- **Let players choose one** next to the name of their company. The choice has to be part of the
  game, so that the other players see it and saved games keep it.
- **Give the moguls** of the computer-controlled railroads suitable ones.

### Whole-map view

The mini map always shows the whole map, but on a large map it has only about one pixel per tile,
too few to draw stations and cities. The world view could get a further zoom level, scaled so that
the whole map is visible, as the Regional Display of the original *Railroad Tycoon*
([inspiration_railroad_tycoon_1.md](inspiration_railroad_tycoon_1.md)). `OverviewMapRenderer`
already draws at a variable scale and could probably draw it. Open is whether such a view is
needed besides the three zoom levels of the [world view](user_interface.md#world-view), and whether
the player can build in it or only look and jump to a place.

### Custom mouse pointer

The game shows the standard mouse pointer of the operating system everywhere. It could have a pointer
of its own that fits the look of the game and shows what the mouse does. Open questions:

- **Right mouse button.** The pointer is to change while the right button is pressed on the world
  view, for example to a closed hand, as dragging with it scrolls the map. A right click without
  dragging cancels the track preview or leaves the build station mode; open is whether the pointer
  changes at once when the button is pressed or only when the map starts to scroll.
- **Build modes.** The pointer could also show the build mode, such as building track, bulldozing, or
  inspecting. The map cursor already marks the tile, so the two must not compete.
- **Where it shows.** Only on the world view, or in the whole window, including the side panel and
  the dialogs.
- **Drawing.** JavaFX takes an image as a pointer (`ImageCursor`), but the sizes it supports depend on
  the operating system, and the pointer has to stay sharp on scaled displays. JavaFX also has
  standard pointers for an open and a closed hand, which would need no artwork.

### Newspaper

The newspaper page for important events ([user_interface.md](user_interface.md#newspaper)) is
not built yet. The code of the client can draw it, with its "News Weekly" masthead. Which events get a headline is not decided.

### Sound and music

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
  switch and volume in the settings: `ClientSettings` has only `playSounds` for everything. Open
  is the format of the music: Java Sound reads WAV and AIFF without further libraries, while
  compressed formats such as Ogg Vorbis need one.
- **More sounds and music.** The client has four sound effects (`cash.wav`, `buildtrack.wav`,
  `removetrack.wav`, `whistle.wav`) plus the unused `traincrash.wav` (see
  [Train crashes](#train-crashes)), and no music. Sounds have to be selected for more events,
  such as a train arriving, a station being built, a new train, a rejected move, and messages
  from the server, and pieces of music have to be selected. All of them need a license
  compatible with the GPL, and their sources and licenses should be recorded.

### Ferries and signal towers

The sheets `graphics/track/ferry-boat_route.png` and `graphics/track/signal_tower.png` are drawn
by `TrackTilesGenerator`, but no track type in `track_types.json` uses them, so the game does not
load them. When they become track types, they also need icons in `graphics/icons`, drawn in the
style of the other track type icons (`IconsTest` checks that every track type has one).

### Slums

Slums will be a terrain type of their own, not just another look of the city, with their own
production and demand, both lower than those of the city. The code that draws the towns will draw
them. Open are the exact production and demand, and where slums appear: on the maps of the scenarios,
when a city grows, or both.

### Terrain look

The main map draws the terrain as described in [Terrain](architecture_client.md#terrain). Open are:

- **Mini map.** It looks the same in both map styles. It could follow the vintage style.
- **Single desert tiles in the vintage style** are hardly visible, because the soft border takes up
  most of the tile. Larger deserts are fine.
- **Terrain variants.** The server still chooses a variant for each tile and the game files store
  it, but nothing shows it any more. Either the look uses it or it is removed, which changes the
  file format.

### Weather, climate, and seasons

An idea, not decided yet: weather that depends on the climate of the region and on the season. This
is not the economic climate, which describes the state of the economy.

- **Look.** Animated effects, such as rain, snow, fog, or the shadows of clouds, drawn above the
  trains. The terrain could also change with the seasons.
- **Punctuality.** Bad weather could slow trains down or delay them.
- **Prices and demand.** The seasons could change the supply, the demand, and the prices of cargo, for
  example of grain after the harvest.

Open are how strong the influence is, whether players can turn off the effects or the influence, and
how the speed of the game fits to it, as a year passes quickly. Weather that influences the game has to
come from the server, so that all players have the same; effects that are only for the look can stay
in the client.

## Network and multiplayer

### Server moves that are not applicable on the client

This concerns [keeping a client in sync](client_server.md#keeping-a-client-in-sync).

Moves the server sends to a client (other players' moves and the server's own, such as time and
trains) are checked on the client, but only to log a warning when they are not applicable; they
are applied either way. A server move that is not applicable on the client is also a sign that
the worlds differ, and the proposal is to skip it instead of applying it and mark the client out
of sync, which requests the server's world. The risk is that some server moves might not pass
their own check on clients even in a normal game, for example because of pre-committed moves the
server has not answered yet; each of them would then request the whole world. Before turning
this on, use the logged warnings of a game session to see how often such moves occur.

### Unencrypted tokens

The host token and the tokens of the users (see
[Lobby, host, and seats](client_server.md#lobby-host-and-seats)) travel unencrypted at log-on.
On a server open to the network they protect against other users but not against someone who
can read the traffic.

### Lost connections

The server keeps the seat of a user who loses the connection (it becomes *reserved*), and a
log-on with the same token takes the seat back and replaces a stale connection (see
[Lobby, host, and seats](client_server.md#lobby-host-and-seats)). Two parts are missing:

- **Reconnecting.** The client does not try again: when the connection is lost, `ClientSession`
  stops and the game shows an error, and the user has to join again from the launcher. The
  client could retry the log-on with its kept token a few times before it gives up, and then
  resynchronize from the world the server sends.
- **Detecting a dead connection.** There is no heartbeat and no read timeout after log-on. A
  connection counts as lost only when reading or writing fails, so a peer that disappears
  without closing the connection (a network change, a sleeping laptop) may go unnoticed for a
  long time, and its seat stays held. A periodic ping in both directions, or a read timeout with
  messages sent while idle, would let both sides notice it.

Neither matters much for a local game or one on a local network.

## Scenarios

### Save as scenario

Scenarios and saved games should be as close to each other as possible: a saved game is a scenario
with more information about the players. They already have the same format, and a new game can start
from either (see
[Persistence and game-state contracts](architecture_core.md#persistence-and-game-state-contracts)).
What is missing is a command that saves the current game as a scenario, so that players can make
scenarios from their games and share them. Until then, a saved game can only be shared as a saved game.

- **Content.** The scenario keeps the position: the map, the track, and the railroads with their
  stations, trains, and finances. It leaves out who the players are, that is their usernames and the
  hashes of their tokens. The railroads then need neutral names for their seats.
- **Telling them apart.** At present `tiles.json` makes a game file a saved game, so a scenario in the
  user's folder cannot contain a position. Instead, the file could say in `game.json` what it is, or
  a file could count as a saved game only if its players have owners. Both change the format.
- **Without railroads.** Open is whether the command can also leave out the railroads and keep only the
  map. Removing `tiles.json` is not enough for this: the towns and industries of the game stay in
  `map.json`, and a new game adds random ones to each city again. The clock also stays at the date of
  the game.
- **Later versions.** A game file loads only in builds with the same `FORMAT_VERSION`. This matters
  more for scenarios that are shared than for saved games.

The [scenario editor](#scenario-editor) could then edit such a scenario further.

### Scenario editor

Scenarios and saved games have the same format (see
[Persistence and game-state contracts](architecture_core.md#persistence-and-game-state-contracts)),
so a scenario can start from a world already built up, with track, stations, trains, or rival
companies, as the scenarios of *Railroad Tycoon II* do
([inspiration_railroad_tycoon_2.md](inspiration_railroad_tycoon_2.md)). What is missing is a
scenario editor, which builds a scenario from a library of parts (rules, engines, cargo, terrain
types, maps and cities) and can export edited parts back into the library.

A new game keeps the terrain of its scenario. The editor should be able to generate terrain, with
a choice between clustered vegetation (large woods, deserts, and farmland, which looks better) and
scattered vegetation (single tiles).

See [issue #21](https://github.com/Trilarion/freerails/issues/21).

### Origin of the maps

It is not recorded what the two maps of South America were drawn from, nor is a license of their own
(see [Maps](artwork.md#maps)). The release of 0.5.0 does not depend on it. The steps are:

- **Search the old mailing list** on SourceForge for messages around February and August 2002, when
  the maps were added. It already explained the origin of the former terrain tiles.
- **Decide, if nothing is found,** whether to keep the maps and leave their origin documented as
  unknown, or to draw them again from a source in the public domain, such as
  [Natural Earth](https://www.naturalearthdata.com/). With new maps, the positions of the cities and
  the balance of the game have to be checked again.

## Packages

### Trying the Windows installer

The `msi` installer has not been built and tried since it installs for the current user. This needs
the WiX Toolset 3, see [the development environment](overview.md#development-environment), or the
installer that the GitHub workflow builds. Do it before the release of 0.5.0:

- Install FreeRails without administrator rights. It has to be in
  `%LOCALAPPDATA%\FreeRails`, and start from the start menu and the desktop.
- Save a game and change a setting, then install a newer version over it. Both have to stay.
- Remove FreeRails. Its folder has to be gone, and `%LOCALAPPDATA%\FreeRails User Data` with the saved
  game and the settings must still be there.

## Implementation gaps

A comparison of all binding design documents with the code (December 2026) found the parts of the
design below that the code does not implement yet. The design is settled for them: the code has
to follow it. Features described in their own section above, such as the [newspaper](#newspaper),
are not repeated.

### Game rules

These concern the [specification](specification.md).

#### Building and stations

- **Station improvements** other than engine shops (operations, maintenance, storage, return on
  selected cargo) do not exist.

#### Trains and cargo

- **Train performance** is to depend on engine, consist, cargo, and terrain.
  `TrainMotion.calculateMotionForNextSegment` uses only the number of wagons. The engine's
  `maximumSpeed` and `maximumThrust` and the cargo's `unitWeight` are defined in the scenario
  data but not used; neither is the engine's `upkeep`, as every train costs the same
  maintenance.
- **Delivery needs of cargo.** Some cargo is to benefit more from speed, and cargo may lose value
  over time. `CargoBatch.deliveryEarnings` depends only on the amount and the distance, not on
  the cargo type or the age of the cargo. Only the amount waiting at a station shrinks over time.

#### Economy and competition

- **Changing economic conditions.** The `Sentiment` of the world sets the interest rate of new
  bonds, but nothing changes it during a game, and it does not affect the cost of investment.
- **Control of rival railroads.** Shares can be traded, but holding them gives no influence, and
  a railroad cannot be acquired.
- **Computer-controlled railroads** exist but do nothing: they do not build, run trains, or trade.
  The server knows them by their seats (`SeatTable`), where code that acts for them would start.
- **Difficulty levels** do not exist. A new game sets only its scenario, its number of seats,
  and its number of computer-controlled railroads
  (`NewGameCommandToServer`). The starting finances are constants: `Broker.startingTransactions`
  founds every railroad with one bond at `EconomyConstants.INITIAL_BOND_INTEREST_RATE` and an
  initial public offering of `IPO_SIZE` shares at `INITIAL_STOCK_PRICE`. The starting sentiment
  is fixed by the scenario, and `CargoBatch.deliveryEarnings` has no revenue factor.
- **Cities and industries.** `CityGrowth` lets a city with a station grow at random, by at most
  one tile a year and up to 16 tiles. Growth does not depend on the traffic delivered or on the
  surroundings, and nothing ever declines or moves.

#### Interaction

- **Localized messages of the core.** The client is [translated](translation.md), but the messages
  that come from the `core` project, such as why a move or a log on is refused, are fixed English
  texts in the code. The titles of the scenarios and the player manual are English, too.

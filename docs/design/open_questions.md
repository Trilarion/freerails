# Open Questions

This document collects planned features, known gaps, and options that are not decided or not
done yet, and the known differences between the design documents and the code. Remove an entry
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
load them.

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

## Savegames without Java serialization

An option is to replace Java serialization for savegames with an explicit,
non-Java-serialization format such as JSON with a versioned schema. It would make savegames
readable and diffable, decouple them from class internals, remove the deserialization attack
surface, and allow migrations should savegame compatibility become a goal. It is not
pursued while compatibility with older savegames is not required.

This concerns the [savegame compatibility](architecture_core.md#savegame-compatibility).

## Differences between the design and the code

A comparison of all binding design documents with the code (December 2026) found the differences
below. For each one, either the code has to follow the document or the document has to change;
which of the two is open unless an entry says otherwise. Features described in their own section
above, such as the [newspaper](#newspaper), are not repeated.

### Game rules

These concern the [specification](specification.md).

Building and stations:

- **Right-of-way cost.** Track is to cost more on difficult terrain. `TrackCosts` charges the
  terrain's cost per mile, but `trackConstructionCostPerMile` in `terrain_types.json` is 0 for
  every terrain except the factory (1000). Hills and rivers cost more only through the prices of
  tunnels and bridges.
- **Upgrading a station in place** is to be allowed, but
  `PlacementRules.checkStationPlacement` refuses every tile that has a station ("There is already
  a station here."). The overlap check is already prepared for upgrades.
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
- **Cities and industries.** `CityGrowth` lets a city with a station grow at random, by at most one
  tile a year and up to 16 tiles. Growth does not depend on the traffic delivered or on the
  surroundings, and nothing ever declines or moves.

Interaction:

- **Localized help.** All texts are fixed English texts in the code.

### Screens and controls

These concern the [user interface design](user_interface.md), which is the target design, so the
code has to follow unless the design is changed.

Screens that are missing altogether:

- **Train report.** The train orders dialog covers the schedule, as text: it has no picture of the
  consist, no cargo summary, no arrow at the next stop, no "last" and "next" buttons, and no button
  for the train list.
- **Station list.**
- **Cargo chart**, including printing it.
- **Report bug dialog**, both in the Help menu and after an unexpected error.

Main window:

- The **Help menu** has only "Controls"; Quick Start, Manual, Report Bug, and About are missing.
- **Cash and date** are in a status bar at the bottom, not in the column beside the world view. That
  column is 500 pixels wide rather than narrow.
- The **game speed** menu shows the names of the constants ("PAUSE", "SLOW", "MODERATE", "FAST")
  instead of "Paused", "Slow", "Moderate", and "Fast".
- **Tab key.** No code moves the focus between the world view and the tab pane; there is only the
  default focus traversal of JavaFX.

World view and cursor:

- **Zoom levels.** There is one fixed scale of 48 × 48 pixels per tile instead of the four zoom
  levels, and the mini map is always visible.
- **Cursor visibility.** The cursor is drawn always, not only while the world view has the
  keyboard focus.
- **Cursor position.** The cursor starts at the top-left tile in every new or loaded game, also if
  the map has the size of the previous one.
- **Place station mode.** The cursor shows neither the radius of the station type nor, in red,
  that the station cannot be built; the reason appears only after clicking. After a station is
  built, and after Esc or the right mouse button, the mode stays instead of returning to the
  previous one.

Build tab:

- The track, bridge, tunnel, and station types are combo boxes instead of **rows of icon buttons**.
- The **"none" choices** for bridges and tunnels are missing. Their icons exist but are not used.
- The selectors are **not hidden** in modes that do not use them, only disabled, and not always
  that: the track, bridge, and tunnel types stay enabled for bulldozing, and the tunnel types for
  upgrading.
- **Keyboard focus.** Nothing stops the controls of the build tab from taking the keyboard focus
  from the world view.

Trains and stations:

- The **train roster and train list** show only "Train N": no engine and wagons, no full or empty
  wagons, no speed, no destination. A click centers the map on the train; double-clicking a train
  there or on the map, Enter, and "show details" do nothing.
- The **station report** is the Station Info tab, one text with the demand, supply, and waiting
  cargo. The tabs "Trains" and "Improvements" and the rows of wagon icons are missing. Cargo that
  waits but is neither demanded nor supplied is left out.
- **Select station** is a plain choice dialog without the simplified map, the stop numbers, the
  route, and the side panel.

Broker and reports:

- The **broker tab** has no portrait of the president. The player's own share price and holdings
  are not in the part of the own company but only in the stocks part, when the own railroad is
  selected there. Shares are bought and sold with buttons below the figures, not next to the
  holdings.
- The **balance sheet** also lists "Treasury stock" and "Other railroads' stock", which the design
  does not mention.
- The **income statement** always shows zero as "Other income".
- The **net worth graph** always spans 100 years from the start year, so a longer game is not shown
  completely.

In the code but not in the design:

- Dragging with the right mouse button moves the map, C centers it on the cursor, and a click on
  the mini map centers it there.

# Open Questions

This document collects planned features, known gaps, and options that are not decided or not
done yet. Remove an entry when it is settled, and describe the result in the document it
belongs to.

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

## Terrain variants

Cities, farms, and villages always look the same. `graphics/terrain` already holds variants that
add some variety: `City_0`, `City_1`, `Farm_0`, `Farm_1`, `Village_0`, `Village_1`, `slums_0`, and
`slums_1`. No code loads them yet; we want to use them later. Open points:

- Choosing the variant of a tile from its position on the map, so that a tile always looks the same
  without being saved or sent to the clients.
- Where the slums belong, as there is no such terrain type.
- The files: the number of tiles in the image of a terrain type already selects how it connects to
  its neighbors, so variants need their own rule.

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

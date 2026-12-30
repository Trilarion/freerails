# Client and Server

This document describes how client and server work together: moves and commands, what the
server trusts, who may take part in a game, how a client stays in sync, and how train motion
reaches the clients. The packages are described in [architecture_core.md](architecture_core.md)
and [architecture_client.md](architecture_client.md).

The server keeps the authoritative full game model. Each client keeps its own full copy of it.

## Moves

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
`move.automation`, which are not move generators, and it only ever sends moves to
clients, never generators. Before it checks or applies one, it replaces every player
reference in it, including in contained moves, with the player of the connection the
message arrived on (`withPlayer`). The moves it forwards to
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
The share and bond rules live in `Broker`, which the broker tab also uses.
The few moves clients send directly check their own content:
`ChangeEngineShopProductionMove` checks the train templates,
`ChangeTrainScheduleMove` only changes a schedule and only with the player's own
stations, and `ChangeGameSpeedMove` is only accepted from the host, which the server checks.
`ClientMoveTest` lists the complete set of types clients may send; anything a
client sends that the server cannot generate or check is refused.

## Commands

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

## Connections and messages

A connection starts with the log-on: the client sends a `LogOnRequest`, and the
server answers with a `LogOnResponse`. The server waits for the request without
holding its lock, so a client that connects but does not log on cannot hold up
the game or other clients, and `ServerHost` hands each accepted socket to the server
on its own virtual thread. Each side waits at most `NetworkLimits.LOG_ON_TIMEOUT`
for the other's part. A log-on that times out, or a client that sends anything
else first, only closes that one connection.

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

## Protocol version

Client and server only work together if they use the same version of the protocol,
`NetworkLimits.PROTOCOL_VERSION`. The client sends its version in `LogOnRequest` and the server its
own in `LogOnResponse`. The server refuses other versions, and the client also leaves a server whose
version differs, because a server from before there was a version does not check it. A missing
version is read as 0. The player is told which side is older.

**Increase the version once for each release in which anything that is sent has changed** since the
release before: the messages, but also the world and the moves, as the whole game world is sent.
When in doubt, increase it. Between releases it stays the same, so builds from different states of
the source code may not fit to each other although their versions are equal. No test checks this
rule.

Never remove or rename the fields of `LogOnRequest` and `LogOnResponse` or change their
`serialVersionUID`: other versions must be able to read them to find out that they do not fit.

## Architectural decision: local and remote servers are equal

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
  its use of its game store are the same. What differs
  is only what the application passes in when it composes the server (the stores,
  the port, and whether it listens on loopback only or on all interfaces; the launcher's
  option "Let other computers join" decides that for every role, and
  `Start.serverSocketAddress` knows no role).
- **Starting a server is not a server operation.** The only thing the application
  may do with a local server beyond composing it is to start and stop it
  (`LocalServer.start`: create the server with a new host token, listen on an address;
  `LocalServer.stop` when the user disconnects from it or the application ends).
  A server that stops finishes its current update and then disconnects all clients
  (`ServerHost.close`).
  Everything else goes through a client.
- **Same testing.** A game test that must hold for remote play runs over the
  protocol as a client would, and does not call `GameServer` methods that no message
  reaches.

A host who runs a server without playing is the same host client that has not joined the game:
its launcher logs on with the host token, chooses the game in the lobby, and starts it through
the protocol, as any host does. A game may have no player at all. The host token is part of the
server's configuration (`GameServer`'s constructor), made new at every start, and is the same
rule for every server.

The launcher has one way to reach a server: joining it by address (`LauncherViewModel.join`).
Hosting only starts the local server first and then joins the loopback address like any
client. `PackageDependencyTest` keeps the decision: `client` and `network` name no type of
`freerails.server`, and `LobbyProtocolTest` starts, saves, and loads games through two
clients over the protocol only.

The host token travels unencrypted, which is an
[open question](open_questions.md#unencrypted-tokens).

## Lobby, host, and seats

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
that the server has not yet noticed. A token the server does not know makes a new user who keeps
that token, because it may own a seat of a saved game that the server has not read yet, such as
after a restart: the user gets that seat as soon as the host prepares or loads the game. The log-on
name is only a label: it is unique regardless of case, at most 32 characters, and can be
changed at any time with `RenameCommandToServer`, without logging on again (the server answers
with `SetNameCommandToClient`). Tokens travel unencrypted, like the host token.

**Seats.** The seats are the players of the running game, and a seat's index is the player id.
Each seat has a state, shown to everyone in `SetSeatsCommandToClient`: *open* (no owner),
*held* (its owner is logged on), *reserved* (its owner has lost the connection) or *computer*
(the computer controls the player). A seat is owned by the token hash of its owner, kept in the
seat's `PlayerAccount` and saved with the game. A user holds at most one seat.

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
- A seat of the computer has no owner, and `Lobby` refuses to give it to a user, release it, or
  kick from it. It is marked in the `PlayerAccount`, so a saved game keeps it. The host starts a
  game with some of them (`NewGameCommandToServer.computerRailroads`, 0 to 9), named after the
  `Moguls`. The world does not know which players these are, and nothing acts for them yet.

**Railroad names** belong to the world, not to the seat: `World.getRailroadName`. A player
renames their railroad with a `RenameRailroadMove`, which clients may send.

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

The host token reaches the host in the way that suits the place. The application's own launcher
gets it from `LocalServer.start` and uses it automatically, so a player who hosts a game becomes
its host. The program that runs the server also writes the port, the token, and whether the server
runs inside the desktop application to the file `running-server` in the user's folder
(`UserFolders`, `RunningServerFile`), readable by its owner only and removed when the server
stops. Only one server runs per user and `--data-folder`, so there is one file; whoever takes the
server lock first removes a file left by a crash, so while the lock is held the file is current.
(The lock file itself cannot hold these values: on Windows no other process can read a locked
file.) An operator of a remote server gets the token from that server's machine the same way and
enters it in the "Host token" field of the launcher's first page. The file is only how the token
is handed over: the server knows nothing about it.

A desktop application that finds the server lock taken reads this file, and the launcher's choice
"This computer" joins that server. It joins a headless server with the host token and the user
token kept for that address,
so the user is its host and gets their seat back. A server inside another window already has
that window's user as its host, and both windows share the kept user tokens; logging on with
the kept token would replace the first window's connection. The second window therefore logs on
without any token, as a new user, and does not keep the token it gets. Two windows that join the
same headless server still share one identity, so the second replaces the first. The host
token from the file only ever goes to the server on this computer.

**Games and their seats.** Before a game, the lobby shows a roster: the users who joined the next
new game (`SetSeatsCommandToClient.Phase.ROSTER`). A new game gives a player to each holder of a
seat of the running game who is logged on, in seat order, then to the roster in the order they
joined, then one open seat per extra seat, then the computer's seats. A saved game is first
prepared: the host sends `PrepareLoadGameCommandToServer`, the server reads the game and sends
everyone its seats (`Phase.PREPARED`). Users whose token owns a seat hold it; the others take open
seats or change seats, and the host releases reserved ones. When the host loads the game, each
seat goes to the user who holds it. A game loaded without being prepared seats only the users
whose token owns a seat.

A new game can also start from the position of a saved game (`NewGameCommandToServer` with its
name). Its players keep their names and possessions but not their owners: if the game is
prepared, the users who are logged on keep the seats they hold, and all other seats are open.
The users who play on or joined take the open seats, preferably the one of their own name. Players
are added for those who find no seat, for the extra seats, and for the chosen number of
computer-controlled railroads (`Lobby.positionSeats`). The computer keeps the players it had.

**The server console** (`client.view.game.ServerConsole`, from the Game menu and the
launcher's lobby page) shows the seats and users of the server, lets everyone join, leave, take
a seat, and rename, and lets the host release, kick, and see the statistics (uptime, users,
seats, game ticks, memory, and the [load](#measuring-the-load)). It is a view of `ServerViewModel`, which only uses the protocol,
so it works the same for a local and a remote server. The memory is the Java heap in use in
the server's process, and the most it may grow to. A server the launcher started runs inside
the desktop application, so the launcher tells `ServerViewModel`, and the console says that the
memory includes the client's.

The launcher follows the same path for every server: the player enters a name and chooses the
server of this computer (which the launcher starts first, unless it runs already) or another one,
the client logs on, and the lobby page shows the seats and who is logged on. "I'm playing" joins
and leaves the game; for a player who started the server it is on at once. The host chooses a
scenario or saved game from the server's lists and starts it, a new game with the number of extra
seats and of computer-controlled railroads; selecting a saved game prepares it. A client whose
user wants to play joins a prepared game once if they own no seat in it, so it does not take a
seat back that the host releases. Taking a seat of a prepared game also keeps the user on the
roster, in case the host starts a new game after all. The launcher closes when the client's world
arrives, so for a host who does not play it stays open. Disconnecting logs the client off and
stops a server this launcher started.

The lobby messages are, to the server: `JoinGameCommandToServer` (a seat name, or none for the
first open seat), `LeaveGameCommandToServer`, `RenameCommandToServer`,
`ReleaseSeatCommandToServer` (seat name and whether to kick; host only),
`RequestServerStatsCommandToServer` (host only), `ShutdownCommandToServer` (host only; the server
stops only if its owner allows it: the headless `ServerMain` does, the server inside the desktop
application refuses, through `GameServer.setShutdownHandler`), and `NewGameCommandToServer`
(scenario or saved game, extra seats, and computer-controlled railroads). To the client:
`SetSeatsCommandToClient` (phase, saved game name, and the seats with their holders and states),
`SetNameCommandToClient` (confirms the user's name), `SetServerStatsCommandToClient` (uptime,
users, connections, seat counts, ticks, memory), `SetConnectedPlayersCommandToClient`, and
`NoSeatCommandToClient`. A command that fails comes back as a `ShowMessageCommandToClient` to its
sender only. The server handles all commands one at a time on its update path, so of two
simultaneous claims of one seat the first processed wins and the other gets that message.

## Keeping a client in sync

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

The client replaces its world in place where it can; see
[Replacing the world](architecture_client.md#replacing-the-world).

Moves that the server sends are applied even when they are not applicable on the client;
whether to resync instead is an
[open question](open_questions.md#server-moves-that-are-not-applicable-on-the-client).

## Measuring the load

Server and client always measure how busy they are, over the last seconds
(`util.concurrent.TimingWindow`). A `Connection` notes when each message arrived, before the
message waits in the queue.

- **Server** (`ServerLoad`, shown to the host in the server console through
  `SetServerStatsCommandToClient.Load`): the messages from clients that wait at an update; the
  reaction time, from the arrival of a client's move to its answer; the duration of an update; and
  how far the simulation is behind its schedule (`GameSimulation.behindMillis`). A reaction time
  and a delay of up to about one update interval (50 ms) are normal. The moves of the trains are
  made by the server itself and never wait in a queue, so too many trains show in the last two
  figures. When the game is more than a second behind, the server logs a warning, at most once a
  minute.
- **Client** (`ClientSession.measureLoad`, `MapFrameRenderer.load`, shown in the status bar if
  the option is on): the lag, which is how long messages waited in the client until they were
  applied; the round trip; and the time to render a frame of the map.

The clocks of two computers cannot be compared, so the client cannot measure how old a message
from the server is. Instead it sends a `PingCommandToServer` with its own time, which the server
returns in a `PongCommandToClient`. Both take their turn among the other messages, so the round
trip includes the wait for the next server update and in the client's queue. The client pings only
while the diagnostics are shown, every two seconds, and not while a ping is unanswered.

## Train motion

Only the server moves trains, and clients never simulate them. In each tick the server
advances the clock with an `AdvanceClockMove` and then lets `TrainDispatch` advance the
trains. When a train's current motion ends within the tick (`TrainMovement.isUpdateDue`),
`AdvanceTrainMoves` plans the next one and appends it with an `AddTrainMotionMove`. These
moves are not move generators, so clients cannot make them.

`OccupiedTracks` counts the moving trains of all players on each track section. It is built
once per tick and follows every train that moves on or has to wait, so that a section never
takes in more trains than fit, not even within a tick. `TrainDispatch` advances the trains of
all players in this order: trains with priority (`UnmodifiableSchedule.isPriority`) before the
others, and in both groups moving trains before stopped ones. It changes the order of the players from tick
to tick, so that nobody always wins a contested section.

A `TrainMotion` holds everything about one stretch of a train's journey: its path, speed
profile, train length, duration, and state. The world stores these motions, not positions, and a
train's position is a function of time (`Train.positionAt`). The server sends every move it
applies, the clock moves included, to all clients, which apply them in the same order. A motion
starts at the current time or when the train's previous motion ends, whichever is later
(`TrainRuntimeState.addActivity`). Both worlds have the same clock and the same previous
motion when they apply the move, so they compute the same start time. Positions are never
sent or corrected; if a client's world differs from the server's, the client
[resyncs](#keeping-a-client-in-sync) the whole world.

The client draws trains at its clock time plus the part of a tick that has passed, at the
game speed, since the last `AdvanceClockMove` arrived, but at most one tick
(`MapOverlay.interpolatedTime`). The next motion is always appended by the tick in which the
current one ends, so the client has the motion for every time it draws. The client therefore
shows the game one network delay behind the server and never runs ahead of the ticks it has
received. When ticks arrive in bursts (the server catching up, or a network delay), trains
stand still for up to a tick and then jump forward.

## Threads

Only the server's lock guards the server's world. The threads of the client are described in
[architecture_client.md](architecture_client.md#threads).

- **Connection reader** ("Connection Inbound Message Reader", a daemon, one per
  connection, in `util.net.Connection`): reads and decodes the incoming messages and
  queues them; it touches no game state. The game thread takes the queued messages in
  each tick, and the server in each update. While the queue is full, the reader waits. Each
  move of the simulation is a message, so the queue of the client is larger
  (`NetworkLimits.CLIENT_QUEUED_MESSAGES`) than that of the server: the client could not follow
  more moves per second than its queue holds in each tick.
- **Server threads** (daemons, in `ServerHost`): "Game Server" updates the server at a
  fixed interval; "Server Connection Acceptor" and "Server Connection Dispatcher" accept
  sockets and hand each to a virtual "Client Log-on" thread, which waits for the log-on
  without holding the server's lock. Every other server method runs under the
  `GameServer` lock.

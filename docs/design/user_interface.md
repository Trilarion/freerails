# User Interface Design

This document records the intended screen design. It is distilled from earlier design notes
and screenshots. Not every screen or detail is implemented in the current JavaFX client yet;
where they differ, treat this document as the target design. The game's rules and the general
visual and interaction style are in [specification.md](specification.md).

## Main window

The main window has a menu bar, the world view, a mini map, and a tab pane. The world
view fills most of the window. The mini map, the current cash, the date (year and month),
and the tab pane are arranged in a narrow column beside it. Pressing Tab moves keyboard
focus between the world view and the tab pane's content.

The menu bar contains:

- **Game**: New Game, Game Speed (Paused, Slow, Moderate, Fast), Save Game, Load Game,
  Exit Game. Only the host can start, save, and load games and change the game speed.
- **Server**: Server Console
- **Display**: Regional Display, Area, Detailed Area, Options
- **Reports**: Balance Sheet, Income Statement, Net Worth Graph, Stocks, Leaderboard,
  Accomplishments
- **Broker**: Call Broker
- **Help**: Controls, Quick Start, Manual, Report Bug, About

Menu items that have a keyboard shortcut show it.

## Keyboard shortcuts

Shortcuts follow one scheme, so that a key never means different things in different
places:

- **Function keys** work anywhere in the main window. They open sidebar tabs, select map
  modes, and start build actions, grouped in the keyboard's blocks of four: F1-F4 look,
  F5-F8 map mode, F9-F12 business. Shift and a function key is a related variant of the
  key's command.
- **Control and a letter** handle the game itself: new, save, load, pause, and exit.
- **Plain letters** are only used inside a context, such as the world view or the train
  orders screen, so they never clash with a global shortcut.
- **F10** (menu bar) and **F11** (full screen) are not used for game commands.

The shortcuts are:

- **F1**: controls (keyboard reference)
- **F2**: terrain info tab
- **F3**: station info tab
- **F4**: train list tab
- **Shift+F4**: orders of the selected train
- **F5**: build track mode
- **Shift+F5**: upgrade track mode
- **F6**: build station mode
- **Shift+F6**: build industry on the cursor tile
- **F7**: bulldoze mode
- **F8**: inspect mode
- **F9**: build train
- **Shift+F9**: build engine shop
- **F12**: call broker
- **Ctrl+N**, **Ctrl+S**, **Ctrl+L**: new game, save game, load game (host only)
- **Ctrl+P**: pause or resume the game (host only)
- **Ctrl+Q**: exit game

## World view

The world view can show the map at four zoom levels:

- Local detailed: 30 × 30 pixels per tile.
- Local: 15 × 15 pixels per tile.
- Network: scaled so that all of the player's stations are visible. It shows trains,
  stations, and track, but not geography.
- Regional: scaled so that the whole map is visible. The mini map is hidden.

## Cursor

The map cursor is visible only while the world view has keyboard focus, and its
appearance shows its current mode. It starts at the top-left tile. When a game is loaded
or a new game is started on a map of the same size as the previous one, the cursor keeps
its previous position.

- **Place station mode** starts when the player selects a station type on the build tab.
  The cursor shows the radius of the selected station type. It is red when the station
  cannot be built on the tile and white otherwise; this reflects whether building is
  actually possible, not merely whether the tile has track. Clicking the left mouse
  button tries to place the station. If the station is built, the cursor returns to its
  previous mode; otherwise it stays in place station mode. The right mouse button or
  Esc cancels and returns to the previous mode.
- **Build track mode**: dragging with the left mouse button shows the proposed track,
  and releasing the button builds it. The right mouse button or Esc cancels the proposed
  track. Track can also be built by moving the cursor with the number pad keys; control
  and the arrow keys only move the cursor.
- **Upgrade track mode** and **remove track mode**: dragging with the left mouse button
  shows the proposed change, and releasing the button applies it. In these modes the
  keyboard only moves the cursor: only building track is done with the keyboard, so a
  cursor move never upgrades or removes track by accident.
- **Inspect mode** shows information about the tile under the cursor. The cursor moves
  without building, upgrading, or removing anything.

## Train roster tab

The train roster shows each train's wagons and whether they are full or empty, together
with the train's relative speed and destination. Double-clicking a train in the roster
or on the map, or pressing Enter while the roster has focus, opens its train report.

## Build tab

The build tab is a panel of icon buttons arranged in rows: build mode, track type,
bridges, tunnels, and stations. The track types are standard and double track; the
bridges are wooden trestle, steel girder, and stone masonry; the stations are depot,
station, and terminal. The bridge and tunnel rows each have a "none" button. There are
five build modes:

- **Build track** (shows track type, bridges, and tunnels): dragging the mouse, or moving
  the cursor with the number pad, builds track: the selected track type on clear terrain,
  the selected bridge type over rivers (if one is selected), and a tunnel through hills and
  mountains (if tunnels are selected).
- **Upgrade track** (shows track type and bridges): dragging the mouse upgrades track and
  bridges along the path to the selected types. The keyboard only moves the cursor.
- **Build station** (shows stations): selecting a station type enters place station mode.
- **Bulldoze** (shows no options): dragging the mouse removes the track along the path. The
  keyboard only moves the cursor.
- **Inspect** (shows no options): nothing is built, upgraded, or removed when the cursor
  moves.

Below the selectors, the build tab has buttons that build a train, an engine shop, and an
industry on the cursor tile. There is no build menu; the build tab holds all build
actions. Each build mode and build action has a shortcut (see Keyboard shortcuts).

Clicking the build tab must not take keyboard focus away from the world view, because
that would interrupt building track with the keyboard. When a game is started or loaded,
the build mode defaults to build track, with standard track, wooden trestle bridges, and
tunnels selected.

## Broker

The broker screen has a bonds part and a stocks part. For the player's company it shows
the company name, a portrait of its president, net worth, cash, and outstanding bonds,
with actions to issue or repay a bond. It also shows the stock price per share and how
the shares are held: by the public, in the company's treasury, and by each other player.
Actions next to the holdings buy or sell shares. The same overview (net worth, cash,
loans, share price, and holdings) is shown for every other railroad.

## Station report

The station report has three tabs:

- **Supply and demand** lists each cargo type with whether the station will pay for it
  (that is, whether it is demanded), how much the station supplies in cars per year,
  and how many car loads are waiting for pickup. Supply and waiting cargo are shown as
  rows of wagon icons.
- **Trains** lists every train scheduled to stop at the station, with one row per
  scheduled stop, so a train that stops several times has several rows. The columns
  are the train, the station it comes from, the wagons it delivers, the wagons it picks
  up (or "automatic" or "no change"), and the station it goes to next.
- **Improvements** shows the improvements built at the station and lets the player buy
  more.

## Station list

The station list shows a summary of each station: name, type, cargo waiting, and revenue
this year.

## Train report

The train report shows the train's current consist as a picture of the engine and wagons,
followed by a summary of its cargo, for example "Mail (27); Passengers (72)". Below it is
the schedule: each stop names the station and its consist instruction (for example
"select wagons automatically"), and an arrow marks the next stop. Buttons add a station
or add priority orders. "Last" and "next" buttons step through the player's trains, and
further buttons open the train list or close the report.

## Train list

The train list shows each of the player's trains as a picture of its engine and wagons.
Selecting a train and choosing "show details" opens its train report.

## Select station

When choosing a station for a schedule stop, the screen shows the player's stations on
a simplified map as small squares labeled with their stop numbers; a station used by
several stops lists all of them, such as "2, 3". The stop being edited is named in the
title (for example "Stop 3"), and the route between stops is drawn as a dotted line. A
side panel shows the station under the cursor or selection: its name, the cargo waiting
there with quantities, and the cargo it demands. The station can be changed with the
mouse or number pad and accepted with a click or Enter.

## Newspaper

Important events are announced on a newspaper page laid over the game: a "News Weekly"
masthead, a large headline, and a "click to continue" button.

## Leaderboard

The leaderboard lists every player, ordered by net worth, with the player's name, net
worth, and number of stations.

## Balance sheet

The balance sheet for the current year has a total column and a year-to-date change
column. It lists the assets (operating funds, track, stations, rolling stock, and
industries), the liabilities (outstanding loans and stockholders' equity), and profit.

## Income statement

The income statement for the current year has a year-to-date column and a total column.
It lists revenues by category (mail, passengers, fast freight, slow freight, bulk freight,
and other income), expenses (interest and fees, train maintenance, track maintenance, and
station maintenance), and profit.

## Net worth graph

The net worth graph plots each player's net worth over time, one line per player with a
legend. The time axis spans the whole period of the game, for example 1840 to 1940.

## Cargo chart

The cargo chart shows where each cargo type is supplied and demanded. Each row has:

- the raw materials needed, if any,
- the source of supply,
- the supply rate in cars per year,
- the cargo type,
- the sources of demand, with the number of tiles needed to create demand,
- the cargo that is produced from it, if any.

For example, a refinery turns oil into petroleum, which a factory demands to produce
export goods. Manufactured goods are supplied by harbors and demanded by cities (two
tiles needed) or villages (four tiles needed). The chart can be printed.

## Report bug dialog

The report bug dialog is available from the Help menu and is also shown after an
unexpected error. It explains how to report a bug in the project's issue tracker:
include the steps to reproduce it (with a saved game if helpful), what was expected,
and what happened instead (with a screenshot if helpful). It shows diagnostic details
that can be copied to the clipboard: operating system and version, Java VM and version,
and FreeRails version and build. After an unexpected error it also suggests a bug title
of the form "<exception type> at <file> line <line number>" and includes the stack trace.

## Load game

The load game dialog lists the saved games of the server, so in a network game the server's
saved games are shown. Only the host can open it. "Load" is enabled only when a game is
selected and loads that game, "Cancel" closes the dialog, and "Refresh" updates the list after
files were added, removed, or renamed.

## Server console

The server console shows the seats of the game and who is logged on. Everyone can join or
leave the game, take an open seat, and change their name there. The host can also release
seats, kick players, see the server's statistics, and shut down a dedicated server.

The user's name is at the top. Below it, the seats (about 60% of the width) and the logged-on
users are side by side; both lists take all the height that is left and scroll on their own.
The buttons that act on seats are below the seats. At the bottom, the host sees the
statistics as labels with values, and "Shut down server" apart from the seat buttons. The
window has a minimum size, at which everything is still readable.

## Launcher

The launcher guides the player through three pages: game type, player and server, and lobby.
Player name, server address, port, and screen mode are remembered from the last time the
launcher was run. A message line shows progress, failures, and the first invalid value of the
page. The rules for hosts and seats are in [specification.md](specification.md).

### Game type

- **Start a network game**: hosts a game on this computer and plays in it. This is also the
  way to play alone.
- **Join a network game**: joins a game on a server that is already running.
- **Server only**: runs a server on this computer and controls it without playing.

Choices that the way FreeRails was started does not allow are disabled or hidden.

### Player and server

The page asks for the player name, which defaults to the operating-system user name, and for
the screen mode, windowed or full screen. The other fields depend on the game type:

- **Start a network game** and **Server only**: the port of the local server and "Allow other
  computers to join", which is off for a hosted game and on when FreeRails was started for
  running only a server.
- **Join a network game**: the host name and port of the server and, optionally, its host
  token, which makes the player the host.

The port defaults to 55000. "Log on" starts the local server, if the game type needs one, and
logs on to the server. It is disabled while a value is invalid, which is checked as text is
entered:

- The player name is empty: "Please set a name for your player."
- The host name is empty: "Please enter a host name."
- The port is not a number from 0 to 65535: "A valid port value is between 0 and 65535."

If the server cannot be started or reached, or refuses the log-on, the reason is shown and the
player can correct the values and try again.

### Lobby

The lobby shows who is logged on, with the host marked, and the seats: the players of the next
new game, the seats of the saved game the host selected, or the seats of the running game.
Everyone can join or leave the game, take an open seat of a saved or running game, and change
their name. A player who hosts a game joins it automatically; the others press "Join the game".

The host also chooses a scenario or a saved game from the server's lists, sets the number of
open seats for latecomers (0 to 9), and can open the server console. "Start game" is enabled
only for the host and only when a scenario or saved game is selected.

The launcher closes and the game window opens when the game begins; a player who takes a seat
in a running game gets there directly. With "Server only", the launcher stays open while the
game runs, and closing it stops the server.

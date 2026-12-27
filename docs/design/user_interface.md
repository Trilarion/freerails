# User Interface Design

This document records the intended screen design. It is distilled from earlier design notes
and screenshots. Not every screen or detail is implemented in the current JavaFX client yet;
where they differ, treat this document as the target design. The parts that are missing are
listed as [implementation gaps](open_questions.md#implementation-gaps). The game's rules and the general
visual and interaction style are in [specification.md](specification.md).

## Main window

The main window has a menu bar, the world view, a mini map, a tab pane, and a status bar.
The world view takes most of the window's width. The mini map and the tab pane are arranged
in a column beside it, which takes between a quarter and a third of the window's width;
ideally the user can adjust its width within that range. The mini map fills the width of
the column or the height of its space, keeping the map's aspect ratio, and is centered in
that space. It is drawn like a small atlas map: soft terrain colors, shaded hills and
mountains, smooth coasts and rivers, and the track as dark lines; with enough room also
stations, cities, villages, and markers for industries. The status bar at the bottom shows,
from left to right, the date (year and month), the game speed, the zoom buttons of the world view,
messages, the diagnostics if they are switched on, and at its right end the current cash. The game speed is one compact control of fused
icon buttons: Paused, Slow, Moderate, and Fast, whose names are tooltips. Only the host can
change the speed. A new or loaded game starts paused. Clicking Paused while the game is paused
resumes it, like Ctrl+P: at the speed it had before the pause, or Slow if it has been paused
since it started. The zoom buttons are two fused icon buttons, minus and plus, for every player;
a button is disabled when the world view cannot zoom further its way. The speed and zoom buttons
do not take the keyboard focus. The diagnostics are one line that is updated every second: how
far the client lags behind, the round trip to the server, the time to draw a frame, and the frames
per second; its tooltip explains them and has further figures.

Tab moves the keyboard focus in a cycle: from the world view to the first control of the
selected tab, through the tab's controls, and after the last one back to the world view.
Shift+Tab goes the other way round. The tab headers, the mini map, and the menu bar are not
part of the cycle; the function keys switch the tabs. A tab without controls that can take the
focus leaves the focus on the world view.

The menu bar contains:

- **Game**: New Game, Load Game, Save Game, Server Console, Options, Exit Game. Only the host
  can start, save, and load games. Options chooses the map style
  (Natural or Vintage), and switches the cargo, names, and influence of the stations on the map, the
  diagnostics, the sounds, and full screen on and off. The diagnostics are off at every start. The
  map style, sounds, and full screen are remembered. Options also chooses the
  [language](translation.md#the-language-setting), which takes effect after a restart. Esc
  does not leave full screen, because it cancels the track preview.
- **Help**: Manual, Controls, Cargo Chart. Manual opens the player manual of the installation in the
  system browser.

The tab pane has the tabs Terrain, Station, Build, Trains, Broker, and Reports.
They are opened there or with their shortcuts, not from the menu bar. Each tab header shows an
icon beside its title: mountains, a station, a hammer and wrench, a train, a bank, and a bar
chart.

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
- **F11** switches full screen, as in other programs, and **F10** (menu bar) is not used.

The shortcuts are:

- **F1**: controls (keyboard reference)
- **F2**: terrain info tab
- **Shift+F2**: cargo chart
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
- **F11**: full screen on or off
- **F12**: broker tab
- **Shift+F12**: reports tab
- **Ctrl+N**, **Ctrl+S**, **Ctrl+L**: new game, save game, load game (host only)
- **Ctrl+P**: pause or resume the game (host only)
- **Ctrl+Q**: exit game
- **Tab**, **Shift+Tab**: move the focus between the world view and the selected tab

## World view

The terrain, towns, and industries are one continuous picture without visible tiles, seen from
above. Each player chooses its style, also during a game: Natural has soft colors with light and
shadow, Vintage looks like an old survey map with ink lines on paper. The style changes neither the
track, the stations, and the trains nor the mini map. Where the picture is not drawn yet, the map
shows plain colors or an enlarged picture for a moment.

The world view can show the map at three zoom levels:

- Close: 48 × 48 pixels per tile.
- Medium: 24 × 24 pixels per tile.
- Far: 12 × 12 pixels per tile. Cargo at stations is hidden and city names are smaller, so
  that they do not cover the map.

Apart from that, all levels show the same content, and the player can build at each of them.
Control and the mouse wheel zoom around the mouse pointer; **+** and **-** zoom around the
cursor; the zoom buttons of the status bar zoom around the middle of the view. The mouse wheel
alone scrolls the map. The mini map is visible at every zoom level.

Dragging with the right mouse button scrolls the map, and **C** centers the view on the cursor.
A click on the mini map centers the view on that point.

## Cursor

The map cursor is always visible, and its appearance shows its current mode. In a loaded game it starts on the
player's most recently built station, so that the player continues where they left off; in a
new game, or without stations, it starts on the land tile nearest the center of the map. The
view starts centered on it. The game records no build order, so the station with the highest
number counts as the most recent; after a station was removed, a later station may reuse its
lower number.

Brackets mark the corners of the tile (at the farthest zoom level they are drawn larger than the tile, so that
the cursor stays easy to find), and a badge shows the mode: a white plus for building
track or a station, a yellow arrow for upgrading, a red cross for removing, and a blue "i" for
inspecting. The cursor pulses gently but never disappears.

- **Place station mode** starts when the player selects a station type on the build tab.
  The cursor follows the mouse, so it shows where the station would go before the click,
  and it still moves with the keyboard. It shows the radius of the selected station type. It is red when the station
  cannot be built on the tile and white otherwise; this reflects whether building is
  actually possible, not merely whether the tile has track. Clicking the left mouse
  button tries to place the station; on a smaller station of the player it upgrades that
  station. If the station is built, the cursor returns to its previous mode; otherwise it
  stays in place station mode. The right mouse button or Esc cancels and returns to the
  previous mode.
- **Build track mode**: dragging with the left mouse button shows the proposed track and,
  below the cursor, its cost with the right-of-way part, and releasing the button builds it.
  The right mouse button or Esc cancels the proposed track. Track can also be built by moving
  the cursor with the number pad keys; control and the arrow keys only move the cursor.
- **Upgrade track mode** and **remove track mode**: dragging with the left mouse button
  shows the proposed change and its cost or refund, and releasing the button applies it. In
  these modes the keyboard only moves the cursor: only building track is done with the
  keyboard, so a cursor move never upgrades or removes track by accident.
- **Inspect mode** shows information about the tile under the cursor. The cursor moves
  without building, upgrading, or removing anything.

## Train list tab

The train list shows each of the player's trains as a picture of its engine and wagons, with a
bar under each wagon that shows how full it is. Below the picture are the train's destination
and its speed, as a share of the top speed of a train of that length, or why the train stands:
"stopped" or "waiting for full load". A priority service is marked "Priority". Clicking a train centers the map on it.

Double-clicking a train in the list, pressing Enter while the list has focus, or the button
"Train report" opens its train report. So does double-clicking one of the player's own trains on
the map; a click on a tile next to the train counts too, because trains move. In the build
station mode, where a click builds, a double-click opens no report.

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

Below the rows, the build tab has buttons that build a train, an engine shop, and an
industry on the cursor tile. There is no build menu; the build tab holds all build
actions. Each build mode and build action has a shortcut (see Keyboard shortcuts).

Clicking the build tab must not take keyboard focus away from the world view, because
that would interrupt building track with the keyboard. When a game is started or loaded,
the build mode defaults to build track, with standard track, wooden trestle bridges, and
tunnels selected.

## Broker tab

The broker tab shows the player's own company and below it another railroad, which the player
selects. The figures follow the game while the tab is shown. For the player's company it shows
the company name, a portrait of its president, net worth, cash, loans, and outstanding bonds,
with actions to issue or repay a bond. It also shows the stock price per share and how
the shares are held: by the public, in the company's treasury, and by each other player.
The same overview without the number of bonds is shown for the other railroad. If there is
none, the tab says so.

"Buy" and "Sell" stand next to the holding that they change: the treasury of the player's own
company, and the player's holding in the other railroad, which is listed even without shares.
Shares are traded in bundles, whose size is given above the holdings.

The portrait is an oval frame with a silhouette and the president's initials, on a background
that depends on the player. It stands in for real portraits (see
[open questions](open_questions.md#portraits-to-choose-from)).

## Station report

The station report shows the player's station under the cursor: its name and type, and three
tabs. Elsewhere it shows a hint instead.

- **Supply and demand** lists each cargo type with whether the station will pay for it
  (that is, whether it is demanded), how much the station supplies in cars per year,
  and how many car loads are waiting for pickup. Supply and waiting cargo are shown as
  rows of wagon icons, one for each car load and at most ten, with the exact number beside
  them. Waiting cargo that the station neither demands nor supplies is listed, too.
- **Trains** lists every train scheduled to stop at the station, with one row per
  scheduled stop, so a train that stops several times has several rows. The columns
  are the train, the station it comes from, the wagons it delivers, the wagons it picks
  up (or "automatic" or "no change"), and the station it goes to next. Double-clicking a
  row, or pressing Enter on it, opens the train report.
- **Improvements** shows the improvements built at the station and lets the player buy
  more. The price is on the button, which builds without a further question.

## Station list

The station list shows a summary of each station: name, type, cargo waiting, and revenue
this year. The revenue has two columns: "Delivered" for the cargo that reached the station, and
"Picked up" for the cargo that came from it, once it is delivered and paid. Each payment
appears at both of its stations, so the columns are not added up. The list is a table at
the top of the Station tab, above the report of the station under the cursor. Clicking a
column header sorts it; at first it is sorted by name, and the cargo waiting and the revenue
sort by their amounts. Moving the cursor onto a station selects it in the list; clicking a
station, or pressing Enter on it, moves the cursor there and centers the map on it.

## Train report

The train report shows the train's current consist as a picture of the engine and wagons,
followed by a summary of its cargo, for example "Mail (27); Passengers (72)". Below it is
the schedule: each stop names the station and its consist instruction (for example
"select wagons automatically"), and an arrow marks the next stop. Buttons add a station
or an urgent stop, and edit the selected stop: its station, its place in the schedule,
and its consist. "Last" and "next" buttons step through the player's trains, and
further buttons open the train list or close the report. The check box "Priority service" lets the
train go before others on contested track. The report follows the game while it
is open.

## Select station

When choosing a station for a schedule stop, the screen shows the player's stations and
track on a simplified map without terrain, the stations as small squares labeled with their stop numbers; a station used by
several stops lists all of them, such as "2, 3". The stop being edited is named in the
title (for example "Stop 3"), and the route between stops is drawn as a dotted line. A
side panel shows the station under the cursor or selection: its name, the cargo waiting
there with quantities, and the cargo it demands, as they were when the screen opened.
The numbers and the route show the schedule with the selected station.

Moving the mouse selects the nearest station; the number pad and the arrow keys select the
next one in their direction. A click or Enter accepts the station, and Esc cancels. The
game runs on meanwhile: if the schedule changed, no station of an existing stop is changed,
and a message says so.

## Newspaper

Important events are announced on a newspaper page laid over the game: a "News Weekly"
masthead, a large headline, and a "click to continue" button.

## Reports tab

Buttons at the top of the reports tab select a report: the balance sheet, the income statement,
the leaderboard, or the net worth graph. The report is shown below them and follows the game
while the tab is shown.

## Leaderboard

The leaderboard lists every player, ordered by net worth, with the names of the railroad and the
player, net worth, and number of stations.

## Balance sheet

The balance sheet for the current year has a total column and a year-to-date change
column. It lists the assets (operating funds, track, stations, rolling stock, industries,
treasury stock, and other railroads' stock), the liabilities (outstanding loans and
stockholders' equity), and profit, which is the assets minus the liabilities.

Two of the assets are shares, which the player trades on the broker tab:

- **Treasury stock** is the railroad's own shares that it has bought back from the public.
- **Other railroads' stock** is the shares it holds in all other railroads together.

Both are valued at the current share price, not at the price paid, so their value and the
profit on the balance sheet change with the share prices even without a trade. The income
statement, in contrast, shows a gain only when shares are sold. The year-to-date column values
the shares bought minus those sold this year at the current price; it leaves out the change in
value of shares held since earlier years.

## Income statement

The income statement for the current year has a year-to-date column and a total column.
It lists revenues by category (mail, passengers, fast freight, slow freight, bulk freight,
and gains on shares sold), expenses (interest and fees, train maintenance, track maintenance, and
station maintenance), and profit. The gains on shares sold are those on shares of other railroads:
what a sale brought in minus the average price paid for the shares of that railroad held, negative
for a loss. Trading the railroad's own shares is not income.

## Net worth graph

The net worth graph plots each player's net worth over time, one line per player with a
legend. The time axis spans 100 years from the start of the game, for example 1840 to 1940. In
a longer game it moves along and shows the last 100 years up to the current one.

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
tiles needed) or villages (four tiles needed).

The chart is a dialog, opened from the Help menu. It has one block for each cargo type, with the
sources on the left and the demands on the right. An industry supplies as much as it gets of
its raw materials, each of which is enough alone, so its rate reads "as delivered". Cargo
without a source or a demand says so. The chart shows the rules of the scenario, not what is on
the map. "Print..." prints it in landscape, scaled down to fit one page.

## Load game

The load game dialog lists the saved games of the server, so in a network game the server's
saved games are shown. Only the host can open it. "Load" is enabled only when a game is
selected and loads that game, "Cancel" closes the dialog, and "Refresh" updates the list after
files were added, removed, or renamed.

## Railroad name

"Rename railroad..." in the Game menu opens a dialog with the current name of the player's
railroad. If a name is refused, such as one that another railroad has, the dialog stays open and
says why. The title of the game window shows the name. The broker, the leaderboard, and the net
worth graph show each railroad with its player, such as "Erie Railroad (Anna)".

## Server console

The server console shows the seats of the game and who is logged on. Everyone can join or leave
the game, take an open seat, and change their name there. The host can also release seats, kick
players (except for the computer's seats, which are marked "computer"), see the server's
statistics, and shut down a dedicated server.

The user's name is at the top. Below it, the seats (about 60% of the width) and the logged-on
users are side by side; both lists take all the height that is left and scroll on their own.
The buttons that act on seats are below the seats. At the bottom, the host sees the
statistics as labels with values, and "Shut down server" apart from the seat buttons. The
window has a minimum size, at which everything is still readable.

## Launcher

The launcher has two pages: the server to connect to, and the server's lobby. With the default
values, a player who plays alone only presses "Connect" and "Start game". The player name, the
chosen server, its address, and the port are remembered from the last time. A message line shows
progress, failures, and the first invalid value of the first page. The rules for hosts and seats
are in [specification.md](specification.md).

### Connect

The page asks for the player name, which defaults to the operating-system user name, and for the
server:

- **This computer** starts a server on this computer. Its fields are "Let other computers join",
  which is off at each start so that nobody opens a server without noticing, and the port.
- **Another server** connects to a server that is already running. Its fields are the host name,
  the port, and optionally the host token, which makes the player the host.

Below, the player chooses the language of the user interface. A note says that another choice takes
effect after a restart.

If a server of the same user already runs on this computer, "This computer" joins that one instead
of starting another, has no fields, and says so:

- a server without a window: the player becomes its host;
- a server inside another FreeRails window, whose player is the host: the player joins as an
  additional player and needs a name of their own;
- another window that hosts no game yet: "Connect" is disabled until it does. The launcher looks
  again whenever it gets the focus.

The way FreeRails was started can leave only one of the two choices: "Another server" for
`--client`, and "This computer" for `--server`, where other computers can join unless the box is
cleared.

The port defaults to 55000. "Connect" is the default button. It is disabled while a value that the
chosen server needs is invalid, which is checked as text is entered:

- The player name is empty: "Please set a name for your player."
- The host name is empty: "Please enter a host name."
- The port is not a number from 0 to 65535: "A valid port value is between 0 and 65535."

If the server cannot be started or reached, or refuses the log-on, the reason is shown and the
player can correct the values and try again.

### Lobby

The left half is about the game, the right half about the players.

**Game.** A line says what the lobby waits for, such as "Waiting for Anna to start the game."
Below it, the host chooses from one list with the headings "New game", for the scenarios, and
"Saved games". The first scenario is selected. For a new game, the host sets the number of open
seats for latecomers (0 to 9) and of computer-controlled railroads (0 to 9, at first 0). "Start
game", the default button, starts the selected scenario or continues the selected saved game.
"Start as new game" starts a new game from the position of the selected saved game: those who play
now take over its railroads, whoever owned them. Only the host sees the list and these buttons.

**Players.** The list shows the seats, with the host marked: the players of the next new game, the
seats of the saved game the host selected, or the seats of the running game. A line below it names
who is logged on without playing.

The box "I'm playing" says whether the user plays. It shows what the server has confirmed, so it
clears again if no seat is free. It is ticked at the start for a player who started the server,
except with `--server`, and not for others. A user who plays gets their own seat in the saved game
the host selects, or else the first open one; "Take seat" takes a certain one.

The other buttons are:

- **Disconnect** goes back to the first page and stops the server if this launcher started it.
- **Server console...** opens the server console, where everyone can change their name.

The launcher asks before it disconnects or closes if that ends a running game or disconnects
others, and before the host replaces a running game.

The launcher closes and the game window opens when a game begins in which the user plays; a user
who takes a seat in a running game gets there directly. For a host who does not play, the lobby
stays open while the game runs, and the host can still start to play by taking an open seat.

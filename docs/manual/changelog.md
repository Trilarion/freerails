# Changelog

:::{note}
Compressed change log. The full entries are in the git history.
From 2017 on this change log describes the publication date and changes of every released version.
:::

## FreeRails continuation (2017-2026)

0.5.0, not released yet (only a part of the changes so far)

- The terrain, towns, and industries of the main map are drawn as one continuous picture, in the
  style Natural or Vintage (Game > Options > Map style)
- New games keep the terrain of the scenario instead of scattering farms, jungle, and desert at
  random; the cities still get random tiles
- The game is available in English and German (Game > Options > Language, or in the launcher)
- The manual comes with the game and opens in the system browser (Help > Manual)
- The game also starts if the settings file is damaged: it uses the defaults, says so, and keeps the
  old file under another name
- Clients and servers with versions that do not fit to each other say so when you connect
- The launcher and Help > About show the version, and the option `--debug` makes the log more detailed
- Settings, saved games, and the log are in the standard folders of the operating system, for example
  `%LOCALAPPDATA%\FreeRails User Data` on Windows. The old folder `FreeRails User Data` directly in
  the home folder is not used any more: settings start anew, and games saved by older versions
  cannot be loaded. The old folder is not changed; you can delete it
- The option `--data-folder` puts all files in another folder
- There are packages for Windows and Linux, but none for macOS

Jan 2, 2018, FreeRails 0.4.1

- No changes in functionality, artwork or user interface
- Code of version 0.4.0 made runnable on Java 8 and with a slight round of code cleanup

## FreeRails and FreeRails3 (2002-2016)

Luke Lindsay started this change log on Feb 16, 2002 and wrote most of the entries
until Sep 3, 2006, integrating patches from other contributors:

- Scott Bennett: city names and placement, station cargo supply, cargo pickup and drop-off,
  terrain randomisation, menu mnemonics.
- Robert Tuck: separation of client and server, networking, launcher, Mac OS X fixes,
  train graphics, performance.
- Jan Tozicka: game speed and pause handling, quick start, building track by dragging,
  path finder fixes.
- JonLS (Ant build file), Karl-Heinz Pennemann (map scrolling with the mouse), and
  Vincenzo Di Massa (station distance).

In 2016 lukeyj continued the project as FreeRails3.

### 2016

- Dec 25: FreeRails3 (lukeyj) re-added the station info panel, shows only the goods that
  a station supplies or demands, moved the build to Maven, and collected file paths in
  constants.

### 2006

- Sep 3: moving trains get priority over stationary trains.
- Sep 1: track contention.
- Aug 31: the cheat menu returned.
- Jul 24: the list of saved games updates when files change.

### 2005

- Sep 10 to Sep 19: fixes to the stock market, bonds, and the broker screen.
- Aug 24 to Sep 8: launcher improvements, including choosing a saved game and loading
  games across the network.
- May 22: track path finding up to 20 times faster.
- Feb 4 to Apr 10: new train movement classes.
- Jan 17: new track graphics and a large round of bug fixes.

### 2004

- Dec 14 to Dec 18: track types are chosen to suit the terrain, and bridges and tunnels
  are built automatically.
- Nov 15: moved to Java 1.5.
- Oct 13 to Oct 18: fixes for network games and an option to turn off sound.
- Sep 18: building industries, showing which player is winning, automatic schedules, a
  profit graph, building track by dragging the mouse, and changing the game speed from
  network clients.
- Aug 10: city growth.
- Jul 6: sound.
- Jun 6: logging.
- May 31: a formal functional specification, movable dialogs, and options to show
  station names, spheres of influence, and waiting cargo.
- Apr 30: quick start option (Jan Tozicka).
- Apr 5 to Apr 7: boxes showing cargo waiting at stations, non-overlapping stations, and a
  scaled overview map taken from Railz.
- Apr 1: trains stop at stations, and the "wait until full" order.
- Mar 29 to Mar 30: income statement and balance sheet.
- Mar 1 to Mar 3: multiplayer support with separate bank accounts, trains, and track.

### 2003

- Dec 30: moves are executed on the server and passed between threads through queues.
- Dec 24: release.
- Dec 12: new train graphics (Robert Tuck).
- Oct 13: network play (Robert Tuck).
- Aug 25 to Aug 28: new train orders dialog; train speed depends on the number of wagons
  and fares on the distance travelled.
- Aug 19: client and server separated (Robert Tuck).
- Aug 11: yearly track maintenance, and cargo conversion by industries near stations.
- Jul 8 to Jul 30: finances, with a starting balance of $1,000,000, costs for track,
  stations and trains, and payment for delivered cargo.
- Jun 11: trains pick up and drop off cargo, making the game playable (Scott Bennett).
- Jun 1: game time passes in real time.
- May 31: building and removing track can be undone; stations receive cargo from what
  they supply.
- Apr 10: city names and random city placement (Scott Bennett).
- Apr 4: simple train schedules.
- Jan 12: the `checkdep` Ant target checks the dependencies between packages.

### 2002

- Nov 30: an A* path finder controls train movement.
- Nov 8: stations can be built (F8).
- Nov 5: trains move.
- Oct 16: the world packages were made free of dependency cycles.
- Oct 13: trains can be built (F7), though they do not move yet.
- Aug 26: games can be loaded and saved, and new games started.
- Jun 21: full-screen mode, an active rendering game loop, and an FPS counter.
- Feb 16: this change log started.

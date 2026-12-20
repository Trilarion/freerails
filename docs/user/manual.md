# Player Manual

## How to play

1. Open the Terrain tab (F2) and move the cursor to see what tiles supply and demand.
2. Pick two cities 10-20 tiles apart. A station demands passengers and mail once its area
   covers at least 2 city tiles or 4 village tiles.
3. Build track between them: drag the mouse, or use the number pad with Num Lock on.
4. Build a station in each city (F6, choose a station type, click a tile on the track).
   Station areas must not overlap.
5. Build an engine shop at one of the stations (Shift+F9). It costs 10,000.
6. Build a train (F9): choose the engine shop and an engine. Add no wagons; they are then
   chosen automatically at each stop.
7. The game starts paused. Start the clock with Ctrl+P or a speed button in the status bar.

## Game controls

Press F1 in the game to see all shortcuts.

### Anywhere in the game window

Function keys open tabs, select map modes, and start build actions; Shift gives a related
variant. Control and a letter handle the game itself.

- **F1**: show the keyboard reference
- **F2**: Terrain tab
- **F3**: Station tab: the list of your stations with their type, waiting cargo, and revenue this
  year (click a column header to sort, click a station to move the cursor to it), and below it
  the report of the station under the cursor
- **F4**: Trains tab
- **Shift+F4**: report of the selected train
- **F5**: build track mode
- **Shift+F5**: upgrade track mode
- **F6**: build station mode: choose a station type, then click a tile on existing track. The
  area around the cursor shows the station's reach, in red if it cannot be built there; Esc or a right
  click goes back to the previous mode
- **Shift+F6**: build an industry on the cursor tile
- **F7**: bulldoze mode
- **F8**: inspect mode: move the cursor without building anything
- **F9**: build a train (after building an engine shop)
- **Shift+F9**: build an engine shop (at an existing station; costs 10,000)
- **F11**: full screen on or off
- **F12**: Broker tab: issue and repay bonds, and buy and sell shares
- **Shift+F12**: Reports tab: balance sheet, income statement, leaderboard, and net worth graph
- **Ctrl+N**: new game
- **Ctrl+S**: save game
- **Ctrl+L**: load game
- **Ctrl+P**: pause or resume the game (host only)
- **Ctrl+Q**: exit game
- **Tab**: move the keyboard focus from the map view to the selected tab, through its controls,
  and back to the map view; **Shift+Tab** goes the other way

F10 opens the menu bar. The build actions are also buttons on the Build tab.

The buttons next to the date in the status bar set the game speed: paused, slow, moderate, and
fast. Only the host can change it. Every new or loaded game starts paused; the host starts it
with a speed button, or with Ctrl+P or the pause button, which resume at slow speed the first time
and later at the speed before the pause.

**Game > Options** chooses what the map shows at stations, whether sounds play, and whether the
game fills the screen. FreeRails remembers the last two. Esc does not leave full screen.

### On the map view

- Build track: drag the mouse, or use the number pad, in build track mode. While you drag, the
  cost is shown below the cursor. It includes the right-of-way, which costs more on difficult
  terrain such as hills and rivers; the Terrain tab shows it for each tile.
- Upgrade a station: in build station mode, choose a larger station type and click the station.
- Upgrade or remove track: drag the mouse in upgrade track or bulldoze mode.
- Move the cursor: Ctrl and the arrow keys.
- Scroll the map: drag with the right mouse button.
- Center the map on the cursor: C.
- Cancel the track preview: Esc or the right mouse button.

### Train report

The train report shows the train's engine and wagons, the cargo on board, and its stops, with
an arrow at the stop it heads for. Last and Next step through your trains; Train list goes back
to the Trains tab. Select a stop and use the buttons to add,
remove, or reorder stops, add an urgent stop, send the train to a stop now, or change a
stop's station. For a stop's wagons, choose Keep consist, Auto consist, or add and remove
wagons yourself. For a stop with wagons added by hand, Toggle wait until full makes the
train wait there until they are full.

# Playing with others

Several people can play one game over a network. One of them hosts the game on their
computer, or a server runs on its own; the others join it. A server runs one game at a
time.

## Hosting a game

1. Start FreeRails and enter your name.
2. Choose **This computer**, tick **Let other computers join**, and press **Connect**. This starts
   your server and takes you to its lobby. You are the **host**.
3. Choose a new game or a saved game. For a new game, choose with **Open seats for latecomers**
   how many extra seats it starts with (0 to 9). Players who arrive after the start can take
   these seats. With **Computer-controlled railroads** you add up to 9 rivals. For now they
   only exist and do nothing.
4. Wait until everybody is on the list of players, and press **Start game**. A saved game is continued:
   everybody gets their own railroad back. To let those who play now take over the railroads of a
   saved game, whoever owned them, press **Start as new game** instead.

To run the server without playing, clear **I'm playing** before you start the game. The lobby then
stays open, and you control the server from there. Tick the box again to take an open seat.

## Joining a game

1. Start FreeRails and enter your name.
2. Choose **Another server**, enter its host name and port, and press **Connect**. A host token is
   needed only if you want to control a server that you run yourself.
3. The lobby shows who plays. Tick **I'm playing** to play, or select an open seat and press
   **Take seat**. The game window opens when the host starts the game, or at once if it is
   already running.

If a server of yours already runs on this computer, **This computer** joins it instead of
starting another one. A server that runs on its own makes you its host. If the server runs in
another FreeRails window, you join as an additional player and need a different name.

Connecting to a server and playing are two separate steps. You can stay in the lobby without a
seat, clear **I'm playing** to give up your seat again, and press **Disconnect** to choose
another server. If you started the server, disconnecting stops it.

## Seats

Every player in a game has a seat. A seat is

- **open**: nobody owns it, and anyone who is logged on may take it;
- **held**: its owner is logged on;
- **reserved**: its owner lost the connection. The seat waits for them, and nobody else
  can take it until the host releases it;
- **computer**: the computer controls the railroad, and nobody can take or release the seat.

When a game is running you can only take an open seat; joining never adds a new player.
If there is no open seat, wait until a player leaves or the host releases one.

## Coming back after losing the connection

The first time you log on to a server, it gives your computer a secret token, which
FreeRails keeps in the file `server-tokens.json` in its
[settings folder](#where-freerails-keeps-your-files). When you log on
to the same server again, the token proves who you are, and you get your seat back, even
after the server has been restarted with a saved game. You do not need a password.
If you delete the token file or play on another computer, you log on as a new user and
your old seat stays reserved until the host releases it.

## Changing your name

Open **Server console...** in the lobby or in the game, enter a new name, and press **Change
name**. You do not log on again. Names must be unique, ignoring case, and at most 32 characters
long.

Your railroad has a name of its own, which it gets from the scenario at the start. To change it,
choose **Game > Rename railroad...** at any time during the game. The same rules apply to it.

## The server console

In a game, open **Game > Server console...**; in the lobby, press **Server console...**. It
shows the seats and who is logged on, and everybody can join, leave, take a seat, and change their
name here. The host can also:

- **Release seat**: open the seat of a player who is away or no longer wanted;
- **Kick from seat**: do the same, and bar that player from taking this seat again;
- **Shut down server**: stop a dedicated server (see below); the server inside the game
  window cannot be stopped this way;
- read the server's statistics: uptime, users, connections, seats, game ticks, and memory.
  **Java memory** is what the server's program currently uses and the most it may use. If you
  host the game on your own computer, this includes your own game window. The number goes up
  and down, because unused memory is only cleaned up from time to time.

## What only the host can do

The host starts, loads, and saves games, sets the game speed (and pauses with Ctrl+P),
releases and kicks players, and sees the server statistics. When the host loads a saved
game, players whose token owns a seat get it back; others take the seats that are open.
Games saved with an earlier version load with all seats open.

Tokens and the host token travel over the network unencrypted. Play on networks you trust.

## Versions

All players and the server need versions of FreeRails that fit to each other. If they do not, the
launcher says so when you connect, and which side is older. Your version is in the lower right
corner of the launcher and in Help > About in the game. The easiest way is that everybody uses the
same version.

## If something goes wrong

FreeRails writes the log file `freerails.log`; Help > About shows where it is. Attach it to a
report of an error. Look at it before, because it can contain names, such as those of your saved
games and your folders. Start FreeRails or the server with the option `--debug` for a more
detailed log.

(where-freerails-keeps-your-files)=
## Where FreeRails keeps your files

- Windows: `%LOCALAPPDATA%\FreeRails` (enter this in the address bar of the Explorer)
- macOS: `~/Library/Application Support/FreeRails`, the log in `~/Library/Logs/FreeRails`
- Linux: settings in `~/.config/freerails`, saved games in `~/.local/share/freerails`, the log in
  `~/.local/state/freerails`

Start FreeRails or the server with `--data-folder <folder>` to keep all files in another folder, for
example on a USB stick.

## Running a dedicated server

You do not need the game window to host. The server package (`freerails-server-<version>.zip`)
runs on any computer with Java 21 and has no graphics:

    bin/freerails-server --port 55000

The server is open to the network; add `--local-only` to allow only this computer. It prints its
port and the file with the **host token**, `running-server`. Start FreeRails on another computer,
choose **Another server**, and enter the host name, port, and the host token to become the host:
you then choose the game and manage the seats. Only one server runs for each user at a time,
unless each has its own `--data-folder` and port.

Stop the server with Ctrl+C in its terminal, with **Shut down server** in the server console of
the host, or on the same computer with `bin/freerails-server --stop`, and the same `--data-folder`
if you used one. Shutting down disconnects everyone and ends the game, so save it first.

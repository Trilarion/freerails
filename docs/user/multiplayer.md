# Playing with others

Several people can play one game over a network. One of them hosts the game on their
computer, or a server runs on its own; the others join it. A server runs one game at a
time.

## Hosting a game

1. Start FreeRails and choose **Start a network game**.
2. Enter your player name and the server port, and choose a scenario or a saved game.
3. Under **Open seats for latecomers**, choose how many extra seats the game starts with
   (0 to 9). Players who arrive after the start can take these seats.
4. Start the game. You join it automatically and are the **host**.

Choose **Server only** to run the server without playing; you then stay on the lobby page
and control the game from there.

## Joining a game

1. Choose **Join a network game**.
2. Enter your player name, the host name, and the port of the server. A host token is
   needed only if you want to control a server that you run yourself.
3. The lobby page shows who is logged on and the seats of the game. Press **Join the game**
   to take a seat, or select a seat and press **Take seat**.

Logging on to a server and joining the game are two separate steps. You can stay on the
lobby page without a seat, and press **Leave the game** to give up your seat again.

## Seats

Every player in a game has a seat. A seat is

- **open**: nobody owns it, and anyone who is logged on may take it;
- **held**: its owner is logged on;
- **reserved**: its owner lost the connection. The seat waits for them, and nobody else
  can take it until the host releases it.

When a game is running you can only take an open seat; joining never adds a new player.
If there is no open seat, wait until a player leaves or the host releases one.

## Coming back after losing the connection

The first time you log on to a server, it gives your computer a secret token, which
FreeRails keeps in the file `server-tokens.json` in its settings folder. When you log on
to the same server again, the token proves who you are, and you get your seat back, even
after the server has been restarted with a saved game. You do not need a password.
If you delete the token file or play on another computer, you log on as a new user and
your old seat stays reserved until the host releases it.

## Changing your name

Enter a new name and press **Change name**, in the lobby or in the server console. You do
not log on again, and the name of your railroad changes too. Names must be unique, ignoring
case, and at most 32 characters long.

## The server console

In a game, open **Server > Server console...**. It shows the seats and who is logged on,
and everybody can join, leave, take a seat, and change their name here. The host can also:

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

## Running a dedicated server

You do not need the game window to host. The server package (`freerails-server-<version>.zip`)
runs on any computer with Java 21 and has no graphics:

    bin/freerails-server --port 55000

The server is open to the network; add `--local-only` to allow only this computer. It prints
its port and the file with the **host token**, which is in the folder `FreeRails User Data`
in the home folder of the user who runs it. Start FreeRails on another computer, choose
**Join a network game**, and enter the host name, port, and the host token to become the
host: you then choose the game and manage the seats. Only one server runs for each user at a
time.

Stop the server with Ctrl+C in its terminal, with **Shut down server** in the server console
of the host, or on the same computer with `bin/freerails-server --stop` (add `--port` if it
runs on another port than 55000). Shutting down disconnects everyone and ends the game, so save
it first.

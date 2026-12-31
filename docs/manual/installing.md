# Installing and starting

Download FreeRails from the page of the
[releases](https://github.com/Trilarion/freerails/releases). There is one installer for each
system, and it contains everything that FreeRails needs.

The installers are not signed, because certificates cost money. Windows and macOS therefore warn you
when you open them for the first time. Only continue if you got the file from the page above.

## Windows

1. Open the file that ends with `.msi`. If Windows shows a blue warning, choose **More info** and
   then **Run anyway**.
2. Follow the steps of the installer. It installs FreeRails only for you and needs no administrator
   rights.
3. Start FreeRails from the start menu or with the icon on the desktop.

If you choose another folder in the installer, take a new one that is only for the program. Removing
FreeRails deletes this folder with everything in it.

## macOS

The installer is for Macs with an Apple processor (M1 or newer).

1. Open the file that ends with `.dmg` and drag FreeRails into the folder Applications.
2. Start FreeRails from there. If macOS refuses, open **System Settings > Privacy & Security**,
   scroll down, and choose **Open Anyway**.

## Linux

The installer is a `.deb` package for Debian, Ubuntu, and systems based on them, on 64-bit PCs.
Install it in a terminal in the folder with the downloaded file, with the name of your file:

    sudo apt install ./<file>.deb

Then start FreeRails from the menu of your desktop, where it is among the games.

## Without an installer

The ZIP files `freerails-<version>-win.zip`, `-mac.zip`, and `-linux.zip` need no installation, but
Java 21 or newer has to be on your computer, for example from [Adoptium](https://adoptium.net/).
Unpack the file for your system and start `bin\freerails.bat` on Windows or `bin/freerails` on the
other systems.

## Your first game

1. FreeRails starts with the launcher. Enter your name. You can also choose the language there.
2. Leave **This computer** selected and press **Connect**.
3. Choose a map under **New game** and press **Start game**.
4. Follow the steps under [How to play](#how-to-play).

To play with others, see [Playing with others](multiplayer.md).

## Updating and removing

To update, install the new version over the old one. To remove FreeRails, use **Settings > Apps** on
Windows, move FreeRails from the folder Applications to the trash on macOS, or run
`sudo apt remove freerails` on Linux.

Your saved games and settings are in [another folder](#where-freerails-keeps-your-files), so they
stay in both cases. Delete that folder yourself if you do not need them any more.

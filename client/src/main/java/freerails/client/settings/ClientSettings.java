/*
 * FreeRails
 * Copyright (C) 2000-2026 The FreeRails Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package freerails.client.settings;

import freerails.network.NetworkLimits;

import java.util.Objects;

/**
 * The user's client settings.
 *
 * @param playerName the player name used to log on
 * @param fullScreen whether the game window starts in full-screen mode
 * @param playSounds whether the game plays sounds
 * @param serverHost host of the remote server to join
 * @param serverPort port to host on or to join, from 0 to 65535
 * @param joinsOtherServer whether the launcher starts with joining another server instead of
 *                         playing on this computer
 * @param mapStyle the look of the main map; {@code null}, as for a style this version does not know, gives
 *                 the natural one
 * @param language the language of the user interface; {@code null}, as for a language this version does not
 *                 know, gives that of the operating system
 */
public record ClientSettings(String playerName, boolean fullScreen, boolean playSounds,
                             String serverHost, int serverPort, boolean joinsOtherServer,
                             MapStyle mapStyle, Language language) {

    /** Port used when none is configured. */
    public static final int DEFAULT_PORT = NetworkLimits.DEFAULT_PORT;

    /**
     * Checks the settings.
     *
     * @throws NullPointerException if the player name or server host is null
     * @throws IllegalArgumentException if the port is outside 0 to 65535
     */
    public ClientSettings {
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(serverHost, "serverHost");
        mapStyle = Objects.requireNonNullElse(mapStyle, MapStyle.NATURAL);
        language = Objects.requireNonNullElse(language, Language.SYSTEM);
        if (serverPort < 0 || serverPort > 65535) {
            throw new IllegalArgumentException("Port out of range: " + serverPort);
        }
    }

    /**
     * Returns the default settings: the operating system's user name as player name, a
     * window, sound off, the default port on this computer, where the user plays, the natural
     * map, and the language of the operating system.
     *
     * @return the default settings
     */
    public static ClientSettings defaults() {
        return new ClientSettings(Objects.requireNonNullElse(System.getProperty("user.name"), "Player"),
                false, false, "127.0.0.1", DEFAULT_PORT, false, MapStyle.NATURAL,
                Language.SYSTEM);
    }

    /**
     * Returns these settings with another player name.
     *
     * @param name the player name
     * @return the changed settings
     */
    public ClientSettings withPlayerName(String name) {
        return new ClientSettings(name, fullScreen, playSounds, serverHost, serverPort, joinsOtherServer, mapStyle,
                language);
    }

    /**
     * Returns these settings with another screen mode.
     *
     * @param full whether the game window starts in full-screen mode
     * @return the changed settings
     */
    public ClientSettings withFullScreen(boolean full) {
        return new ClientSettings(playerName, full, playSounds, serverHost, serverPort, joinsOtherServer, mapStyle,
                language);
    }

    /**
     * Returns these settings with sounds switched on or off.
     *
     * @param sounds whether the game plays sounds
     * @return the changed settings
     */
    public ClientSettings withPlaySounds(boolean sounds) {
        return new ClientSettings(playerName, fullScreen, sounds, serverHost, serverPort, joinsOtherServer, mapStyle,
                language);
    }

    /**
     * Returns these settings with another server host.
     *
     * @param host the server host
     * @return the changed settings
     */
    public ClientSettings withServerHost(String host) {
        return new ClientSettings(playerName, fullScreen, playSounds, host, serverPort, joinsOtherServer, mapStyle,
                language);
    }

    /**
     * Returns these settings with another server port.
     *
     * @param port the port, from 0 to 65535
     * @return the changed settings
     */
    public ClientSettings withServerPort(int port) {
        return new ClientSettings(playerName, fullScreen, playSounds, serverHost, port, joinsOtherServer, mapStyle,
                language);
    }

    /**
     * Returns these settings with another choice of the server.
     *
     * @param other whether the launcher starts with joining another server
     * @return the changed settings
     */
    public ClientSettings withJoinsOtherServer(boolean other) {
        return new ClientSettings(playerName, fullScreen, playSounds, serverHost, serverPort, other, mapStyle,
                language);
    }

    /**
     * Returns these settings with another look of the main map.
     *
     * @param style the look
     * @return the changed settings
     */
    public ClientSettings withMapStyle(MapStyle style) {
        return new ClientSettings(playerName, fullScreen, playSounds, serverHost, serverPort, joinsOtherServer, style,
                language);
    }

    /**
     * Returns these settings with another language of the user interface.
     *
     * @param chosen the language
     * @return the changed settings
     */
    public ClientSettings withLanguage(Language chosen) {
        return new ClientSettings(playerName, fullScreen, playSounds, serverHost, serverPort, joinsOtherServer,
                mapStyle, chosen);
    }
}

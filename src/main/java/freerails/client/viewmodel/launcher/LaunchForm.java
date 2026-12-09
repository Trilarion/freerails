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

package freerails.client.viewmodel.launcher;

import freerails.client.settings.ClientSettings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The values the user enters in the launcher: their validation, and the settings they are kept
 * in. Confined to the user interface thread.
 */
public final class LaunchForm {

    /** The message for an invalid port. */
    static final String INVALID_PORT = "A valid port value is between 0 and 65535.";

    private final ObservableValue<LaunchMode> mode;
    private final Consumer<ClientSettings> settingsChanged;
    private final StringProperty serverPort = new SimpleStringProperty(this, "serverPort");
    private final StringProperty playerName = new SimpleStringProperty(this, "playerName");
    private final StringProperty password = new SimpleStringProperty(this, "password", "");
    private final StringProperty hostToken = new SimpleStringProperty(this, "hostToken", "");
    private final StringProperty remoteHost = new SimpleStringProperty(this, "remoteHost");
    private final StringProperty remotePort = new SimpleStringProperty(this, "remotePort");
    private final BooleanProperty fullScreen = new SimpleBooleanProperty(this, "fullScreen");
    private final BooleanProperty openToNetwork = new SimpleBooleanProperty(this, "openToNetwork");
    private ClientSettings settings;

    /**
     * Creates the form, filled with the settings.
     *
     * @param mode the launch mode, which decides which port the settings keep
     * @param settings the user's settings
     * @param settingsChanged receives the settings whenever the user changes them
     */
    LaunchForm(ObservableValue<LaunchMode> mode, ClientSettings settings, Consumer<ClientSettings> settingsChanged) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.settingsChanged = Objects.requireNonNull(settingsChanged, "settingsChanged");
        serverPort.set(String.valueOf(settings.serverPort()));
        playerName.set(settings.playerName());
        remoteHost.set(settings.serverHost());
        remotePort.set(String.valueOf(settings.serverPort()));
        fullScreen.set(settings.fullScreen());
        openToNetwork.set(mode.getValue() == LaunchMode.SERVER_ONLY);
        for (StringProperty field : List.of(serverPort, playerName, remoteHost, remotePort)) {
            field.addListener((observable, oldValue, newValue) -> persist());
        }
        fullScreen.addListener((observable, oldValue, newValue) -> persist());
    }

    /**
     * Runs a task whenever a value that is validated changes.
     *
     * @param task the task
     */
    void onChange(Runnable task) {
        for (StringProperty field : List.of(serverPort, playerName, remoteHost, remotePort)) {
            field.addListener((observable, oldValue, newValue) -> task.run());
        }
    }

    /**
     * Returns the port of the local server.
     *
     * @return the property
     */
    public StringProperty serverPortProperty() {
        return serverPort;
    }

    /**
     * Returns the player name.
     *
     * @return the property
     */
    public StringProperty playerNameProperty() {
        return playerName;
    }

    /**
     * Returns the password that protects the player's seat; blank for none. It is not saved in
     * the settings.
     *
     * @return the property
     */
    public StringProperty passwordProperty() {
        return password;
    }

    /**
     * Returns the host token of the server to join, which makes the user its host; blank for
     * none. It is not saved in the settings.
     *
     * @return the property
     */
    public StringProperty hostTokenProperty() {
        return hostToken;
    }

    /**
     * Returns the host name of the remote server.
     *
     * @return the property
     */
    public StringProperty remoteHostProperty() {
        return remoteHost;
    }

    /**
     * Returns the port of the remote server.
     *
     * @return the property
     */
    public StringProperty remotePortProperty() {
        return remotePort;
    }

    /**
     * Returns whether the local server accepts clients from other computers. It is not saved in
     * the settings; a server-only launcher starts with it on, any other with it off.
     *
     * @return the property
     */
    public BooleanProperty openToNetworkProperty() {
        return openToNetwork;
    }

    /**
     * Returns whether the game window fills the screen.
     *
     * @return the property
     */
    public BooleanProperty fullScreenProperty() {
        return fullScreen;
    }

    /**
     * Returns what is wrong with the values of a player who hosts or joins.
     *
     * @return the first message, or an empty string if the values are valid
     */
    String playerMessage() {
        String name = playerName.get();
        if (name == null || name.isEmpty()) {
            return "Please set a name for your player.";
        }
        if (mode.getValue() != LaunchMode.JOIN_GAME) {
            return serverPortMessage();
        }
        String host = remoteHost.get();
        if (host == null || host.isEmpty()) {
            return "Please enter a host name.";
        }
        return invalidPortMessage(remotePort.get());
    }

    /**
     * Returns what is wrong with the port of the local server.
     *
     * @return the message, or an empty string if the port is valid
     */
    String serverPortMessage() {
        return invalidPortMessage(serverPort.get());
    }

    /** Takes the valid field values into the settings and reports changed settings. */
    void persist() {
        ClientSettings changed = settings;
        String name = playerName.get();
        if (name != null && !name.isEmpty()) {
            changed = changed.withPlayerName(name);
        }
        String host = remoteHost.get();
        if (host != null && !host.isEmpty()) {
            changed = changed.withServerHost(host);
        }
        String portText = mode.getValue() == LaunchMode.JOIN_GAME ? remotePort.get() : serverPort.get();
        if (invalidPortMessage(portText).isEmpty()) {
            changed = changed.withServerPort(parsePort(portText));
        }
        changed = changed.withFullScreen(fullScreen.get());
        if (!changed.equals(settings)) {
            settings = changed;
            settingsChanged.accept(changed);
        }
    }

    /**
     * Returns the message for an invalid port.
     *
     * @param value the entered port
     * @return the message, or an empty string if the port is valid
     */
    private static String invalidPortMessage(String value) {
        try {
            parsePort(value);
            return "";
        } catch (IllegalArgumentException e) {
            return INVALID_PORT;
        }
    }

    /**
     * Parses a TCP port.
     *
     * @param value the entered port
     * @return the port
     * @throws IllegalArgumentException if the value is not a port from 0 to 65535
     */
    static int parsePort(String value) {
        int port;
        try {
            port = Integer.parseInt(Objects.requireNonNullElse(value, ""));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(INVALID_PORT);
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException(INVALID_PORT);
        }
        return port;
    }
}

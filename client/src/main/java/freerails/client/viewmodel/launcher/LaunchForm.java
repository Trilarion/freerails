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

import freerails.client.i18n.Messages;
import freerails.client.settings.ClientSettings;
import freerails.client.settings.Language;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The values the user enters on the launcher's first page: their validation, and the settings they
 * are kept in. Confined to the user interface thread.
 */
public final class LaunchForm {

    private final boolean startsServer;
    private final boolean choiceOffered;
    private final Consumer<ClientSettings> settingsChanged;
    private final ObjectProperty<ServerChoice> serverChoice =
            new SimpleObjectProperty<>(this, "serverChoice", ServerChoice.THIS_COMPUTER);
    private final StringProperty serverPort = new SimpleStringProperty(this, "serverPort");
    private final StringProperty playerName = new SimpleStringProperty(this, "playerName");
    private final StringProperty hostToken = new SimpleStringProperty(this, "hostToken", "");
    private final StringProperty remoteHost = new SimpleStringProperty(this, "remoteHost");
    private final StringProperty remotePort = new SimpleStringProperty(this, "remotePort");
    private final BooleanProperty openToNetwork = new SimpleBooleanProperty(this, "openToNetwork");
    private final ObjectProperty<Language> language = new SimpleObjectProperty<>(this, "language");
    private final BooleanBinding languageChanged;
    private ClientSettings settings;

    /**
     * Creates the form, filled with the settings.
     *
     * @param choices the servers the user may choose from, at least one
     * @param startsServer whether the choice of this computer starts a server, which needs a port
     * @param openToNetwork whether the server this launcher starts first accepts other computers
     * @param settings the user's settings
     * @param settingsChanged receives the settings whenever the user changes them
     */
    LaunchForm(List<ServerChoice> choices, boolean startsServer, boolean openToNetwork, ClientSettings settings,
               Consumer<ClientSettings> settingsChanged) {
        this.startsServer = startsServer;
        this.settings = Objects.requireNonNull(settings, "settings");
        this.settingsChanged = Objects.requireNonNull(settingsChanged, "settingsChanged");
        choiceOffered = choices.size() > 1;
        if (!choiceOffered) {
            serverChoice.set(choices.getFirst());
        } else if (settings.joinsOtherServer()) {
            serverChoice.set(ServerChoice.OTHER_SERVER);
        }
        serverPort.set(String.valueOf(settings.serverPort()));
        playerName.set(settings.playerName());
        remoteHost.set(settings.serverHost());
        remotePort.set(String.valueOf(settings.serverPort()));
        this.openToNetwork.set(openToNetwork);
        Language used = settings.language();
        language.set(used);
        languageChanged = language.isNotEqualTo(used);
        language.addListener((observable, oldValue, newValue) -> persist());
        onChange(this::persist);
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
        serverChoice.addListener((observable, oldValue, newValue) -> task.run());
    }

    /**
     * Returns the server to connect to.
     *
     * @return the property
     */
    public ObjectProperty<ServerChoice> serverChoiceProperty() {
        return serverChoice;
    }

    /**
     * Returns the port of the server this launcher starts.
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
     * Returns the host token of the other server, which makes the user its host; blank for none. It
     * is not saved in the settings.
     *
     * @return the property
     */
    public StringProperty hostTokenProperty() {
        return hostToken;
    }

    /**
     * Returns the host name of the other server.
     *
     * @return the property
     */
    public StringProperty remoteHostProperty() {
        return remoteHost;
    }

    /**
     * Returns the port of the other server.
     *
     * @return the property
     */
    public StringProperty remotePortProperty() {
        return remotePort;
    }

    /**
     * Returns whether the server this launcher starts accepts clients from other computers. It is
     * not saved in the settings, so that nobody opens a server without noticing.
     *
     * @return the property
     */
    public BooleanProperty openToNetworkProperty() {
        return openToNetwork;
    }

    /**
     * Returns the language of the user interface, which is used from the next start on.
     *
     * @return the property
     */
    public ObjectProperty<Language> languageProperty() {
        return language;
    }

    /**
     * Returns whether the chosen language is another one than that the application was started with.
     *
     * @return the binding
     */
    public BooleanBinding languageChangedBinding() {
        return languageChanged;
    }

    /**
     * Returns what is wrong with the values the chosen server needs.
     *
     * @return the first message, or an empty string if the values are valid
     */
    String validationMessage() {
        String name = playerName.get();
        if (name == null || name.isBlank()) {
            return Messages.text("launcher.no_name");
        }
        if (serverChoice.get() == ServerChoice.THIS_COMPUTER) {
            return startsServer ? invalidPortMessage(serverPort.get()) : "";
        }
        String host = remoteHost.get();
        if (host == null || host.isBlank()) {
            return Messages.text("launcher.no_host");
        }
        return invalidPortMessage(remotePort.get());
    }

    /** Takes the valid values into the settings and reports changed settings. */
    private void persist() {
        ClientSettings changed = settings.withLanguage(language.get());
        boolean other = serverChoice.get() == ServerChoice.OTHER_SERVER;
        if (choiceOffered) {
            changed = changed.withJoinsOtherServer(other);
        }
        String name = playerName.get();
        if (name != null && !name.isBlank()) {
            changed = changed.withPlayerName(name);
        }
        String host = remoteHost.get();
        if (host != null && !host.isBlank()) {
            changed = changed.withServerHost(host);
        }
        String portText = other ? remotePort.get() : serverPort.get();
        if ((other || startsServer) && invalidPortMessage(portText).isEmpty()) {
            changed = changed.withServerPort(parsePort(portText));
        }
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
            return Messages.text("launcher.invalid_port");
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
            throw new IllegalArgumentException(Messages.text("launcher.invalid_port"));
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException(Messages.text("launcher.invalid_port"));
        }
        return port;
    }
}

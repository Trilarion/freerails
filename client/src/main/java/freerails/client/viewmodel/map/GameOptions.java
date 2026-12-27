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

package freerails.client.viewmodel.map;

import freerails.client.settings.ClientSettings;
import freerails.client.settings.Language;
import freerails.client.settings.MapStyle;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.concurrent.atomic.AtomicReference;

/**
 * What the map shows and how it looks, whether the status bar shows diagnostics, whether sounds play,
 * whether the window fills the screen, and the language. The menu binds its items to these properties in both
 * directions. Confined to the user interface thread.
 */
public final class GameOptions {

    /** Whether sounds play when a game starts. */
    public static final boolean DEFAULT_PLAY_SOUNDS = false;

    private final BooleanProperty showStationNames = new SimpleBooleanProperty(this, "showStationNames", true);
    private final BooleanProperty showCargoAtStations = new SimpleBooleanProperty(this, "showCargoAtStations", true);
    private final BooleanProperty showStationBorders = new SimpleBooleanProperty(this, "showStationBorders", true);
    private final BooleanProperty showDiagnostics = new SimpleBooleanProperty(this, "showDiagnostics");
    private final BooleanProperty playSounds = new SimpleBooleanProperty(this, "playSounds", DEFAULT_PLAY_SOUNDS);
    private final BooleanProperty fullScreen = new SimpleBooleanProperty(this, "fullScreen");
    private final ObjectProperty<MapStyle> mapStyle = new SimpleObjectProperty<>(this, "mapStyle", MapStyle.NATURAL);
    private final ObjectProperty<Language> language = new SimpleObjectProperty<>(this, "language", Language.SYSTEM);

    /** Creates the options with their defaults. */
    public GameOptions() {}

    /**
     * Creates options that start with the user's settings and keep the user's changes in them.
     *
     * @param settings the settings, which are replaced when an option they hold changes
     * @return the options
     */
    public static GameOptions keptIn(AtomicReference<ClientSettings> settings) {
        GameOptions options = new GameOptions();
        options.playSounds.set(settings.get().playSounds());
        options.fullScreen.set(settings.get().fullScreen());
        options.mapStyle.set(settings.get().mapStyle());
        options.language.set(settings.get().language());
        options.playSounds.addListener((observable, oldValue, newValue) ->
                settings.updateAndGet(old -> old.withPlaySounds(newValue)));
        options.fullScreen.addListener((observable, oldValue, newValue) ->
                settings.updateAndGet(old -> old.withFullScreen(newValue)));
        options.mapStyle.addListener((observable, oldValue, newValue) ->
                settings.updateAndGet(old -> old.withMapStyle(newValue)));
        options.language.addListener((observable, oldValue, newValue) ->
                settings.updateAndGet(old -> old.withLanguage(newValue)));
        return options;
    }

    /**
     * Returns whether the map shows the stations' names.
     *
     * @return the property
     */
    public BooleanProperty showStationNamesProperty() {
        return showStationNames;
    }

    /**
     * Returns whether the map shows the cargo waiting at stations.
     *
     * @return the property
     */
    public BooleanProperty showCargoAtStationsProperty() {
        return showCargoAtStations;
    }

    /**
     * Returns whether the map shows the area stations serve.
     *
     * @return the property
     */
    public BooleanProperty showStationBordersProperty() {
        return showStationBorders;
    }

    /**
     * Returns whether the status bar shows how busy the client is. It is off at every start.
     *
     * @return the property
     */
    public BooleanProperty showDiagnosticsProperty() {
        return showDiagnostics;
    }

    /**
     * Returns whether sounds play.
     *
     * @return the property
     */
    public BooleanProperty playSoundsProperty() {
        return playSounds;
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
     * Returns the look of the main map.
     *
     * @return the property
     */
    public ObjectProperty<MapStyle> mapStyleProperty() {
        return mapStyle;
    }

    /**
     * Returns the language of the user interface, which is used from the next start on.
     *
     * @return the property
     */
    public ObjectProperty<Language> languageProperty() {
        return language;
    }
}

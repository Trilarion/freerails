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

package freerails.client.viewmodel.game;

import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;

import java.util.concurrent.Executor;

/**
 * The display options of the game window: what the map shows and whether sounds play.
 * Listeners are told whenever an option changes. The values may be read from any thread.
 */
public final class DisplayOptions {

    /** Whether sounds play when a game starts. */
    public static final boolean DEFAULT_PLAY_SOUNDS = false;

    private final Listeners<Runnable> listeners = new Listeners<>();
    private volatile boolean showStationNames = true;
    private volatile boolean showCargoAtStations = true;
    private volatile boolean showStationBorders = true;
    private volatile boolean playSounds = DEFAULT_PLAY_SOUNDS;

    /** Creates the default display options: everything shown, sounds as {@link #DEFAULT_PLAY_SOUNDS}. */
    public DisplayOptions() {}

    /**
     * Returns whether station names are shown.
     *
     * @return whether station names are shown
     */
    public boolean showStationNames() {
        return showStationNames;
    }

    /**
     * Sets whether station names are shown.
     *
     * @param show whether station names are shown
     */
    public void setShowStationNames(boolean show) {
        if (show != showStationNames) {
            showStationNames = show;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Returns whether the cargo waiting at the player's stations is shown.
     *
     * @return whether cargo at stations is shown
     */
    public boolean showCargoAtStations() {
        return showCargoAtStations;
    }

    /**
     * Sets whether the cargo waiting at the player's stations is shown.
     *
     * @param show whether cargo at stations is shown
     */
    public void setShowCargoAtStations(boolean show) {
        if (show != showCargoAtStations) {
            showCargoAtStations = show;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Returns whether the station influence borders are shown.
     *
     * @return whether station borders are shown
     */
    public boolean showStationBorders() {
        return showStationBorders;
    }

    /**
     * Sets whether the station influence borders are shown.
     *
     * @param show whether station borders are shown
     */
    public void setShowStationBorders(boolean show) {
        if (show != showStationBorders) {
            showStationBorders = show;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Returns whether sounds play.
     *
     * @return whether sounds play
     */
    public boolean playSounds() {
        return playSounds;
    }

    /**
     * Sets whether sounds play.
     *
     * @param play whether sounds play
     */
    public void setPlaySounds(boolean play) {
        if (play != playSounds) {
            playSounds = play;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Subscribes a listener that is called whenever an option changes.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public Subscription subscribe(Runnable listener, Executor executor) {
        return listeners.subscribe(listener, executor);
    }
}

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

package freerails.client.service.construction;

import freerails.model.construction.BuildTrackStrategy;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.concurrent.Listeners;
import freerails.util.concurrent.Subscription;

import java.util.Objects;
import java.util.OptionalInt;
import java.util.concurrent.Executor;

/**
 * What the construction services build: the build mode, the track types chosen for each
 * terrain, and the station type chosen for placement. The services of one game share one
 * instance. Listeners are told whenever a setting changes. The values may be read from any
 * thread.
 */
public final class BuildSettings {

    private final Listeners<Runnable> listeners = new Listeners<>();
    private volatile BuildMode mode = BuildMode.BUILD_TRACK;
    private volatile BuildTrackStrategy trackStrategy;
    private volatile OptionalInt stationType = OptionalInt.empty();

    /**
     * Creates settings that build track with a strategy and have no station type chosen.
     *
     * @param trackStrategy the track types to build
     */
    public BuildSettings(BuildTrackStrategy trackStrategy) {
        this.trackStrategy = Objects.requireNonNull(trackStrategy, "trackStrategy");
    }

    /**
     * Creates settings that build track with the default track types of a world.
     *
     * @param world the world
     * @return the settings
     */
    public static BuildSettings forWorld(UnmodifiableWorld world) {
        return new BuildSettings(BuildTrackStrategy.getDefault(world));
    }

    /**
     * Returns the build mode.
     *
     * @return the build mode
     */
    public BuildMode mode() {
        return mode;
    }

    /**
     * Sets the build mode.
     *
     * @param newMode the build mode
     */
    public void setMode(BuildMode newMode) {
        Objects.requireNonNull(newMode, "newMode");
        if (newMode != mode) {
            mode = newMode;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Returns the track types to build.
     *
     * @return the track strategy
     */
    public BuildTrackStrategy trackStrategy() {
        return trackStrategy;
    }

    /**
     * Sets the track types to build.
     *
     * @param newStrategy the track strategy
     */
    public void setTrackStrategy(BuildTrackStrategy newStrategy) {
        Objects.requireNonNull(newStrategy, "newStrategy");
        if (newStrategy != trackStrategy) {
            trackStrategy = newStrategy;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Returns the station type chosen for placement.
     *
     * @return the station track type id, or empty if none is chosen
     */
    public OptionalInt stationType() {
        return stationType;
    }

    /**
     * Chooses the station type for placement, or none.
     *
     * @param newStationType the station track type id, or empty for none
     */
    public void setStationType(OptionalInt newStationType) {
        Objects.requireNonNull(newStationType, "newStationType");
        if (!newStationType.equals(stationType)) {
            stationType = newStationType;
            listeners.fire(Runnable::run);
        }
    }

    /**
     * Subscribes a listener that is called whenever a setting changes.
     *
     * @param listener the listener
     * @param executor the executor on which the listener is called
     * @return the subscription
     */
    public Subscription subscribe(Runnable listener, Executor executor) {
        return listeners.subscribe(listener, executor);
    }
}

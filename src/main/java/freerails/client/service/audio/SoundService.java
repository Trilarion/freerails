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

package freerails.client.service.audio;

/**
 * Plays the sounds of the game. {@link ClipSoundService} plays them with {@code javax.sound};
 * {@link #SILENT} plays nothing.
 */
public interface SoundService extends AutoCloseable {

    /** A sound service that plays nothing, for tests and computers without sound. */
    SoundService SILENT = new SoundService() {
        @Override
        public void play(Sound sound, int loops) {
        }

        @Override
        public void setEnabled(boolean enabled) {
        }
    };

    /**
     * Plays a sound, unless sounds are turned off.
     *
     * @param sound the sound
     * @param loops how often the sound is repeated after it was played once
     */
    void play(Sound sound, int loops);

    /**
     * Turns the sounds on or off.
     *
     * @param enabled {@code true} to play sounds
     */
    void setEnabled(boolean enabled);

    /**
     * Stops the sounds that play and releases their lines; sounds played later are not played.
     * The default does nothing.
     */
    @Override
    default void close() {
    }
}

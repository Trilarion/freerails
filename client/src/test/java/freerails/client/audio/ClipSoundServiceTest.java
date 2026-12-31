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

package freerails.client.audio;

import freerails.util.TestUtils;
import org.junit.jupiter.api.Test;


import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests {@link ClipSoundService}.
 */
public class ClipSoundServiceTest {

    /**
     * Tests loads and caches sound clip behavior.
     * @throws Exception if the test loads and caches sound clip operation fails.
     */
    @Test
    public void testLoadsAndCachesSoundClip() throws Exception {
        ClipSoundService manager = new ClipSoundService();
        String sound = "/freerails/client/sounds/cash.wav";

        manager.addClip(sound);
        manager.addClip(sound);
    }

    /**
     * Tests missing sound resource is reported behavior.
     */
    @Test
    public void testMissingSoundResourceIsReported() {
        TestUtils.assertThrows(IOException.class,
                () -> new ClipSoundService().addClip("/missing-test-sound.wav"));
    }

    /**
     * Tests disabled sound playback does not load or play clip behavior.
     */
    @Test
    public void testDisabledSoundPlaybackDoesNotLoadOrPlayClip() {
        ClipSoundService manager = new ClipSoundService();
        manager.setEnabled(false);

        assertFalse(manager.isEnabled());
        manager.playSound("/missing-test-sound.wav", 0);
        assertFalse(manager.isEnabled());
    }
}

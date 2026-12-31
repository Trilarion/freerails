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
import org.junit.jupiter.api.Test;


import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests how {@link GameOptions} start with the user's settings and keep changes in them.
 */
public class GameOptionsTest {

    /** Tests that the options start with the settings and that a change replaces only its own setting. */
    @Test
    public void testKeptInSettings() {
        ClientSettings initial = ClientSettings.defaults().withPlaySounds(true).withFullScreen(false)
                .withMapStyle(MapStyle.VINTAGE);
        AtomicReference<ClientSettings> settings = new AtomicReference<>(initial);

        GameOptions options = GameOptions.keptIn(settings);
        assertTrue(options.playSoundsProperty().get());
        assertFalse(options.fullScreenProperty().get());
        assertEquals(MapStyle.VINTAGE, options.mapStyleProperty().get());
        assertEquals(initial, settings.get());

        options.fullScreenProperty().set(true);
        assertEquals(initial.withFullScreen(true), settings.get());

        options.playSoundsProperty().set(false);
        assertEquals(initial.withFullScreen(true).withPlaySounds(false), settings.get());

        options.mapStyleProperty().set(MapStyle.NATURAL);
        assertEquals(initial.withFullScreen(true).withPlaySounds(false).withMapStyle(MapStyle.NATURAL), settings.get());

        options.languageProperty().set(Language.GERMAN);
        assertEquals(Language.GERMAN, settings.get().language());
    }
}

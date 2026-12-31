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

package freerails.client.i18n;

import freerails.client.format.GameDateFormatter;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the choice of the language and the texts with values.
 */
public class MessagesTest {

    private final Locale system = Locale.getDefault();

    /** Restores the language of the other tests. */
    @AfterEach
    protected void tearDown() {
        Locale.setDefault(system);
        Messages.use(Locale.ENGLISH);
    }

    /** English is used if it is chosen, also on a system with another language that has a translation. */
    @Test
    public void testEnglishOnAGermanSystem() {
        Locale.setDefault(Locale.GERMANY);
        Messages.use(Locale.US);
        assertEquals("Connect", Messages.text("launcher.connect"));
        assertEquals(Locale.US, Messages.locale());
    }

    /** The translation is used for every region of its language. */
    @Test
    public void testGerman() {
        Messages.use(Locale.of("de", "AT"));
        assertEquals("Verbinden", Messages.text("launcher.connect"));
        assertEquals("Zug 3 (dringend)", Messages.text("station.train.urgent", 3));
        assertEquals("Post", ScenarioNames.cargo("Mail"));
    }

    /** A language without a translation gives English texts, not those of the system's language. */
    @Test
    public void testLanguageWithoutTranslation() {
        Locale.setDefault(Locale.GERMANY);
        Messages.use(Locale.FRANCE);
        assertEquals("Connect", Messages.text("launcher.connect"));
        assertEquals(Locale.ENGLISH, Messages.locale());
    }

    /** Numbers name things, so they have no digit grouping; the number of a noun is respected. */
    @Test
    public void testNumbers() {
        assertEquals("Train 1234", Messages.text("station.train.name", 1234));
        assertEquals("Demands Mail (1 tile needed)", Messages.text("terrain.demands", "Mail", 1));
        assertEquals("Demands Mail (2 tiles needed)", Messages.text("terrain.demands", "Mail", 2));
        assertEquals("This stops your server and disconnects another user.",
                Messages.text("launcher.disconnect.others", 1));
        assertEquals("This stops your server and disconnects 3 other users.",
                Messages.text("launcher.disconnect.others", 3));
    }

    /** Braces and apostrophes in a value, such as a name, are shown as they are. */
    @Test
    public void testValuesAreNotPatterns() {
        assertEquals("Waiting for O'Neil {1} to start the game.",
                Messages.text("launcher.lobby.waiting", "O'Neil {1}"));
    }

    /** An unknown key is shown instead of a text. */
    @Test
    public void testUnknownKey() {
        assertEquals("no.such.key", Messages.text("no.such.key"));
    }

    /** The game date uses the language of the texts. */
    @Test
    public void testDate() {
        Clock clock = new Clock(1840, 360, new Time(0));
        assertEquals("Jan 1840", GameDateFormatter.format(clock, new Time(0)));
        Time march = new Time(70);
        assertEquals("Mar 1840", GameDateFormatter.format(clock, march));
        Messages.use(Locale.GERMANY);
        assertEquals("M\u00e4r 1840", GameDateFormatter.format(clock, march));
    }

    /** Names that the texts do not have are shown as the scenario has them. */
    @Test
    public void testUnknownScenarioNames() {
        assertEquals("Coal", ScenarioNames.cargo("Coal"));
        assertEquals("Food Proc. Plant", ScenarioNames.terrain("Food_Proc._Plant"));
        assertEquals("Coal Mine", ScenarioNames.terrain("Coal_Mine."));
        assertEquals("", ScenarioNames.station(""));
    }
}

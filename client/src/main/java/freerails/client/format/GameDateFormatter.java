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

package freerails.client.format;

import freerails.client.i18n.Messages;
import freerails.model.simulation.Clock;
import freerails.model.simulation.Time;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Formats game dates for display, as an abbreviated month and the year, for example
 * {@code "Jan 1840"}, in the language of the texts.
 */
public final class GameDateFormatter {

    /** The month stands without a day, which some languages write differently. */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("LLL uuuu");

    private GameDateFormatter() {
    }

    /**
     * Formats the current date of a clock.
     *
     * @param clock the clock
     * @return the current month and year, for example {@code "Jan 1840"}
     */
    public static String format(Clock clock) {
        return format(clock, clock.getCurrentTime());
    }

    /**
     * Formats a game time as the month and year it falls in.
     *
     * @param clock the clock that converts the time to a date
     * @param time the game time
     * @return the month and year, for example {@code "Jan 1840"}
     */
    public static String format(Clock clock, Time time) {
        Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(time, "time");
        return YearMonth.of(clock.getYear(time), clock.getMonth(time) + 1)
                .format(DATE_FORMATTER.withLocale(Messages.locale()));
    }
}

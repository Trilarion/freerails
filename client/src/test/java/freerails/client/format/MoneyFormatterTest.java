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

import freerails.model.economy.Money;
import freerails.model.economy.SharePrice;
import org.junit.jupiter.api.Test;


import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests money formatter behavior.
 */
public class MoneyFormatterTest {

    /**
     * Tests formats usd with locale specific grouping behavior.
     */
    @Test
    public void testFormatsUsdWithLocaleSpecificGrouping() {
        assertEquals("$1,234", MoneyFormatter.format(new Money(1_234), Locale.US));

        String german = MoneyFormatter.format(new Money(1_234), Locale.GERMANY);
        assertTrue(german.contains("1.234"), german);
        assertTrue(german.contains("$"), german);
        assertFalse(german.contains(","), german);
    }

    /**
     * Tests formats negative and long amounts behavior.
     */
    @Test
    public void testFormatsNegativeAndLongAmounts() {
        assertEquals("-$1,234", MoneyFormatter.format(new Money(-1_234), Locale.US));
        assertEquals("$9,223,372,036,854,775,807",
                MoneyFormatter.format(new Money(Long.MAX_VALUE), Locale.US));
    }

    /**
     * Tests that share prices show their cents.
     */
    @Test
    public void testFormatsSharePricesWithCents() {
        assertEquals("$0.05", MoneyFormatter.format(new SharePrice(5), Locale.US));
        assertEquals("$1,234.50", MoneyFormatter.format(new SharePrice(123_450), Locale.US));

        String german = MoneyFormatter.format(new SharePrice(123_450), Locale.GERMANY);
        assertTrue(german.contains("1.234,50"), german);
    }
}

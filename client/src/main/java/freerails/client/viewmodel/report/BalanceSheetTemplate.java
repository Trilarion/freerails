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

package freerails.client.viewmodel.report;

import freerails.model.finance.Statistics;
import freerails.model.finance.reporting.BalanceSheet;
import freerails.util.text.Templates;
import freerails.client.format.MoneyFormatter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fills the balance-sheet HTML template with a {@link BalanceSheet}.
 */
public final class BalanceSheetTemplate {

    private static final String TEMPLATE = "balance_sheet.htm";

    private BalanceSheetTemplate() {
    }

    /**
     * Renders a balance sheet as HTML.
     *
     * @param balanceSheet the balance sheet
     * @return the filled template
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    public static String html(BalanceSheet balanceSheet) {
        return Templates.fillResource(BalanceSheetTemplate.class, TEMPLATE, values(balanceSheet));
    }

    /**
     * Returns the template values of a balance sheet.
     *
     * @param balanceSheet the balance sheet
     * @return the values by token name
     */
    static Map<String, String> values(BalanceSheet balanceSheet) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("year", Integer.toString(balanceSheet.year()));
        putFigures(values, "total.", balanceSheet.total());
        putFigures(values, "ytd.", balanceSheet.yearToDate());
        return values;
    }

    /**
     * Adds the figures of one period.
     *
     * @param values the values to add to
     * @param prefix the token prefix of the period
     * @param statistics the figures of the period
     */
    private static void putFigures(Map<String, String> values, String prefix, Statistics statistics) {
        values.put(prefix + "operatingFunds", MoneyFormatter.format(statistics.getOperatingFunds()));
        values.put(prefix + "track", MoneyFormatter.format(statistics.getTrack()));
        values.put(prefix + "stations", MoneyFormatter.format(statistics.getStations()));
        values.put(prefix + "rollingStock", MoneyFormatter.format(statistics.getRollingStock()));
        values.put(prefix + "industries", MoneyFormatter.format(statistics.getIndustries()));
        values.put(prefix + "treasuryStock", MoneyFormatter.format(statistics.getTreasuryStock()));
        values.put(prefix + "otherRrStock", MoneyFormatter.format(statistics.getOtherRrStock()));
        values.put(prefix + "loans", MoneyFormatter.format(statistics.getLoans()));
        values.put(prefix + "equity", MoneyFormatter.format(statistics.getEquity()));
        values.put(prefix + "profit", MoneyFormatter.format(statistics.getProfit()));
    }
}

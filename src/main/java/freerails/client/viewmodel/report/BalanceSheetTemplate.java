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
        values.put(prefix + "operatingFunds", statistics.getOperatingFunds().toString());
        values.put(prefix + "track", statistics.getTrack().toString());
        values.put(prefix + "stations", statistics.getStations().toString());
        values.put(prefix + "rollingStock", statistics.getRollingStock().toString());
        values.put(prefix + "industries", statistics.getIndustries().toString());
        values.put(prefix + "treasuryStock", statistics.getTreasuryStock().toString());
        values.put(prefix + "otherRrStock", statistics.getOtherRrStock().toString());
        values.put(prefix + "loans", statistics.getLoans().toString());
        values.put(prefix + "equity", statistics.getEquity().toString());
        values.put(prefix + "profit", statistics.getProfit().toString());
    }
}

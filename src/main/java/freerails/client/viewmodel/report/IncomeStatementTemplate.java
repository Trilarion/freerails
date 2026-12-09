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

import freerails.model.finance.reporting.IncomeStatement;
import freerails.util.text.Templates;
import freerails.client.format.MoneyFormatter;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fills the income-statement HTML template with an {@link IncomeStatement}.
 */
public final class IncomeStatementTemplate {

    private static final String TEMPLATE = "income_statement.htm";

    private IncomeStatementTemplate() {
    }

    /**
     * Renders an income statement as HTML.
     *
     * @param incomeStatement the income statement
     * @return the filled template
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    public static String html(IncomeStatement incomeStatement) {
        return Templates.fillResource(IncomeStatementTemplate.class, TEMPLATE, values(incomeStatement));
    }

    /**
     * Returns the template values of an income statement.
     *
     * @param incomeStatement the income statement
     * @return the values by token name
     */
    static Map<String, String> values(IncomeStatement incomeStatement) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("year", Integer.toString(incomeStatement.year()));
        putFigures(values, "Ytd", incomeStatement.yearToDate());
        putFigures(values, "Total", incomeStatement.total());
        return values;
    }

    /**
     * Adds the figures of one period.
     *
     * @param values the values to add to
     * @param suffix the token suffix of the period
     * @param figures the figures of the period
     */
    private static void putFigures(Map<String, String> values, String suffix, IncomeStatement.Figures figures) {
        values.put("mail" + suffix, MoneyFormatter.format(figures.mail()));
        values.put("passengers" + suffix, MoneyFormatter.format(figures.passengers()));
        values.put("fastFreight" + suffix, MoneyFormatter.format(figures.fastFreight()));
        values.put("slowFreight" + suffix, MoneyFormatter.format(figures.slowFreight()));
        values.put("bulkFreight" + suffix, MoneyFormatter.format(figures.bulkFreight()));
        values.put("interest" + suffix, MoneyFormatter.format(figures.interest()));
        values.put("trainMaintenance" + suffix, MoneyFormatter.format(figures.trainMaintenance()));
        values.put("trackMaintenance" + suffix, MoneyFormatter.format(figures.trackMaintenance()));
        values.put("stationMaintenance" + suffix, MoneyFormatter.format(figures.stationMaintenance()));
        values.put("profit" + suffix, MoneyFormatter.format(figures.profit()));
    }
}

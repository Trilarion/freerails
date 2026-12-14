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

import freerails.client.format.MoneyFormatter;
import freerails.client.viewmodel.report.ReportContent.Line;
import freerails.client.viewmodel.report.ReportContent.Statement;
import freerails.model.economy.Money;
import freerails.model.finance.Statistics;
import freerails.model.finance.reporting.BalanceSheet;
import freerails.model.finance.reporting.IncomeStatement;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Lays out the {@link BalanceSheet} and the {@link IncomeStatement} as statements for display.
 */
final class Statements {

    private static final String TOTAL = "Total";
    private static final String THIS_YEAR = "This year";

    private Statements() {
    }

    /**
     * Lays out a balance sheet.
     *
     * @param sheet the balance sheet
     * @return the statement
     */
    static Statement of(BalanceSheet sheet) {
        Builder<Statistics> lines = new Builder<>(sheet.total(), sheet.yearToDate());
        lines.heading("Assets");
        lines.figure("Operating funds", Statistics::getOperatingFunds);
        lines.figure("Track", Statistics::getTrack);
        lines.figure("Stations", Statistics::getStations);
        lines.figure("Rolling stock", Statistics::getRollingStock);
        lines.figure("Industries", Statistics::getIndustries);
        lines.figure("Treasury stock", Statistics::getTreasuryStock);
        lines.figure("Other railroads' stock", Statistics::getOtherRrStock);
        lines.heading("Liabilities");
        lines.figure("Outstanding loans", Statistics::getLoans);
        lines.figure("Stockholders' equity", Statistics::getEquity);
        lines.result("Profit", Statistics::getProfit);
        return new Statement("Balance Sheet " + sheet.year(), TOTAL, THIS_YEAR, lines.lines());
    }

    /**
     * Lays out an income statement.
     *
     * @param statement the income statement
     * @return the statement
     */
    static Statement of(IncomeStatement statement) {
        Builder<IncomeStatement.Figures> lines = new Builder<>(statement.yearToDate(), statement.total());
        lines.heading("Revenues");
        lines.figure("Mail", IncomeStatement.Figures::mail);
        lines.figure("Passengers", IncomeStatement.Figures::passengers);
        lines.figure("Fast freight", IncomeStatement.Figures::fastFreight);
        lines.figure("Slow freight", IncomeStatement.Figures::slowFreight);
        lines.figure("Bulk freight", IncomeStatement.Figures::bulkFreight);
        // The game has no other sources of income yet.
        lines.figure("Other income", figures -> Money.ZERO);
        lines.heading("Expenses");
        lines.figure("Interest and fees", IncomeStatement.Figures::interest);
        lines.figure("Train maintenance", IncomeStatement.Figures::trainMaintenance);
        lines.figure("Track maintenance", IncomeStatement.Figures::trackMaintenance);
        lines.figure("Station maintenance", IncomeStatement.Figures::stationMaintenance);
        lines.result("Profit", IncomeStatement.Figures::profit);
        return new Statement("Income Statement " + statement.year(), THIS_YEAR, TOTAL, lines.lines());
    }

    /**
     * Collects the lines of a statement.
     *
     * @param <T> the figures of a period
     */
    private static final class Builder<T> {

        private final T first;
        private final T second;
        private final List<Line> lines = new ArrayList<>();

        Builder(T first, T second) {
            this.first = first;
            this.second = second;
        }

        void heading(String label) {
            lines.add(new Line(label, "", "", true));
        }

        void figure(String label, Function<T, Money> figure) {
            add(label, figure, false);
        }

        void result(String label, Function<T, Money> figure) {
            add(label, figure, true);
        }

        private void add(String label, Function<T, Money> figure, boolean emphasized) {
            lines.add(new Line(label, MoneyFormatter.format(figure.apply(first)),
                    MoneyFormatter.format(figure.apply(second)), emphasized));
        }

        List<Line> lines() {
            return List.copyOf(lines);
        }
    }
}

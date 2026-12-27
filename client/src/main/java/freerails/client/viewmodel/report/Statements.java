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
import freerails.client.i18n.Messages;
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
        lines.heading(Messages.text("statement.assets"));
        lines.figure(Messages.text("statement.operating_funds"), Statistics::getOperatingFunds);
        lines.figure(Messages.text("statement.track"), Statistics::getTrack);
        lines.figure(Messages.text("statement.stations"), Statistics::getStations);
        lines.figure(Messages.text("statement.rolling_stock"), Statistics::getRollingStock);
        lines.figure(Messages.text("statement.industries"), Statistics::getIndustries);
        lines.figure(Messages.text("statement.treasury_stock"), Statistics::getTreasuryStock);
        lines.figure(Messages.text("statement.other_stock"), Statistics::getOtherRrStock);
        lines.heading(Messages.text("statement.liabilities"));
        lines.figure(Messages.text("statement.loans"), Statistics::getLoans);
        lines.figure(Messages.text("statement.equity"), Statistics::getEquity);
        lines.result(Messages.text("statement.profit"), Statistics::getProfit);
        return new Statement(Messages.text("statement.balance_sheet", sheet.year()), Messages.text("statement.total"),
                Messages.text("statement.this_year"), lines.lines());
    }

    /**
     * Lays out an income statement.
     *
     * @param statement the income statement
     * @return the statement
     */
    static Statement of(IncomeStatement statement) {
        Builder<IncomeStatement.Figures> lines = new Builder<>(statement.yearToDate(), statement.total());
        lines.heading(Messages.text("statement.revenues"));
        lines.figure(Messages.text("statement.mail"), IncomeStatement.Figures::mail);
        lines.figure(Messages.text("statement.passengers"), IncomeStatement.Figures::passengers);
        lines.figure(Messages.text("statement.fast_freight"), IncomeStatement.Figures::fastFreight);
        lines.figure(Messages.text("statement.slow_freight"), IncomeStatement.Figures::slowFreight);
        lines.figure(Messages.text("statement.bulk_freight"), IncomeStatement.Figures::bulkFreight);
        lines.figure(Messages.text("statement.share_gains"), IncomeStatement.Figures::shareGains);
        lines.heading(Messages.text("statement.expenses"));
        lines.figure(Messages.text("statement.interest"), IncomeStatement.Figures::interest);
        lines.figure(Messages.text("statement.train_maintenance"), IncomeStatement.Figures::trainMaintenance);
        lines.figure(Messages.text("statement.track_maintenance"), IncomeStatement.Figures::trackMaintenance);
        lines.figure(Messages.text("statement.station_maintenance"), IncomeStatement.Figures::stationMaintenance);
        lines.result(Messages.text("statement.profit"), IncomeStatement.Figures::profit);
        return new Statement(Messages.text("statement.income_statement", statement.year()),
                Messages.text("statement.this_year"), Messages.text("statement.total"), lines.lines());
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

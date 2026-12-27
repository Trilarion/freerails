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

import freerails.client.i18n.Messages;

/** The reports of the reports tab. */
public enum Report {
    /** The balance sheet. */
    BALANCE_SHEET("report.balance_sheet"),
    /** The income statement. */
    INCOME_STATEMENT("report.income_statement"),
    /** The railroads ranked by net worth. */
    LEADERBOARD("report.leaderboard"),
    /** The yearly net worth of the railroads. */
    NET_WORTH("report.net_worth_graph");

    private final String titleKey;

    /**
     * Creates a report.
     *
     * @param titleKey the key of the title
     */
    Report(String titleKey) {
        this.titleKey = titleKey;
    }

    /**
     * Returns the title.
     *
     * @return the text
     */
    public String title() {
        return Messages.text(titleKey);
    }
}

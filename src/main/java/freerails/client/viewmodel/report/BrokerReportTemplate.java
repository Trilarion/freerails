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

import freerails.model.finance.reporting.BrokerReport;
import freerails.model.player.Player;
import freerails.model.world.UnmodifiableWorld;
import freerails.util.text.Templates;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Map;

/**
 * Fills the broker HTML template with the railroads' {@link BrokerReport}s.
 */
public final class BrokerReportTemplate {

    private static final String TEMPLATE = "Broker_Screen.html";

    private BrokerReportTemplate() {
    }

    /**
     * Renders the broker reports of all railroads as one HTML document.
     *
     * @param world the game world
     * @return the broker reports, one after the other
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    public static String html(UnmodifiableWorld world) {
        StringBuilder html = new StringBuilder("<html>");
        for (Player player : world.getPlayers()) {
            html.append(html(world, player));
        }
        return html.append("</html>").toString();
    }

    /**
     * Renders the broker report of one railroad.
     *
     * @param world the game world
     * @param player the player whose railroad is shown
     * @return the filled template
     * @throws IllegalStateException if the template cannot be read or a token has no value
     */
    static String html(UnmodifiableWorld world, Player player) {
        return Templates.fillResource(BrokerReportTemplate.class, TEMPLATE, values(world, player));
    }

    /**
     * Returns the template values of a railroad's broker report.
     *
     * @param world the game world
     * @param player the player whose railroad is shown
     * @return the values by token name
     */
    static Map<String, String> values(UnmodifiableWorld world, Player player) {
        DecimalFormat count = new DecimalFormat("#,###");
        BrokerReport report = BrokerReport.create(world, player);
        int playerIndex = world.getPlayerIndex(player.getId());

        StringBuilder otherRRsStakes = new StringBuilder();
        List<Integer> stockInThisRRs = report.stockHeldInThisRailroad();
        for (int i = 0; i < stockInThisRRs.size(); i++) {
            if (i != playerIndex && stockInThisRRs.get(i) > 0) {
                otherRRsStakes.append("<tr> ");
                otherRRsStakes.append("<td> </td>");
                otherRRsStakes.append("<td> </td>");
                otherRRsStakes.append("<td>").append(world.getPlayer(i).getName()).append("</td>");
                otherRRsStakes.append("<td>").append(count.format(stockInThisRRs.get(i))).append("</td>");
                otherRRsStakes.append("</tr>");
            }
        }

        return Map.of(
                "playername", player.getName(),
                "netWorth", report.netWorth().toString(),
                "pricePerShare", report.pricePerShare().toString(),
                "cash", report.cash().toString(),
                "publicShares", count.format(report.publicShares()),
                "loansTotal", report.loansTotal().toString(),
                "treasuryStock", count.format(report.treasuryStock()),
                "othersRRsStockRows", otherRRsStakes.toString());
    }
}

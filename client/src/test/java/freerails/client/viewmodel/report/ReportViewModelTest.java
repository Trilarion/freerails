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

import freerails.client.format.RailroadLabel;
import freerails.client.format.MoneyFormatter;
import freerails.client.viewmodel.TestGame;
import freerails.client.viewmodel.report.ReportContent.Line;
import freerails.client.viewmodel.report.ReportContent.NetWorth;
import freerails.client.viewmodel.report.ReportContent.Ranking;
import freerails.client.viewmodel.report.ReportContent.Statement;
import freerails.model.finance.reporting.BalanceSheet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link ReportViewModel}.
 */
public class ReportViewModelTest {

    private TestGame game;
    private ReportViewModel reports;

    /**
     * Builds the game.
     *
     * @throws Exception if the set up fails
     */
    @BeforeEach
    protected void setUp() throws Exception {
        game = new TestGame();
        reports = new ReportViewModel(game.queries, TestGame.UI, game.errors::add);
    }

    /** Tests that reports are only read while they are shown. */
    @Test
    public void testReadsOnlyWhileShown() {
        reports.refresh();
        reports.selectedProperty().set(Report.LEADERBOARD);
        assertNull(reports.contentProperty().get());

        reports.setShown(true);
        ReportContent leaderboard = reports.contentProperty().get();
        assertTrue(leaderboard instanceof Ranking);

        reports.setShown(false);
        reports.selectedProperty().set(Report.BALANCE_SHEET);
        assertSame(leaderboard, reports.contentProperty().get());
    }

    /** Tests the figures of the balance sheet. */
    @Test
    public void testBalanceSheet() {
        reports.setShown(true);

        Statement statement = (Statement) reports.contentProperty().get();
        BalanceSheet sheet = BalanceSheet.of(game.world, game.player);
        assertEquals("Balance Sheet " + sheet.year(), statement.title());
        assertTrue(statement.lines().contains(new Line("Track", MoneyFormatter.format(sheet.total().getTrack()),
                MoneyFormatter.format(sheet.yearToDate().getTrack()), false)));
        assertEquals("Profit", statement.lines().getLast().label());
    }

    /** Tests that selecting a report reads it. */
    @Test
    public void testSelectsReports() {
        reports.setShown(true);

        reports.selectedProperty().set(Report.INCOME_STATEMENT);
        assertEquals("Income Statement " + game.world.getClock().getCurrentYear(),
                ((Statement) reports.contentProperty().get()).title());

        reports.selectedProperty().set(Report.LEADERBOARD);
        Ranking ranking = (Ranking) reports.contentProperty().get();
        assertEquals(game.world.getPlayers().size(), ranking.places().size());
        assertTrue(ranking.places().stream().anyMatch(place -> place.railroad().equals(
                RailroadLabel.of(game.world.getRailroadName(game.player), game.player.getName()))
                && place.stations().equals("3")));

        reports.selectedProperty().set(Report.NET_WORTH);
        assertEquals(game.world.getPlayers().size(),
                ((NetWorth) reports.contentProperty().get()).graph().series().size());
        assertTrue(game.errors.isEmpty(), game.errors.toString());
    }
}

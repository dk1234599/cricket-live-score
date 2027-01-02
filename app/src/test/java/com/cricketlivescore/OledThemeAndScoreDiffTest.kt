// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.api.CricketNewsClient
import com.cricketlivescore.data.model.BallEventType
import com.cricketlivescore.data.model.BattingRow
import com.cricketlivescore.data.model.BowlingRow
import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningCard
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchMomentKind
import com.cricketlivescore.data.model.MatchStaticInfo
import com.cricketlivescore.data.model.PlayerFormatStats
import com.cricketlivescore.data.model.PlayerProfile
import com.cricketlivescore.data.model.ScoreSnapshot
import com.cricketlivescore.data.model.SquadPlayerSkill
import com.cricketlivescore.data.model.YetToBatPlayer
import com.cricketlivescore.data.model.ballsToOversLabel
import com.cricketlivescore.data.model.buildMarqueeTickerText
import com.cricketlivescore.data.model.diffScoreSnapshots
import com.cricketlivescore.data.model.oversToBalls
import com.cricketlivescore.ui.components.computeYetToBatPlayers
import com.cricketlivescore.ui.components.resolveSquadPlayerSkill
import com.cricketlivescore.ui.theme.InMemoryCardThemePreferences
import com.cricketlivescore.ui.theme.OledCardTheme
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OledThemeAndScoreDiffTest {

    @Test
    fun oledCardTheme_containsExactRequestedPalettesAndCycles() {
        assertEquals(0xFF0B0D10.toInt(), OledCardTheme.OLED_BLACK_WHITE.background.toArgb())
        assertEquals(0xFFFFFFFF.toInt(), OledCardTheme.OLED_BLACK_WHITE.primaryText.toArgb())
        assertEquals(0xFF261A14.toInt(), OledCardTheme.ESPRESSO_YELLOW.background.toArgb())
        assertEquals(0xFFFDE047.toInt(), OledCardTheme.ESPRESSO_YELLOW.primaryText.toArgb())
        assertEquals(0xFF211610.toInt(), OledCardTheme.WARM_ESPRESSO.background.toArgb())
        assertEquals(0xFF0F1A16.toInt(), OledCardTheme.OBSIDIAN_EMERALD.background.toArgb())
        assertEquals(0xFF1B160E.toInt(), OledCardTheme.MIDNIGHT_AMBER.background.toArgb())

        val custom = OledCardTheme.custom(
            com.cricketlivescore.ui.theme.CardBackgroundOption.MIDNIGHT_NAVY,
            com.cricketlivescore.ui.theme.CardAccentTextOption.SOFT_YELLOW
        )
        val restored = OledCardTheme.fromId(custom.id)
        assertEquals(0xFF0F172A.toInt(), restored.background.toArgb())
        assertEquals(0xFFFDE047.toInt(), restored.accent.toArgb())

        val prefs = InMemoryCardThemePreferences()
        assertEquals(OledCardTheme.OBSIDIAN_EMERALD, prefs.loadTheme())
        prefs.saveTheme(OledCardTheme.WARM_ESPRESSO)
        assertEquals(OledCardTheme.WARM_ESPRESSO, prefs.loadTheme())
        assertEquals(OledCardTheme.MIDNIGHT_AMBER, OledCardTheme.WARM_ESPRESSO.next())
    }

    @Test
    fun marqueeTicker_combinesSeriesVenueWeatherOfficialsAndToss() {
        val match = CricketMatch(
            id = "m-1",
            name = "India vs Australia",
            format = MatchFormat.ODI,
            rawMatchType = "odi",
            status = "IND batting",
            venue = "MCG",
            date = "2027-01-02",
            dateTimeGmt = null,
            seriesName = "Border-Gavaskar ODI Series",
            teams = listOf("India", "Australia"),
            teamShortCodes = mapOf("India" to "IND", "Australia" to "AUS"),
            innings = emptyList(),
            lifecycle = MatchLifecycle.LIVE,
            category = MatchCategory.INTERNATIONAL,
            isWomen = false
        )
        val staticInfo = MatchStaticInfo(
            matchId = "m-1",
            seriesName = "Border-Gavaskar ODI Series",
            venue = "Melbourne Cricket Ground",
            weather = "Clear 24C",
            umpires = listOf("Aleem Dar", "Paul Reiffel"),
            matchReferee = "Javagal Srinath",
            tossSummary = "India opted to bat"
        )
        val line = buildMarqueeTickerText(match, staticInfo)
        assertTrue(line.contains("Border-Gavaskar ODI Series"))
        assertTrue(line.contains("Melbourne Cricket Ground"))
        assertTrue(line.contains("Clear 24C"))
        assertTrue(line.contains("Aleem Dar"))
        assertTrue(line.contains("Javagal Srinath"))
        assertTrue(line.contains("India opted to bat"))
    }

    @Test
    fun scoreDiffEngine_detectsFourSixWicketDotAndInningsChange() {
        assertEquals(290, oversToBalls(48.2))
        assertEquals("48.2", ballsToOversLabel(290))

        val base = ScoreSnapshot("m-1", 0, "UP Inning 1", "UP", 304, 7, 289, "48.1")
        assertNull(diffScoreSnapshots(null, base, 1L))
        assertNull(diffScoreSnapshots(base, base, 2L))

        val four = diffScoreSnapshots(base, base.copy(runs = 308, balls = 290, oversDisplay = "48.2"), 3L)
        assertNotNull(four)
        assertEquals(BallEventType.FOUR, four!!.eventType)
        assertTrue(four.commentaryBall.text.contains("FOUR!"))
        assertEquals(MatchMomentKind.BOUNDARY_FOUR, four.momentEvent?.kind)

        val six = diffScoreSnapshots(base, base.copy(runs = 310, balls = 290, oversDisplay = "48.2"), 4L)
        assertEquals(BallEventType.SIX, six!!.eventType)
        assertTrue(six.commentaryBall.text.contains("SIX!"))
        assertEquals(MatchMomentKind.BOUNDARY_SIX, six.momentEvent?.kind)

        val wicket = diffScoreSnapshots(base, base.copy(wickets = 8, balls = 290, oversDisplay = "48.2"), 5L)
        assertEquals(BallEventType.WICKET, wicket!!.eventType)
        assertTrue(wicket.commentaryBall.text.contains("WICKET!"))

        val dot = diffScoreSnapshots(base, base.copy(balls = 290, oversDisplay = "48.2"), 6L)
        assertEquals(BallEventType.DOT, dot!!.eventType)
        assertTrue(dot.commentaryBall.text.contains("DOT"))

        val innChange = diffScoreSnapshots(base, base.copy(inningIndex = 1, inningLabel = "MP Inning 1", teamCode = "MP", runs = 0, wickets = 0, balls = 0, oversDisplay = "0.0"), 7L)
        assertTrue(innChange!!.inningChanged)
    }

    @Test
    fun yetToBat_computesSkillsDeduplicatesAndEnrichesFromProfiles() {
        assertEquals(SquadPlayerSkill.WICKETKEEPER, resolveSquadPlayerSkill("Rishabh Pant"))
        assertEquals(SquadPlayerSkill.ALL_ROUNDER, resolveSquadPlayerSkill("Hardik Pandya"))
        assertEquals(SquadPlayerSkill.BOWLER, resolveSquadPlayerSkill("Jasprit Bumrah"))
        assertEquals(SquadPlayerSkill.BATTER, resolveSquadPlayerSkill("Shubman Gill"))

        val inning1 = InningCard(
            inning = "India Inning 1",
            batting = listOf(
                BattingRow("p1", "Rohit Sharma", "c Carey b Starc", 42, 30, 5, 2, 140.0)
            ),
            bowling = emptyList(),
            extras = null,
            totalRuns = 42,
            totalWickets = 1,
            totalOvers = 5.0,
            runRate = 8.4,
            yetToBat = listOf(
                YetToBatPlayer("p1", "Rohit Sharma"), // Should be deduplicated (already batted)
                YetToBatPlayer("p2", "Rishabh Pant"),
                YetToBatPlayer("p3", "Jasprit Bumrah")
            )
        )
        val inning2 = InningCard(
            inning = "Australia Inning 1",
            batting = listOf(BattingRow("a1", "Travis Head", "not out", 20, 12, 3, 0, 166.7)),
            bowling = listOf(BowlingRow("p4", "Hardik Pandya", 2.0, 0, 14, 1, 7.0)),
            extras = null,
            totalRuns = 20,
            totalWickets = 0,
            totalOvers = 2.0,
            runRate = 10.0
        )
        val profiles = mapOf(
            "p2" to PlayerProfile(
                id = "p2",
                name = "Rishabh Pant",
                country = "India",
                role = "WK-Batsman",
                battingStyle = "Left",
                bowlingStyle = "",
                dateOfBirth = "",
                placeOfBirth = "",
                formatStats = listOf(
                    PlayerFormatStats("ODI", matches = "31", runs = "871", average = "33.5", strikeRate = "106.2")
                )
            )
        )

        val ytb = computeYetToBatPlayers(inning1, listOf(inning1, inning2), profiles, "ODI")
        assertEquals(3, ytb.size)
        val pant = ytb.first { it.name == "Rishabh Pant" }
        assertEquals(SquadPlayerSkill.WICKETKEEPER, pant.skill)
        assertEquals("33.5", pant.average)
        assertEquals("106.2", pant.strikeRate)
        assertEquals(SquadPlayerSkill.BOWLER, ytb.first { it.name == "Jasprit Bumrah" }.skill)
        assertEquals(SquadPlayerSkill.ALL_ROUNDER, ytb.first { it.name == "Hardik Pandya" }.skill)
    }

    @Test
    fun newsClient_includesBbcSportRssSource() {
        assertTrue(CricketNewsClient.DEFAULT_SOURCES.any { it.label == "BBC Sport" && it.url.contains("bbci.co.uk") })
    }
}

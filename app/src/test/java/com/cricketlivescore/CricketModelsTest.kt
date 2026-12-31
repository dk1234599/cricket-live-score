package com.cricketlivescore

import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchCategoryFilter
import com.cricketlivescore.data.model.MatchDto
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.MatchesTab
import com.cricketlivescore.data.model.ScoreDto
import com.cricketlivescore.data.model.TeamInfoDto
import com.cricketlivescore.data.model.calculateRunRate
import com.cricketlivescore.data.model.classifyMatchCategory
import com.cricketlivescore.data.model.detectWomenMatch
import com.cricketlivescore.data.model.filterAndSortMatchesForTab
import com.cricketlivescore.data.model.formatDisplayDate
import com.cricketlivescore.data.model.formatOvers
import com.cricketlivescore.data.model.inferLifecycle
import com.cricketlivescore.data.model.isQuotaExceededMessage
import com.cricketlivescore.data.model.parseMatchTimestampMillis
import com.cricketlivescore.data.model.sortMatchesSmartly
import com.cricketlivescore.data.model.teamInitials
import com.cricketlivescore.data.model.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CricketModelsTest {

    @Test
    fun calculateRunRate_usesCricketBallNotation() {
        val rr = calculateRunRate(runs = 155, overs = 16.2)
        assertEquals(9.49, rr!!, 0.005)

        val exactOverRr = calculateRunRate(runs = 120, overs = 20.0)
        assertEquals(6.0, exactOverRr!!, 0.001)

        assertNull(calculateRunRate(runs = 0, overs = 0.0))
    }

    @Test
    fun formatOvers_formatsCleanly() {
        assertEquals("16.2", formatOvers(16.2))
        assertEquals("20", formatOvers(20.0))
        assertEquals("0", formatOvers(0.0))
        assertEquals("49.5", formatOvers(49.5))
    }

    @Test
    fun formatDisplayDate_convertsIsoDate() {
        assertEquals("31 Dec 2026", formatDisplayDate("2026-12-31"))
        assertEquals("5 Jan 2027", formatDisplayDate("2027-01-05"))
        assertEquals("Date TBD", formatDisplayDate(""))
    }

    @Test
    fun inningScore_formatsHyphenScoreAndOvers() {
        val inning = InningScore(runs = 167, wickets = 5, overs = 20.0, inning = "Adelaide Strikers Inning 1")
        assertEquals("167/5", inning.formattedScore)
        assertEquals("167-5", inning.formattedHyphenScore)
        assertEquals("20", inning.formattedOvers)
        assertEquals("167-5 (20)", inning.formattedScoreWithOvers)
        assertEquals("8.35", inning.formattedRunRate)
    }

    @Test
    fun matchFormat_mapsAllInternationalFormats() {
        assertEquals(MatchFormat.TEST, MatchFormat.fromApiType("test"))
        assertEquals(MatchFormat.ODI, MatchFormat.fromApiType("ODI"))
        assertEquals(MatchFormat.T20I, MatchFormat.fromApiType("t20"))
        assertEquals(MatchFormat.T20I, MatchFormat.fromApiType("t20i"))
        assertEquals(MatchFormat.OTHER, MatchFormat.fromApiType("firstclass"))
    }

    @Test
    fun classifyMatchCategory_andDetectWomen_heuristicsWorkAccurately() {
        // International Men's
        assertEquals(
            MatchCategory.INTERNATIONAL,
            classifyMatchCategory("India vs Australia, 4th Test", "Border-Gavaskar Trophy", "test", listOf("India", "Australia"))
        )
        assertFalse(
            detectWomenMatch("India vs Australia, 4th Test", "", "test", listOf("India", "Australia"))
        )

        // International Women's
        assertEquals(
            MatchCategory.INTERNATIONAL,
            classifyMatchCategory("India Women vs Australia Women, 1st ODI", "", "odi", listOf("India Women", "Australia Women"))
        )
        assertTrue(
            detectWomenMatch("India Women vs Australia Women, 1st ODI", "", "odi", listOf("India Women", "Australia Women"))
        )

        // League (BBL)
        assertEquals(
            MatchCategory.LEAGUE,
            classifyMatchCategory("Adelaide Strikers vs Melbourne Stars, 17th Match", "Big Bash League", "t20", listOf("Adelaide Strikers", "Melbourne Stars"))
        )

        // Women's League (WBBL)
        assertEquals(
            MatchCategory.LEAGUE,
            classifyMatchCategory("Sydney Sixers Women vs Perth Scorchers Women", "WBBL", "t20", listOf("Sydney Sixers Women", "Perth Scorchers Women"))
        )
        assertTrue(
            detectWomenMatch("Sydney Sixers Women vs Perth Scorchers Women", "WBBL", "t20", listOf("Sydney Sixers Women", "Perth Scorchers Women"))
        )

        // Domestic
        assertEquals(
            MatchCategory.DOMESTIC,
            classifyMatchCategory("Mumbai vs Karnataka, Elite Group A", "Ranji Trophy", "test", listOf("Mumbai", "Karnataka"))
        )
    }

    @Test
    fun shortCodeForTeam_prefersTeamInfoAndFallsBackToKnownCodes() {
        val match = MatchDto(
            id = "bbl-1",
            name = "Adelaide Strikers vs Melbourne Stars, 17th Match",
            matchType = "t20",
            teams = listOf("Adelaide Strikers", "Melbourne Stars"),
            teamInfo = listOf(
                TeamInfoDto(name = "Adelaide Strikers", shortname = "STR"),
                TeamInfoDto(name = "Melbourne Stars", shortname = null)
            )
        ).toDomain()

        assertEquals("STR", match.shortCodeForTeam("Adelaide Strikers"))
        assertEquals("MLS", match.shortCodeForTeam("Melbourne Stars"))
        assertEquals("IND", teamInitials("India"))
        assertEquals("ADS", teamInitials("Adelaide Strikers"))
        assertEquals("SA", teamInitials("South Africa"))
    }

    @Test
    fun filterAndSortMatchesForTab_filtersStaleLiveAndSortsCorrectly() {
        val now = parseMatchTimestampMillis("2026-12-31T17:00:00", "2026-12-31")

        val activeLive = MatchDto(
            id = "live-active",
            name = "India vs Australia, 2nd T20I",
            matchType = "t20",
            status = "India need 20 runs in 12 balls",
            date = "2026-12-31",
            dateTimeGMT = "2026-12-31T14:00:00",
            teams = listOf("India", "Australia"),
            score = listOf(ScoreDto(155, 4, 16.2, "India Inning 1")),
            matchStarted = true,
            matchEnded = false
        ).toDomain()

        val staleLive = MatchDto(
            id = "live-stale",
            name = "Old County Match",
            matchType = "odi",
            status = "Match in progress",
            date = "2026-12-10",
            dateTimeGMT = "2026-12-10T09:00:00",
            teams = listOf("Surrey", "Yorkshire"),
            score = listOf(ScoreDto(210, 5, 40.0, "Surrey Inning 1")),
            matchStarted = true,
            matchEnded = false
        ).toDomain()

        val recentNewer = MatchDto(
            id = "recent-newer",
            name = "England vs Pakistan, 3rd ODI",
            matchType = "odi",
            status = "England won by 4 wickets",
            date = "2026-12-30",
            dateTimeGMT = "2026-12-30T10:00:00",
            teams = listOf("England", "Pakistan"),
            matchStarted = true,
            matchEnded = true
        ).toDomain()

        val recentOlder = MatchDto(
            id = "recent-older",
            name = "Adelaide Strikers vs Melbourne Stars",
            matchType = "t20",
            status = "Stars won by 10 runs",
            date = "2026-12-25",
            dateTimeGMT = "2026-12-25T08:00:00",
            teams = listOf("Adelaide Strikers", "Melbourne Stars"),
            matchStarted = true,
            matchEnded = true
        ).toDomain()

        val upcomingSoon = MatchDto(
            id = "upcoming-soon",
            name = "New Zealand vs Sri Lanka, 1st T20I",
            matchType = "t20",
            status = "Match starts at 06:00 GMT",
            date = "2027-01-01",
            dateTimeGMT = "2027-01-01T06:00:00",
            teams = listOf("New Zealand", "Sri Lanka"),
            matchStarted = false,
            matchEnded = false
        ).toDomain()

        val upcomingLater = MatchDto(
            id = "upcoming-later",
            name = "South Africa Women vs West Indies Women",
            matchType = "t20",
            status = "Match not started",
            date = "2027-01-03",
            dateTimeGMT = "2027-01-03T12:00:00",
            teams = listOf("South Africa Women", "West Indies Women"),
            matchStarted = false,
            matchEnded = false
        ).toDomain()

        val all = listOf(recentOlder, upcomingLater, staleLive, recentNewer, activeLive, upcomingSoon)

        // Smart sort puts active live first
        assertEquals("live-active", sortMatchesSmartly(all, now).first().id)

        // Live tab excludes staleLive
        val liveItems = filterAndSortMatchesForTab(all, MatchesTab.LIVE, MatchCategoryFilter.ALL, now)
        assertEquals(listOf("live-active"), liveItems.map { it.id })

        // Recent tab is most recent first (and catches stale matches too)
        val recentItems = filterAndSortMatchesForTab(all, MatchesTab.RECENT, MatchCategoryFilter.ALL, now)
        assertEquals(listOf("recent-newer", "recent-older", "live-stale"), recentItems.map { it.id })

        // Recent tab League filter
        val recentLeagues = filterAndSortMatchesForTab(all, MatchesTab.RECENT, MatchCategoryFilter.LEAGUES, now)
        assertEquals(listOf("recent-older"), recentLeagues.map { it.id })

        // Scheduled tab is soonest first + Women filter
        val scheduledAll = filterAndSortMatchesForTab(all, MatchesTab.SCHEDULED, MatchCategoryFilter.ALL, now)
        assertEquals(listOf("upcoming-soon", "upcoming-later"), scheduledAll.map { it.id })

        val scheduledWomen = filterAndSortMatchesForTab(all, MatchesTab.SCHEDULED, MatchCategoryFilter.WOMEN, now)
        assertEquals(listOf("upcoming-later"), scheduledWomen.map { it.id })
    }

    @Test
    fun inningsForTeam_groupsMultiInningsTestMatches() {
        val match = MatchDto(
            id = "test-1",
            name = "India vs Australia, 4th Test",
            matchType = "test",
            status = "Day 4: Australia need 120 runs",
            venue = "MCG, Melbourne",
            date = "2026-12-31",
            teams = listOf("India", "Australia"),
            score = listOf(
                ScoreDto(r = 320, w = 10, o = 98.4, inning = "India Inning 1"),
                ScoreDto(r = 280, w = 10, o = 85.0, inning = "Australia Inning 1"),
                ScoreDto(r = 245, w = 10, o = 72.1, inning = "India Inning 2"),
                ScoreDto(r = 166, w = 4, o = 44.3, inning = "Australia Inning 2")
            )
        ).toDomain()

        assertEquals(2, match.inningsForTeam("India").size)
        assertEquals(2, match.inningsForTeam("Australia").size)
        assertTrue(match.unmatchedInnings().isEmpty())
        assertEquals(MatchLifecycle.LIVE, match.lifecycle)
        assertEquals("4th Test  •  India vs Australia", match.cardHeaderLine)
    }

    @Test
    fun inferLifecycle_handlesFlagsAndMinimalStatusText() {
        assertEquals(
            MatchLifecycle.LIVE,
            inferLifecycle(matchStarted = null, matchEnded = null, status = "Match in progress", hasScores = true)
        )
        assertEquals(
            MatchLifecycle.RESULT,
            inferLifecycle(matchStarted = null, matchEnded = null, status = "India won by 6 wickets", hasScores = true)
        )
        assertEquals(
            MatchLifecycle.UPCOMING,
            inferLifecycle(matchStarted = false, matchEnded = false, status = "Match starts at 14:00 GMT", hasScores = false)
        )
        assertEquals(
            MatchLifecycle.RESULT,
            inferLifecycle(matchStarted = true, matchEnded = true, status = "Match drawn", hasScores = true)
        )
    }

    @Test
    fun isQuotaExceededMessage_detectsCommonQuotaResponses() {
        assertTrue(isQuotaExceededMessage("Hits Limit exceeded"))
        assertTrue(isQuotaExceededMessage("Blocked for 15 minutes"))
        assertTrue(isQuotaExceededMessage("Daily quota reached"))
        assertFalse(isQuotaExceededMessage("Invalid API Key"))
    }

    @Test
    fun formatIconType_detectsDayNightPinkBallTestOdiAndT20() {
        val dayTest = MatchDto(
            id = "t-day", name = "India vs Australia, 4th Test", matchType = "test", venue = "MCG"
        ).toDomain()
        assertEquals(com.cricketlivescore.data.model.FormatIconType.TEST_DAY, dayTest.formatIconType)

        val pinkBallTest = MatchDto(
            id = "t-dn", name = "Australia vs India, 2nd Test (Day/Night)", matchType = "test", venue = "Adelaide Oval"
        ).toDomain()
        assertEquals(com.cricketlivescore.data.model.FormatIconType.TEST_DAY_NIGHT, pinkBallTest.formatIconType)

        val pinkKeyword = MatchDto(
            id = "t-pink", name = "England vs SA, 1st Test", matchType = "test", status = "Pink ball test under lights"
        ).toDomain()
        assertEquals(com.cricketlivescore.data.model.FormatIconType.TEST_DAY_NIGHT, pinkKeyword.formatIconType)

        val odi = MatchDto(id = "o1", name = "SLW vs AUSW, 1st ODI", matchType = "odi").toDomain()
        assertEquals(com.cricketlivescore.data.model.FormatIconType.ODI, odi.formatIconType)

        val t20 = MatchDto(id = "t20", name = "Adelaide Strikers vs Melbourne Stars", matchType = "t20").toDomain()
        assertEquals(com.cricketlivescore.data.model.FormatIconType.T20_BAT_BALL, t20.formatIconType)
    }

    @Test
    fun strictTerminalAnd48HourRules_moveFinishedAndOldMatchesToRecent() {
        val now = parseMatchTimestampMillis("2026-12-31T17:00:00", "2026-12-31")

        val terminalStatuses = listOf(
            "India won by 6 wickets",
            "Match drawn",
            "Match tied",
            "Match abandoned due to rain",
            "No result",
            "Match complete",
            "Match finished"
        )
        terminalStatuses.forEach { st ->
            assertTrue("Expected terminal for: $st", com.cricketlivescore.data.model.hasTerminalResultStatus(st))
            assertEquals(
                MatchLifecycle.RESULT,
                inferLifecycle(matchStarted = true, matchEnded = false, status = st, hasScores = true)
            )
        }

        val olderThan48hNoCue = MatchDto(
            id = "stale-48h",
            name = "Old Fixture",
            matchType = "odi",
            status = "Toss delayed",
            date = "2026-12-28",
            dateTimeGMT = "2026-12-28T10:00:00",
            matchStarted = true,
            matchEnded = false
        ).toDomain(nowMillis = now)
        assertEquals(MatchLifecycle.RESULT, olderThan48hNoCue.lifecycle)
        assertFalse(olderThan48hNoCue.isActivelyLive(now))
    }

    @Test
    fun parseCricScoreHelpers_parseTeamBracketCodeAndScores() {
        val (name, code) = com.cricketlivescore.data.model.parseCricScoreTeamAndCode("Adelaide Strikers [ADS]")
        assertEquals("Adelaide Strikers", name)
        assertEquals("ADS", code)

        val innings = com.cricketlivescore.data.model.parseCricScoreInnings("Adelaide Strikers", "167-5 (20)")
        assertEquals(1, innings.size)
        assertEquals(167, innings[0].runs)
        assertEquals(5, innings[0].wickets)
        assertEquals(20.0, innings[0].overs, 0.001)

        val twoInnings = com.cricketlivescore.data.model.parseCricScoreInnings("India", "320/10 & 166-4 (44.3)")
        assertEquals(2, twoInnings.size)
        assertEquals(320, twoInnings[0].runs)
        assertEquals(166, twoInnings[1].runs)
        assertEquals(44.3, twoInnings[1].overs, 0.001)
    }
}

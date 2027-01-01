// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore

import com.cricketlivescore.data.model.CricketMatch
import com.cricketlivescore.data.model.InningScore
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchCondition
import com.cricketlivescore.data.model.MatchDto
import com.cricketlivescore.data.model.MatchFormat
import com.cricketlivescore.data.model.MatchLifecycle
import com.cricketlivescore.data.model.TeamInfoDto
import com.cricketlivescore.data.model.detectMatchConditions
import com.cricketlivescore.data.model.toDomain
import com.cricketlivescore.utils.MatchShareFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpgradesTest {

    @Test
    fun detectMatchConditions_recognizesAllBreaksAndConditions() {
        assertEquals(
            listOf(MatchCondition.TEA),
            detectMatchConditions("Day 2: Tea Break", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.DRINKS),
            detectMatchConditions("Drinks break taken", MatchFormat.ODI)
        )
        assertEquals(
            listOf(MatchCondition.MEAL),
            detectMatchConditions("Day 1: Lunch Break", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.MEAL),
            detectMatchConditions("Dinner break in D/N Test", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.RAIN),
            detectMatchConditions("Play stopped due to rain", MatchFormat.T20I)
        )
        assertEquals(
            listOf(MatchCondition.RAIN),
            detectMatchConditions("Toss delayed - wet outfield", MatchFormat.ODI)
        )
        assertEquals(
            listOf(MatchCondition.RAIN),
            detectMatchConditions("Light drizzle at MCG", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.CLOUDY),
            detectMatchConditions("Overcast conditions, play continues", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.STUMPS),
            detectMatchConditions("Day 3: Stumps", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.STUMPS),
            detectMatchConditions("Close of play - Australia lead", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.BAD_LIGHT),
            detectMatchConditions("Play stopped due to bad light", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.FOLLOW_ON),
            detectMatchConditions("England enforcing the follow-on", MatchFormat.TEST)
        )
        assertEquals(
            listOf(MatchCondition.FOLLOW_ON),
            detectMatchConditions("Trailing by 240 (f/o)", MatchFormat.TEST)
        )
    }

    @Test
    fun detectMatchConditions_avoidsFalsePositivesAndNonTestFollowOn() {
        assertTrue(detectMatchConditions("Match starts today at 2 PM", MatchFormat.ODI).isEmpty())
        assertTrue(detectMatchConditions("Day 2: In progress", MatchFormat.TEST).isEmpty())
        assertTrue(detectMatchConditions("Scheduled for Friday", MatchFormat.T20I).isEmpty())
        assertFalse(
            detectMatchConditions("Following on? f/o not valid in T20", MatchFormat.T20I)
                .contains(MatchCondition.FOLLOW_ON)
        )
    }

    @Test
    fun matchDtoToDomain_extractsValidHttpsTeamLogosOnly() {
        val dto = MatchDto(
            id = "m1",
            name = "Adelaide Strikers vs Melbourne Stars",
            matchType = "t20",
            status = "Live",
            teams = listOf("Adelaide Strikers", "Melbourne Stars"),
            teamInfo = listOf(
                TeamInfoDto(
                    name = "Adelaide Strikers",
                    shortname = "ADS",
                    img = "https://h.cricapi.com/img/ads.png"
                ),
                TeamInfoDto(
                    name = "Melbourne Stars",
                    shortname = "MLS",
                    img = "https://h.cricapi.com/img/g_cricket.png"
                )
            ),
            matchStarted = true,
            matchEnded = false
        )

        val domain = dto.toDomain()
        assertEquals("https://h.cricapi.com/img/ads.png", domain.logoUrlForTeam("Adelaide Strikers"))
        assertNull(domain.logoUrlForTeam("Melbourne Stars"))
    }

    @Test
    fun matchShareFormatter_formatsScoreAndAttributionFooter() {
        val match = CricketMatch(
            id = "ind-aus",
            name = "India vs Australia",
            format = MatchFormat.ODI,
            rawMatchType = "odi",
            status = "India need 25 runs in 18 balls",
            venue = "Melbourne Cricket Ground",
            date = "2027-01-01",
            dateTimeGmt = "2027-01-01T03:30:00",
            seriesName = "Border-Gavaskar ODI Series",
            teams = listOf("India", "Australia"),
            teamShortCodes = mapOf("india" to "IND", "australia" to "AUS"),
            innings = listOf(
                InningScore(runs = 275, wickets = 5, overs = 50.0, inning = "Australia Inning 1"),
                InningScore(runs = 251, wickets = 4, overs = 47.0, inning = "India Inning 1")
            ),
            lifecycle = MatchLifecycle.LIVE,
            category = MatchCategory.INTERNATIONAL,
            isWomen = false
        )

        val text = MatchShareFormatter.formatMatchShareText(match)
        assertTrue(text.contains("India vs Australia (ODI)"))
        assertTrue(text.contains("AUS: 275/5 (50 ov)"))
        assertTrue(text.contains("IND: 251/4 (47 ov)"))
        assertTrue(text.contains("Status: India need 25 runs in 18 balls"))
        assertTrue(text.contains("Venue: Melbourne Cricket Ground"))
        assertTrue(text.contains(AppAttribution.SHARE_FOOTER))

        val appText = MatchShareFormatter.formatAppShareText()
        assertTrue(appText.contains("Cricket Live"))
        assertTrue(appText.contains(AppAttribution.SHARE_FOOTER))
    }

    @Test
    fun appAttribution_exposesExpectedMetadata() {
        assertEquals("Dharam Karhana", AppAttribution.CREATOR)
        assertEquals("dharamkarhana", AppAttribution.HANDLE)
        assertEquals("DK", AppAttribution.TAG)
        assertEquals("dharamkarhana", BuildConfig.AUTHOR_TAG)
        assertEquals("DK", BuildConfig.AUTHOR_INITIALS)
        assertTrue(AppAttribution.CREDIT_LINE.startsWith("Developed and designed by Dharam Karhana"))
    }
}

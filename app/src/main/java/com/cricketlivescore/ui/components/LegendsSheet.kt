// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.FormatIconType
import com.cricketlivescore.data.model.MatchCategory
import com.cricketlivescore.data.model.MatchCondition
import com.cricketlivescore.data.model.SquadPlayerSkill
import com.cricketlivescore.ui.theme.LocalCardTheme
import com.cricketlivescore.ui.theme.SurfaceSheet

/**
 * Clean scrollable "Legends / Icon Guide" bottom sheet explaining every icon, badge,
 * golden century letter tag, duck, bowling color, retired hurt marker, and match-break indicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegendsSheet(
    onDismiss: () -> Unit
) {
    val cardTheme = LocalCardTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceSheet,
        contentColor = cardTheme.primaryText,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(cardTheme.subtleBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Legends / Icon Guide",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = cardTheme.primaryText
                )
                Text(
                    text = "Quick reference for every badge, century tag, duck, and status icon in Cricket Live.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cardTheme.secondaryText
                )
            }

            LegendSectionCard(title = "MATCH FORMATS & DAYS") {
                LegendRow(
                    icon = { FormatBallIcon(FormatIconType.TEST_DAY, MatchCategory.INTERNATIONAL, isLive = false, size = 24.dp) },
                    title = "Red Ball",
                    description = "Day Test / First-Class match"
                )
                LegendDivider()
                LegendRow(
                    icon = { FormatBallIcon(FormatIconType.TEST_DAY_NIGHT, MatchCategory.INTERNATIONAL, isLive = false, size = 24.dp) },
                    title = "Pink Ball",
                    description = "Day-Night (D/N) Test match"
                )
                LegendDivider()
                LegendRow(
                    icon = { FormatBallIcon(FormatIconType.ODI, MatchCategory.INTERNATIONAL, isLive = false, size = 24.dp) },
                    title = "White Ball",
                    description = "One-Day International (ODI) / List A"
                )
                LegendDivider()
                LegendRow(
                    icon = { FormatBallIcon(FormatIconType.T20_BAT_BALL, MatchCategory.LEAGUE, isLive = false, size = 24.dp) },
                    title = "Bat + Ball",
                    description = "T20 / T20I & franchise leagues"
                )
                LegendDivider()
                LegendRow(
                    icon = { TestDayBadge(day = 3) },
                    title = "D1 – D5 Badge",
                    description = "Current day of a 5-day Test match"
                )
            }

            LegendSectionCard(title = "GENDER, LEADERSHIP & INJURY") {
                LegendRow(
                    icon = { GenderBadge(isWomen = true) },
                    title = "Pink W",
                    description = "Women's cricket fixture"
                )
                LegendDivider()
                LegendRow(
                    icon = { GenderBadge(isWomen = false) },
                    title = "Blue M",
                    description = "Men's cricket fixture"
                )
                LegendDivider()
                LegendRow(
                    icon = { LeadershipBadge(role = LeadershipRole.CAPTAIN) },
                    title = "Hanging c (Captain)",
                    description = "Superscript captain badge next to player name"
                )
                LegendDivider()
                LegendRow(
                    icon = { LeadershipBadge(role = LeadershipRole.VICE_CAPTAIN) },
                    title = "Hanging vc (Vice-Captain)",
                    description = "Superscript vice-captain badge next to player name"
                )
                LegendDivider()
                LegendRow(
                    icon = { RetiredHurtIcon(size = 18.dp) },
                    title = "Medical Kit (+)",
                    description = "Retired hurt batter"
                )
            }

            LegendSectionCard(title = "BATTING & BOWLING ROLES") {
                LegendRow(
                    icon = { OnStrikeBatterIcon(size = 20.dp) },
                    title = "Green Bat + Ball",
                    description = "Active batter currently on strike"
                )
                LegendDivider()
                LegendRow(
                    icon = { NonStrikerBatterIcon(size = 20.dp) },
                    title = "Dim Green Bat",
                    description = "Active non-striker batter"
                )
                LegendDivider()
                LegendRow(
                    icon = { BowlerSkillIcon(skill = BowlerSkill.SPINNER, size = 18.dp) },
                    title = "Spinner",
                    description = "Ball with curved spin arrow"
                )
                LegendDivider()
                LegendRow(
                    icon = { BowlerSkillIcon(skill = BowlerSkill.PACER, size = 18.dp) },
                    title = "Pacer / Fast Bowler",
                    description = "Ball with straight speed thrust lines"
                )
                LegendDivider()
                LegendRow(
                    icon = { BowlerSkillIcon(skill = BowlerSkill.ALL_ROUNDER, size = 18.dp) },
                    title = "All-Rounder",
                    description = "Combined bat + ball icon"
                )
                LegendDivider()
                LegendRow(
                    icon = { SquadSkillIcon(skill = SquadPlayerSkill.WICKETKEEPER, size = 18.dp) },
                    title = "Wicketkeeper",
                    description = "Keeper gloves icon in Yet to Bat"
                )
                LegendDivider()
                LegendRow(
                    icon = { CurrentBowlerBallIcon(size = 16.dp) },
                    title = "Red Ball Indicator",
                    description = "Bowler currently bowling the over"
                )
            }

            LegendSectionCard(title = "CENTURY BADGES, DUCKS & BOWLING COLORS") {
                LegendRow(
                    icon = { BattingMilestoneIcon(BattingMilestoneBadge.CENTURY_1) },
                    title = "C (100–199)",
                    description = "Golden badge for a century"
                )
                LegendDivider()
                LegendRow(
                    icon = { BattingMilestoneIcon(BattingMilestoneBadge.CENTURY_2) },
                    title = "CC (200–299)",
                    description = "Golden badge for a double century"
                )
                LegendDivider()
                LegendRow(
                    icon = { BattingMilestoneIcon(BattingMilestoneBadge.CENTURY_3) },
                    title = "CCC (300–399)",
                    description = "Golden badge for a triple century"
                )
                LegendDivider()
                LegendRow(
                    icon = { BattingMilestoneIcon(BattingMilestoneBadge.CENTURY_4) },
                    title = "CCCC (400+)",
                    description = "Golden badge for a quadruple century"
                )
                LegendDivider()
                LegendRow(
                    icon = { BattingMilestoneIcon(BattingMilestoneBadge.DUCK, size = 20.dp) },
                    title = "Duck (0 runs)",
                    description = "Animated waddling duck (dismissed for 0)"
                )
                LegendDivider()
                LegendRow(
                    icon = { BattingMilestoneIcon(BattingMilestoneBadge.GOLDEN_DUCK, size = 20.dp) },
                    title = "Golden Duck (0 off 1)",
                    description = "Shimmering gold duck (out first ball)"
                )
                LegendDivider()
                LegendRow(
                    icon = { PurpleCapIcon(size = 20.dp) },
                    title = "Purple Cap (Top Bowler)",
                    description = "Leading wicket-taker (tie-broken by economy)"
                )
                LegendDivider()
                LegendRow(
                    icon = { Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(0xFF22C55E))) },
                    title = "Green Bowling Figures",
                    description = "Best / most effective bowler in the innings"
                )
                LegendDivider()
                LegendRow(
                    icon = { Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(Color(0xFFDC2626))) },
                    title = "Dark Red Bowling Figures",
                    description = "Expensive bowler with high economy & low/no wickets"
                )
            }

            LegendSectionCard(title = "MATCH BREAKS & CONDITIONS") {
                LegendRow(icon = { MatchConditionBadge(MatchCondition.TEA) }, title = "Tea Break", description = "Session tea interval", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.DRINKS) }, title = "Drinks Break", description = "Short hydration pause", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.MEAL) }, title = "Lunch / Dinner", description = "Main meal break", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.RAIN) }, title = "Rain / Wet Outfield", description = "Play interrupted by rain", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.CLOUDY) }, title = "Cloudy / Overcast", description = "Heavy cloud cover overhead", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.STUMPS) }, title = "Stumps / Close", description = "End of day's play", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.BAD_LIGHT) }, title = "Bad Light", description = "Play halted due to low light", wideIcon = true)
                LegendDivider()
                LegendRow(icon = { MatchConditionBadge(MatchCondition.FOLLOW_ON) }, title = "Follow-On (F/O)", description = "Team asked to bat again in a Test", wideIcon = true)
            }
        }
    }
}

@Composable
private fun LegendSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val cardTheme = LocalCardTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = cardTheme.secondaryText,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(cardTheme.background)
                .border(1.dp, cardTheme.subtleBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun LegendRow(
    icon: @Composable () -> Unit,
    title: String,
    description: String,
    wideIcon: Boolean = false
) {
    val cardTheme = LocalCardTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(if (wideIcon) 82.dp else 52.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            icon()
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                ),
                color = cardTheme.primaryText
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = cardTheme.secondaryText
            )
        }
    }
}

@Composable
private fun LegendDivider() {
    val cardTheme = LocalCardTheme.current
    HorizontalDivider(color = cardTheme.subtleBorder.copy(alpha = 0.65f), thickness = 0.6.dp)
}

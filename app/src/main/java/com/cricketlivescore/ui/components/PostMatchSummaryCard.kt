// Developed and designed by Dharam Karhana (Dk / dharamkarhana)
package com.cricketlivescore.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cricketlivescore.data.model.MatchRecordItem
import com.cricketlivescore.data.model.PlayerAward
import com.cricketlivescore.data.model.PostMatchSummary
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.FormatBlue
import com.cricketlivescore.ui.theme.LocalCardTheme

private val GoldAccent = Color(0xFFFACC15)
private val GoldBorder = Color(0xFFEAB308)
private val GoldContainer = Color(0xFF2B220B)
private val AmberAccent = Color(0xFFF59E0B)

/**
 * Completed-match "Match Summary & Records" card showcasing:
 * - Player of the Match (gold/amber badge with stats) & Player of the Series
 * - Auto-computed nifty match records (highest score, best bowling, 6s/4s, SR, swing, turning point)
 * - Presenter / captain quotes or one-tap ESPNcricinfo presentation summary button
 */
@Composable
fun PostMatchSummaryCard(
    summary: PostMatchSummary,
    isArchived: Boolean,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardTheme = LocalCardTheme.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(cardTheme.surfaceHigh, cardTheme.background)
                )
            )
            .border(1.dp, GoldBorder.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "MATCH SUMMARY & RECORDS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    ),
                    color = GoldAccent
                )
            }
            if (isArchived) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(cardTheme.accentContainer)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "ARCHIVED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = cardTheme.accent
                    )
                }
            }
        }

        // Player of the Match & Player of the Series badges
        summary.playerOfTheMatch?.let { potm ->
            AwardRow(award = potm, isGold = true)
        }
        summary.playerOfTheSeries?.let { pots ->
            AwardRow(award = pots, isGold = false)
        }

        // Nifty Match Records 2-column grid
        if (summary.records.isNotEmpty()) {
            HorizontalDivider(color = cardTheme.subtleBorder.copy(alpha = 0.7f), thickness = 0.7.dp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.records.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { item ->
                            RecordTile(item = item, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Presenter / Captain / MoM Quotes or ESPNcricinfo presentation link
        HorizontalDivider(color = cardTheme.subtleBorder.copy(alpha = 0.7f), thickness = 0.7.dp)
        if (summary.quotes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = null,
                        tint = cardTheme.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "PRESENTATION & REACTIONS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = cardTheme.secondaryText
                    )
                }
                summary.quotes.forEach { q ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(cardTheme.background.copy(alpha = 0.85f))
                            .border(0.7.dp, cardTheme.subtleBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "“${q.quote}”",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 16.sp
                            ),
                            color = cardTheme.primaryText
                        )
                        Text(
                            text = "— ${q.speaker}  •  ${q.source}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = cardTheme.secondaryText
                        )
                    }
                }
            }
        } else {
            OutlinedButton(
                onClick = { onOpenUrl(summary.presentationSearchUrl) },
                border = BorderStroke(1.dp, BorderStrong),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.FormatQuote,
                    contentDescription = null,
                    tint = FormatBlue,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = "Post-Match Quotes & Presentation on ESPNcricinfo",
                    color = FormatBlue,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.size(4.dp))
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = FormatBlue,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun AwardRow(award: PlayerAward, isGold: Boolean) {
    val cardTheme = LocalCardTheme.current
    val badgeColor = if (isGold) GoldAccent else AmberAccent
    val bgColor = if (isGold) GoldContainer else Color(0xFF281D0D)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.18f))
                .border(1.dp, badgeColor.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isGold) Icons.Rounded.EmojiEvents else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = badgeColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = award.roleLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                ),
                color = badgeColor
            )
            Text(
                text = award.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.5.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = award.statLine,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (isGold) GoldAccent else cardTheme.primaryText,
            maxLines = 1
        )
    }
}

@Composable
private fun RecordTile(
    item: MatchRecordItem,
    modifier: Modifier = Modifier
) {
    val cardTheme = LocalCardTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(cardTheme.background.copy(alpha = 0.9f))
            .border(0.7.dp, cardTheme.subtleBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = item.label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.5.sp,
                letterSpacing = 0.5.sp
            ),
            color = cardTheme.secondaryText,
            maxLines = 1
        )
        Text(
            text = item.value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFeatureSettings = "tnum"
            ),
            color = cardTheme.accent,
            maxLines = 1
        )
        Text(
            text = item.sublabel,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = cardTheme.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

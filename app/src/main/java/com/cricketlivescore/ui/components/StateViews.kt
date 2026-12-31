package com.cricketlivescore.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cricketlivescore.data.api.ApiError
import com.cricketlivescore.data.model.MatchFilter
import com.cricketlivescore.ui.theme.BorderStrong
import com.cricketlivescore.ui.theme.BorderSubtle
import com.cricketlivescore.ui.theme.ErrorCoral
import com.cricketlivescore.ui.theme.ErrorCoralBorder
import com.cricketlivescore.ui.theme.ErrorCoralContainer
import com.cricketlivescore.ui.theme.LiveEmerald
import com.cricketlivescore.ui.theme.OledBackground
import com.cricketlivescore.ui.theme.QuotaAmber
import com.cricketlivescore.ui.theme.QuotaAmberBorder
import com.cricketlivescore.ui.theme.QuotaAmberContainer
import com.cricketlivescore.ui.theme.SurfaceElevated
import com.cricketlivescore.ui.theme.SurfaceElevatedHigh
import com.cricketlivescore.ui.theme.TextMuted
import com.cricketlivescore.ui.theme.TextPrimary
import com.cricketlivescore.ui.theme.TextSecondary

@Composable
fun LoadingSkeletonList(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(4) {
            SkeletonMatchCard(alpha = alpha)
        }
    }
}

@Composable
private fun SkeletonMatchCard(alpha: Float) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceElevated)
            .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkeletonBox(width = 48.dp, height = 22.dp, corner = 6.dp)
                SkeletonBox(width = 52.dp, height = 22.dp, corner = 6.dp)
            }
            SkeletonBox(width = 76.dp, height = 16.dp, corner = 6.dp)
        }
        Spacer(modifier = Modifier.height(18.dp))
        repeat(2) { idx ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(SurfaceElevatedHigh)
                    )
                    SkeletonBox(width = 110.dp, height = 18.dp, corner = 6.dp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    SkeletonBox(width = 78.dp, height = 30.dp, corner = 8.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    SkeletonBox(width = 88.dp, height = 12.dp, corner = 6.dp)
                }
            }
            if (idx == 0) Spacer(modifier = Modifier.height(14.dp))
        }
        Spacer(modifier = Modifier.height(18.dp))
        SkeletonBox(width = 210.dp, height = 14.dp, corner = 6.dp)
    }
}

@Composable
private fun SkeletonBox(
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    corner: androidx.compose.ui.unit.Dp
) {
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(corner))
            .background(SurfaceElevatedHigh)
    )
}

@Composable
fun ErrorBanner(
    error: ApiError,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isQuota = error is ApiError.QuotaExceeded
    val bg = if (isQuota) QuotaAmberContainer else ErrorCoralContainer
    val border = if (isQuota) QuotaAmberBorder else ErrorCoralBorder
    val accent = if (isQuota) QuotaAmber else ErrorCoral
    val icon = if (isQuota) Icons.Rounded.HourglassBottom else Icons.Rounded.ErrorOutline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = error.message,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss error",
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun ErrorStateView(
    error: ApiError,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (title, icon, tint, containerBg) = when (error) {
        ApiError.MissingApiKey -> ErrorVisuals(
            title = "API Key Required",
            icon = Icons.Rounded.Key,
            tint = QuotaAmber,
            containerBg = QuotaAmberContainer
        )
        is ApiError.QuotaExceeded -> ErrorVisuals(
            title = "Daily Quota Reached",
            icon = Icons.Rounded.HourglassBottom,
            tint = QuotaAmber,
            containerBg = QuotaAmberContainer
        )
        is ApiError.NetworkError -> ErrorVisuals(
            title = "Connection Issue",
            icon = Icons.Rounded.WifiOff,
            tint = ErrorCoral,
            containerBg = ErrorCoralContainer
        )
        is ApiError.ApiFailure -> ErrorVisuals(
            title = "Unable to Load Scores",
            icon = Icons.Rounded.ErrorOutline,
            tint = ErrorCoral,
            containerBg = ErrorCoralContainer
        )
        is ApiError.ParseError -> ErrorVisuals(
            title = "Unexpected Response",
            icon = Icons.Rounded.ErrorOutline,
            tint = ErrorCoral,
            containerBg = ErrorCoralContainer
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(containerBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = error.message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LiveEmerald,
                contentColor = OledBackground
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "Try Again",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

@Composable
fun EmptyStateView(
    selectedFilter: MatchFilter,
    hasAnyMatches: Boolean,
    onShowAll: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SurfaceElevatedHigh)
                .border(1.dp, BorderSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsCricket,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (selectedFilter == MatchFilter.ALL || !hasAnyMatches) {
                "No Live Matches Right Now"
            } else {
                "No ${selectedFilter.label} Matches"
            },
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (selectedFilter != MatchFilter.ALL && hasAnyMatches) {
                "There are no active ${selectedFilter.label} fixtures in the current feed. Switch back to All to see other formats."
            } else {
                "Pull down or tap refresh later when international matches are underway."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        if (selectedFilter != MatchFilter.ALL && hasAnyMatches) {
            OutlinedButton(
                onClick = onShowAll,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong)
            ) {
                Text(
                    text = "Show All Matches",
                    color = TextPrimary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        } else {
            OutlinedButton(
                onClick = onRefresh,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, BorderStrong)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Refresh",
                    color = TextPrimary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

private data class ErrorVisuals(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val tint: androidx.compose.ui.graphics.Color,
    val containerBg: androidx.compose.ui.graphics.Color
)

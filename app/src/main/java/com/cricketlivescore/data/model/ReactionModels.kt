package com.cricketlivescore.data.model

enum class ReactionPlatform(val label: String, val deepLinkUrl: String) {
    YOUTUBE(
        label = "YouTube",
        deepLinkUrl = "https://www.youtube.com/results?search_query=cricket+shorts+highlights+reaction"
    ),
    INSTAGRAM(
        label = "Instagram",
        deepLinkUrl = "https://www.google.com/search?q=site:instagram.com+cricket+reels+viral"
    ),
    X(
        label = "X",
        deepLinkUrl = "https://x.com/search?q=cricket%20live%20reaction&src=typed_query&f=live"
    ),
    HOTSTAR(
        label = "JioHotstar",
        deepLinkUrl = "https://www.hotstar.com/in/sports/cricket"
    )
}

data class ReactionItem(
    val id: String,
    val title: String,
    val link: String,
    val platform: ReactionPlatform,
    val publisherName: String,
    val publishedAtMillis: Long,
    val rawPubDate: String
) {
    fun relativeTimeLabel(nowMillis: Long = System.currentTimeMillis()): String {
        if (publishedAtMillis <= 0L) return rawPubDate.take(16)
        val diffMillis = (nowMillis - publishedAtMillis).coerceAtLeast(0L)
        val minutes = diffMillis / (60L * 1000L)
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> "${days / 7}w ago"
        }
    }
}

data class ReactionFeedResult(
    val items: List<ReactionItem>,
    val loadedPlatforms: List<ReactionPlatform>,
    val failedPlatforms: List<ReactionPlatform>,
    val fromCache: Boolean = false
)

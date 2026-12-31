package com.cricketlivescore.data.model

data class NewsArticle(
    val id: String,
    val title: String,
    val link: String,
    val sourceName: String,
    val feedLabel: String,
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

data class NewsFeedResult(
    val articles: List<NewsArticle>,
    val loadedSources: List<String>,
    val failedSources: List<String>,
    val fromCache: Boolean = false
)

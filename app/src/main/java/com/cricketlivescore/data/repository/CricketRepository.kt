package com.cricketlivescore.data.repository

import com.cricketlivescore.data.api.ApiResult
import com.cricketlivescore.data.api.CricketApiClient
import com.cricketlivescore.data.model.MatchesResult

interface CricketRepository {
    suspend fun getCurrentMatches(): ApiResult<MatchesResult>
}

class NetworkCricketRepository(
    private val apiClient: CricketApiClient
) : CricketRepository {
    override suspend fun getCurrentMatches(): ApiResult<MatchesResult> {
        return apiClient.fetchCurrentMatches(offset = 0)
    }
}

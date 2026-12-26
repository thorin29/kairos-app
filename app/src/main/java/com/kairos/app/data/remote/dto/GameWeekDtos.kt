package com.kairos.app.data.remote.dto

import kotlinx.serialization.Serializable

/** One game session as credited (server 0.904+, collector 5.9.0+): start and
 *  end are ISO instants; `capped` was cut at the Ally's screen time, `live` is
 *  still going. */
@Serializable
data class GameSessionDto(
    val game: String = "",
    val source: String? = null,
    val platform: String? = null,
    val start: String = "",
    val end: String = "",
    val minutes: Int = 0,
    val capped: Boolean = false,
    /** A cut session (server 0.904.4+): when the game was closed; it was open
     *  start → openEnd, with `minutes` counted. */
    val openEnd: String? = null,
    val live: Boolean = false,
)

@Serializable
data class GameWeekDayDto(
    val date: String = "",
    val label: String = "",
    val minutes: Int = 0,
    val games: List<GameTitleDto> = emptyList(),
    val sessions: List<GameSessionDto> = emptyList(),
)

/** One person's week (server 0.904+): GET game-time/week?userId=&offset=. */
@Serializable
data class GameWeekDto(
    val userId: String = "",
    val start: String = "",
    val end: String = "",
    val label: String = "",
    val range: String = "",
    val days: List<GameWeekDayDto> = emptyList(),
    val total: Int = 0,
    val average: Int = 0,
    val previous: Int = 0,
    val games: List<GameTitleDto> = emptyList(),
    val older: Boolean = false,
    val newer: Boolean = false,
)

@Serializable
data class GameWeekResponseDto(val week: GameWeekDto = GameWeekDto())

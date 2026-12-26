package com.kairos.app.data.remote.dto

import kotlinx.serialization.Serializable

/** A USMC HITT entry on a day (server 0.902+): which card it is. */
@Serializable
data class HittDayEntryDto(
    val plannedWorkoutId: String = "",
    val type: String = "",
    val n: Int = 0,
    val title: String = "",
    val done: Boolean = false,
    val started: Boolean = false,
)

/** One line of a card: what's printed, and a stand-in or marker note. */
@Serializable
data class HittLineDto(
    val name: String = "",
    val sets: Int? = null,
    val reps: Int? = null,
    val yards: Int? = null,
    val time: Int? = null,
    val rest: Int? = null,
    val shown: String = "",
    val standIn: String? = null,
    val marker: String? = null,
)

@Serializable
data class HittCircuitDto(val work: Int = 30, val rest: Int = 15, val rounds: Int = 1)

/** A section: "list" to tick, "lifts" to log, or a "circuit" on a timer. */
@Serializable
data class HittSectionDto(
    val key: String = "",
    val title: String = "",
    val part: String = "list",
    val lines: List<HittLineDto> = emptyList(),
    val circuit: HittCircuitDto? = null,
    val notes: String? = null,
    val text: String? = null,
)

@Serializable
data class HittCardDto(val type: String = "", val n: Int = 0, val title: String = "", val sections: List<HittSectionDto> = emptyList())

@Serializable
data class HittSetDto(val weight: Double? = null, val reps: Int? = null)

/** How far the session has got: sections ticked (by index), lift sets by
 *  name, circuit rounds by section index. */
@Serializable
data class HittStateDto(
    val ticks: List<Int> = emptyList(),
    val lifts: Map<String, List<HittSetDto>> = emptyMap(),
    val rounds: Map<String, Int> = emptyMap(),
)

@Serializable
data class HittGearDto(val key: String = "", val label: String = "", val have: Boolean = false)

@Serializable
data class HittSessionDto(
    val plannedWorkoutId: String = "",
    val type: String = "",
    val n: Int = 0,
    val title: String = "",
    val done: Boolean = false,
    val started: Boolean = false,
    val card: HittCardDto = HittCardDto(),
    val state: HittStateDto = HittStateDto(),
    val last: Map<String, List<HittSetDto>> = emptyMap(),
    val gear: List<HittGearDto> = emptyList(),
)

@Serializable
data class HittSessionResponse(val session: HittSessionDto? = null)

@Serializable
data class HittSaveRequest(val date: String, val plannedWorkoutId: String, val state: HittStateDto, val finish: Boolean = false)

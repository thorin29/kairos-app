package com.kairos.app.data.remote.dto

import kotlinx.serialization.Serializable

/** One extra lift (server 0.903+): a pool movement and its sets ("range:3x12-15"). */
@Serializable
data class ExtraLiftDto(
    val id: String = "",
    val name: String = "",
    val scheme: String = "",
)

/** A muscle group's lifts on the Lift more card. */
@Serializable
data class LiftMoreGroupDto(
    val group: String = "",
    val label: String = "",
    val lifts: List<ExtraLiftDto> = emptyList(),
)

/** Lift more (server 0.903+): once the day's lifting is done, its group
 *  first, then the others to switch to. */
@Serializable
data class LiftMoreDto(
    val group: String = "",
    val groups: List<LiftMoreGroupDto> = emptyList(),
)

@Serializable
data class LiftMoreRequest(val date: String, val group: String, val ids: List<String>)

@Serializable
data class LiftMoreDismissRequest(val date: String)

/** Your plan's Extra lifts (server 0.903+): a group's list. */
@Serializable
data class ExtraListDto(
    val group: String = "",
    val label: String = "",
    val lifts: List<ExtraLiftDto> = emptyList(),
    val saved: Boolean = false,
)

@Serializable
data class ChoiceDto(val id: String = "", val name: String = "")

/** GET workouts/extra-lifts: each group's list and what it can pick from. */
@Serializable
data class ExtraListsDto(
    val lists: List<ExtraListDto> = emptyList(),
    val choices: Map<String, List<ChoiceDto>> = emptyMap(),
)

/** POST workouts/extra-lifts: reset puts the defaults back. */
@Serializable
data class SaveExtraListRequest(val group: String, val ids: List<String>, val reset: Boolean)

package com.kairos.app.data.remote

import com.kairos.app.data.remote.dto.ProgramChoiceDto
import com.kairos.app.data.remote.dto.ProgramDayDto
import com.kairos.app.data.remote.dto.ProgramOptionDto
import com.kairos.app.data.remote.dto.ProgramRoleDto
import com.kairos.app.data.remote.dto.ProgramsDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompactProgramsTest {
    @Test fun compactProgramsFillBackIn() {
        val dto = ProgramsDto(
            choices = listOf(
                ProgramChoiceDto(
                    key = "p",
                    days = listOf(ProgramDayDto(roles = listOf(ProgramRoleDto(key = "squat", optionIds = listOf("a", "b", "gone"))))),
                ),
            ),
            moves = mapOf("a" to ProgramOptionDto(name = "Back squat", best = 200.0), "b" to ProgramOptionDto(name = "Front squat")),
        ).withOptions()
        val options = dto.choices[0].days[0].roles[0].options
        assertEquals(listOf("a", "b"), options.map { it.id })
        assertEquals(200.0, options[0].best)
        assertEquals(emptyMap<String, ProgramOptionDto>(), dto.moves)
    }

    @Test fun serverTimingReadsDur() {
        assertEquals(123L, SlowCallListener.serverTimingMs("app;dur=123"))
        assertEquals(4L, SlowCallListener.serverTimingMs("app;dur=4.7"))
        assertNull(SlowCallListener.serverTimingMs(null))
    }
}

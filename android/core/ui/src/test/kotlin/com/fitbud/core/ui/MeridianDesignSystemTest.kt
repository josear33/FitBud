package com.fitbud.core.ui

import androidx.compose.ui.graphics.Color
import com.fitbud.core.domain.model.WorkoutModality
import com.fitbud.core.domain.strength.EquipmentType
import com.fitbud.core.domain.strength.MuscleGroup
import com.fitbud.core.ui.components.equipmentLabelEs
import com.fitbud.core.ui.components.meridianContrastRatio
import com.fitbud.core.ui.components.modalityLabelEs
import com.fitbud.core.ui.components.muscleLabelEs
import com.fitbud.core.ui.components.quantizeRotaryWeight
import com.fitbud.core.ui.theme.MeridianDayExtendedColors
import com.fitbud.core.ui.theme.MeridianNightExtendedColors
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MeridianDesignSystemTest {
    @Test
    fun `rotary drum snaps positive and negative drag to half kg steps`() {
        val increased = quantizeRotaryWeight(baseValue = 28.0, dragPx = -36f, pxPerStep = 18f, stepSize = 0.5)
        assertEquals(29.0, increased, 0.0001)

        val decreased = quantizeRotaryWeight(baseValue = 28.0, dragPx = 27f, pxPerStep = 18f, stepSize = 0.5)
        assertEquals(27.0, decreased, 0.0001)
    }

    @Test
    fun `rotary drum clamps cleanly within valid bounds`() {
        val low = quantizeRotaryWeight(baseValue = 1.0, dragPx = 500f, pxPerStep = 18f, stepSize = 0.5)
        assertEquals(0.0, low, 0.0001)

        val high = quantizeRotaryWeight(baseValue = 499.0, dragPx = -500f, pxPerStep = 18f, stepSize = 1.0)
        assertEquals(500.0, high, 0.0001)
    }

    @Test
    fun `meridian core color pairs satisfy WCAG AA contrast`() {
        val day = MeridianDayExtendedColors
        val night = MeridianNightExtendedColors

        assertTrue(meridianContrastRatio(day.inkPrimary, day.surfaceParchment) >= 4.5)
        assertTrue(meridianContrastRatio(day.electricLichen, day.pineInk) >= 4.5)
        assertTrue(meridianContrastRatio(Color.White, day.glacierFjord) >= 4.5)
        assertTrue(meridianContrastRatio(night.inkPrimary, night.surfaceParchment) >= 4.5)
    }

    @Test
    fun `display labels localize enums to spanish without raw uppercase names`() {
        assertEquals("Fuerza", modalityLabelEs(WorkoutModality.STRENGTH.name))
        assertEquals("Remo", modalityLabelEs(WorkoutModality.ROWING.name))
        assertFalse(muscleLabelEs(MuscleGroup.UPPER_BACK).contains("_"))
        assertFalse(equipmentLabelEs(EquipmentType.CABLE).equals("CABLE"))
    }
}

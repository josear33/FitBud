package com.fitbud.core.domain.strength

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EquipmentInventoryTest {
    @Test
    fun `barbells plates bands and machines update immutably and sync plate inventory`() {
        val base = UserEquipmentInventory()
        assertTrue(base.barbells.isNotEmpty())
        assertTrue(base.bands.size >= 4)
        assertTrue(base.machines.isNotEmpty())

        val withBar = base.withAddedBarbell("Barra Hexagonal", 25.0)
        assertEquals(base.barbells.size + 1, withBar.barbells.size)
        assertEquals(25.0, withBar.barbells.last().weightKg)

        val toggledPlates = withBar.withToggledPlate(20.0)
        assertFalse(toggledPlates.availablePlatesKg.contains(20.0))
        val restoredPlates = toggledPlates.withToggledPlate(20.0)
        assertTrue(restoredPlates.availablePlatesKg.contains(20.0))
        val withExtraPlate = restoredPlates.withToggledPlate(25.0)
        assertTrue(withExtraPlate.availablePlatesKg.contains(25.0))

        val withBand = withExtraPlate.withAddedBand("Banda violeta", 20.0, 45.0)
        assertEquals(base.bands.size + 1, withBand.bands.size)
        assertTrue(withBand.bands.last().owned)

        val withMachine = withBand.withAddedMachine("Hip Thrust Machine", 180.0)
        assertEquals(base.machines.size + 1, withMachine.machines.size)
        assertEquals(180.0, withMachine.machines.last().maxWeightKg)

        val plateInv = withMachine.copy(defaultBarId = "missing").toPlateInventory()
        assertEquals(withMachine.barbells.first().barId, plateInv.defaultBarId)
        assertEquals(withMachine.availablePlatesKg, plateInv.availablePlatesKg)
    }
}

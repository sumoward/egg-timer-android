package com.sumoward.eggtimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipesTest {
    @Test
    fun everyPresetHasRecipesWithUniqueIds() {
        val ids = BOILED_EGG_RECIPES.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (preset in Preset.entries) {
            assertEquals(3, recipesFor(preset).size)
        }
    }

    @Test
    fun softRecipesStartWithButteredToastSoldiers() {
        val first = recipesFor(Preset.SOFT).first()
        assertTrue(first.title.contains("Soldiers"))
        assertTrue(first.ingredients.contains("butter", ignoreCase = true))
        assertTrue(first.steps.contains("toast", ignoreCase = true))
    }
}

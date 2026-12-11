package dev.herbert.gamez

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToggleRegistryTest {

    @Test
    fun toggleIds_areUniqueAndPresent() {
        val ids = ToggleRegistry.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.isNotEmpty())
        assertTrue(ToggleRegistry.all.all { it.title.isNotBlank() && it.desc.isNotBlank() })
    }

    @Test
    fun settingKeys_areNotSharedBetweenToggles() {
        // A shared key would corrupt snapshot/restore when toggles flip independently.
        val keys = ToggleRegistry.all.flatMap { def -> def.settings.map { "${it.ns}:${it.key}" to def.id } }
        val dupes = keys.groupBy { it.first }.filterValues { it.size > 1 }
        assertTrue("shared setting keys: $dupes", dupes.isEmpty())
    }

    @Test
    fun defaultOnIds_existInRegistry() {
        val ids = ToggleRegistry.all.map { it.id }.toSet()
        val defaults = ToggleRegistry.defaultOnIds()
        assertTrue(defaults.isNotEmpty())
        assertTrue(ids.containsAll(defaults))
    }

    @Test
    fun parsers_extractExpectedValues() {
        assertEquals(
            "standard",
            parseGameMode("jp.konami.pesam current mode: standard, available game modes: [standard,custom]"),
        )
        assertEquals("custom", parseGameMode("current mode: custom, available"))
        assertEquals(
            "0.8",
            parseCustomScaling("[Name:x Modes: {1=[Game Mode:1,Scaling:0.5,Use Angle:false,Fps:,Loading Boost Duration:-1], 4=[Game Mode:4,Scaling:0.8,Use Angle:false,Fps:120,Loading Boost Duration:-1]}]"),
        )
        assertEquals(
            "120",
            parseCustomFps("[Game Mode:4,Scaling:0.8,Use Angle:false,Fps:120,Loading Boost Duration:-1]"),
        )
        assertEquals("allow", parseAppOpMode("RUN_IN_BACKGROUND: allow"))
        assertEquals("default", parseAppOpMode("no mode mentioned"))
    }
}

package dev.herbert.gamez

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FpsParserTest {

    @Test
    fun duplicateLayerEntries_keepHighestFrameCount() {
        // TimeStats can list the same layer name several times: the live layer
        // plus stale entries with frozen totals. The live one has the largest
        // count and must not be overwritten by a later duplicate.
        val out = listOf(
            "SurfaceView[com.ea.gp.fifamobile/Activity]#82651|3246",
            "SurfaceView[com.ea.gp.fifamobile/Activity]#82651|978",
            "SurfaceView[com.ea.gp.fifamobile/Activity]#82643|172",
            "SurfaceView[com.ea.gp.fifamobile/Activity]#82651|1",
            "VRI-com.other/Activity#1|9999",
        ).joinToString("\n")

        val counts = parseLayerFrameCounts(out)

        assertEquals(3246L, counts["SurfaceView[com.ea.gp.fifamobile/Activity]#82651"])
        assertEquals(172L, counts["SurfaceView[com.ea.gp.fifamobile/Activity]#82643"])
        assertEquals(9999L, counts["VRI-com.other/Activity#1"])
    }

    @Test
    fun malformedLines_areIgnored() {
        val counts = parseLayerFrameCounts("no separator\na|notanumber\n|5\ngood|42\n")
        assertEquals(mapOf("good" to 42L), counts)
    }

    @Test
    fun emptyOutput_returnsEmptyMap() {
        assertTrue(parseLayerFrameCounts("").isEmpty())
    }
}

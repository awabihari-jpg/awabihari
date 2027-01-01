package app.ram.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals

/** The voice models only work if these match what they were trained on, so compare with the Python originals. */
class FeaturesTest {
    private val sweep = ShortArray(16000) { n -> round(8000 * sin(2 * PI * (200 + n / 16.0) * n / 16000) * sin(PI * n / 16000)).toInt().toShort() }

    @Test fun kaldiBands() {
        val g = Features.fbank(sweep)
        assertEquals(98, g.frames)
        assertEquals(-1.37472f, g[10, 20], 0.01f)
        assertEquals(1.80777f, g[50, 70], 0.01f)
        assertEquals(2.08418, g.data.map { abs(it) }.average(), 0.01)
    }

    @Test fun librosaBands() {
        val g = Features.mel(Features.level(sweep))
        assertEquals(101, g.frames)
        assertEquals(0.0358050f, g[10, 5], 0.0005f)
        assertEquals(0.0081320, g.data.average(), 0.0001)
    }
}

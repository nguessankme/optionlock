package ci.eoptions.optionlock.diagnostics

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RNF-01, recette QA-04. */
class LatencyStatsTest {

    @Test
    fun `percentiles par rang le plus proche`() {
        val values = (1L..100L).toList()
        val summary = LatencyStats.summarize(values.shuffled())!!
        assertEquals(100, summary.count)
        assertEquals(50L, summary.p50)
        assertEquals(95L, summary.p95)
        assertEquals(99L, summary.p99)
        assertEquals(100L, summary.max)
    }

    @Test
    fun `serie de 50 mesures`() {
        val values = (1L..50L).map { it * 10 }
        val summary = LatencyStats.summarize(values)!!
        assertEquals(250L, summary.p50)
        assertEquals(480L, summary.p95)
        assertEquals(500L, summary.p99)
    }

    @Test
    fun `serie vide`() {
        assertNull(LatencyStats.summarize(emptyList()))
    }

    @Test
    fun `enregistrement et relecture du fichier`() {
        val file = Files.createTempFile("latency", ".csv").toFile()
        val recorder = LatencyRecorder(file)
        recorder.record(LatencySample(1L, "com.whatsapp", 40L, 120L))
        recorder.record(LatencySample(2L, "com.whatsapp", 60L, 180L))
        assertEquals(listOf(120L, 180L), recorder.load().map { it.displayMs })
        recorder.clear()
        assertEquals(0, recorder.load().size)
    }

    @Test
    fun `seules les 500 dernieres mesures sont conservees`() {
        val file = Files.createTempFile("latency", ".csv").toFile()
        val recorder = LatencyRecorder(file)
        repeat(LatencyRecorder.MAX_SAMPLES + 20) { recorder.record(LatencySample(it.toLong(), "app", 1L, it.toLong())) }
        val loaded = recorder.load()
        assertEquals(LatencyRecorder.MAX_SAMPLES, loaded.size)
        assertEquals(20L, loaded.first().displayMs)
    }
}

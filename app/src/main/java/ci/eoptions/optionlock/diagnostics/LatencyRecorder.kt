package ci.eoptions.optionlock.diagnostics

import java.io.File
import kotlin.math.ceil

/**
 * Une mesure de latence d'interception (RNF-01, recette QA-04).
 * @property detectMs délai entre l'événement système et sa détection par le service.
 * @property displayMs délai entre l'événement système et la première image de l'écran de déverrouillage.
 */
data class LatencySample(
    val recordedAt: Long,
    val packageName: String,
    val detectMs: Long,
    val displayMs: Long,
)

/** Enregistre les mesures dans un fichier CSV local (500 dernières mesures). */
class LatencyRecorder(private val file: File) {

    @Synchronized
    fun record(sample: LatencySample) {
        val lines = readLines().takeLast(MAX_SAMPLES - 1) + sample.toCsv()
        file.writeText(lines.joinToString(separator = "\n", postfix = "\n"))
    }

    @Synchronized
    fun load(): List<LatencySample> = readLines().mapNotNull(::parse)

    @Synchronized
    fun clear() {
        file.delete()
    }

    fun toCsv(samples: List<LatencySample>): String =
        (listOf(HEADER) + samples.map { it.toCsv() }).joinToString("\n")

    private fun readLines(): List<String> =
        if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()

    private fun LatencySample.toCsv() = "$recordedAt;$packageName;$detectMs;$displayMs"

    private fun parse(line: String): LatencySample? {
        val parts = line.split(';')
        if (parts.size != 4) return null
        return LatencySample(
            recordedAt = parts[0].toLongOrNull() ?: return null,
            packageName = parts[1],
            detectMs = parts[2].toLongOrNull() ?: return null,
            displayMs = parts[3].toLongOrNull() ?: return null,
        )
    }

    companion object {
        const val MAX_SAMPLES = 500
        const val HEADER = "horodatage;application;detection_ms;affichage_ms"
    }
}

/** Synthèse statistique d'une série de latences. */
data class LatencySummary(val count: Int, val p50: Long, val p95: Long, val p99: Long, val max: Long)

object LatencyStats {

    /** Percentile par la méthode du rang le plus proche. */
    fun percentile(sorted: List<Long>, p: Double): Long {
        require(sorted.isNotEmpty()) { "Série vide" }
        require(p in 0.0..100.0) { "Percentile hors bornes" }
        val rank = ceil(p / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size)
        return sorted[rank - 1]
    }

    fun summarize(values: List<Long>): LatencySummary? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        return LatencySummary(
            count = sorted.size,
            p50 = percentile(sorted, 50.0),
            p95 = percentile(sorted, 95.0),
            p99 = percentile(sorted, 99.0),
            max = sorted.last(),
        )
    }
}

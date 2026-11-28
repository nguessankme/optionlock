package ci.eoptions.optionlock.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ci.eoptions.optionlock.AppContainer
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.diagnostics.LatencySample
import ci.eoptions.optionlock.diagnostics.LatencyStats
import ci.eoptions.optionlock.diagnostics.LatencySummary
import ci.eoptions.optionlock.recents.WindowEventLog
import ci.eoptions.optionlock.ui.theme.OlGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Mesures de latence d'interception (RNF-01, recette QA-04). */
@Composable
fun DiagnosticsScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var samples by remember { mutableStateOf<List<LatencySample>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    LaunchedEffect(refresh) {
        samples = withContext(Dispatchers.IO) { container.latency.load() }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(stringResource(R.string.diag_title), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.diag_intro), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))

        val detection = LatencyStats.summarize(samples.map { it.detectMs })
        val display = LatencyStats.summarize(samples.map { it.displayMs })
        if (detection == null || display == null) {
            Text(stringResource(R.string.diag_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(
                context.resources.getQuantityString(R.plurals.diag_samples, samples.size, samples.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.height(8.dp))
            StatsCard(stringResource(R.string.diag_display), display, withTargets = true)
            Spacer(Modifier.height(12.dp))
            StatsCard(stringResource(R.string.diag_detection), detection, withTargets = false)
            Spacer(Modifier.height(16.dp))

            val shareTitle = stringResource(R.string.diag_share_title)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    context.shareText(shareTitle, container.latency.toCsv(samples))
                }) { Text(stringResource(R.string.diag_share)) }
                OutlinedButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { container.latency.clear() }
                        refresh++
                    }
                }) { Text(stringResource(R.string.diag_reset)) }
            }
        }

        Spacer(Modifier.height(32.dp))
        WindowLogSection()
    }
}

/** Journal des fenêtres vues par le service d'accessibilité (option « Masquer les récentes »). */
@Composable
private fun WindowLogSection() {
    val context = LocalContext.current
    val entries by WindowEventLog.entries.collectAsStateWithLifecycle()

    Text(stringResource(R.string.diag_windows_title), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    Text(stringResource(R.string.diag_windows_intro), style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(12.dp))
    if (entries.isEmpty()) {
        Text(stringResource(R.string.diag_windows_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            entries.takeLast(12).asReversed().forEach { entry ->
                Text(
                    text = (if (entry.recents) "● " else "") + entry.packageName + " / " +
                        entry.className.substringAfterLast('.') +
                        (if (entry.texts.isNotBlank()) " — " + entry.texts else ""),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = if (entry.recents) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val shareTitle = stringResource(R.string.diag_windows_share_title)
    OutlinedButton(onClick = { context.shareText(shareTitle, WindowEventLog.toText(entries)) }) {
        Text(stringResource(R.string.diag_windows_share))
    }
}

private fun Context.shareText(title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, title)
        .putExtra(Intent.EXTRA_TEXT, text)
    runCatching { startActivity(Intent.createChooser(send, title)) }
}

@Composable
private fun StatsCard(title: String, summary: LatencySummary, withTargets: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            StatLine(stringResource(R.string.diag_p50), summary.p50, target = null)
            StatLine(
                stringResource(if (withTargets) R.string.diag_p95 else R.string.diag_p95_short),
                summary.p95,
                target = if (withTargets) 200L else null,
            )
            StatLine(
                stringResource(if (withTargets) R.string.diag_p99 else R.string.diag_p99_short),
                summary.p99,
                target = if (withTargets) 400L else null,
            )
            StatLine(stringResource(R.string.diag_max), summary.max, target = null)
        }
    }
}

@Composable
private fun StatLine(label: String, valueMs: Long, target: Long?) {
    val color = when {
        target == null -> MaterialTheme.colorScheme.onSurface
        valueMs <= target -> OlGreen
        else -> MaterialTheme.colorScheme.error
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.diag_ms, valueMs.toInt()), color = color, fontWeight = FontWeight.Bold)
    }
}

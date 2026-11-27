package ci.eoptions.optionlock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ci.eoptions.optionlock.R

private const val KEY_DELETE = "DEL"
private const val KEY_OK = "OK"

/**
 * Pavé de saisie du code PIN (4 à 6 chiffres). La saisie est effacée après chaque validation.
 * Le clavier aléatoire (RF-04) sera ajouté au sprint 2 via le paramètre [shuffle].
 */
@Composable
fun PinPad(
    title: String,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    message: String? = null,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onBackground,
    messageColor: Color = MaterialTheme.colorScheme.error,
    minLength: Int = 4,
    maxLength: Int = 6,
    shuffle: Boolean = false,
) {
    var pin by remember { mutableStateOf("") }
    val digits = remember(shuffle) {
        val base = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        if (shuffle) base.shuffled() else base
    }
    val rows = listOf(
        digits.subList(0, 3),
        digits.subList(3, 6),
        digits.subList(6, 9),
        listOf(KEY_DELETE, digits[9], KEY_OK),
    )
    val entered = stringResource(R.string.pin_digits_entered, pin.length)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = contentColor,
            textAlign = TextAlign.Center,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.semantics { contentDescription = entered },
        ) {
            repeat(maxLength) { index ->
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(if (index < pin.length) contentColor else contentColor.copy(alpha = 0.25f)),
                )
            }
        }
        Text(
            text = message.orEmpty(),
            color = messageColor,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                .heightIn(min = 40.dp),
        )
        Spacer(Modifier.height(8.dp))
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                row.forEach { key ->
                    PinKey(
                        key = key,
                        enabled = enabled,
                        contentColor = contentColor,
                        onClick = {
                            when (key) {
                                KEY_DELETE -> {
                                    pin = pin.dropLast(1)
                                }
                                KEY_OK -> {
                                    if (pin.length >= minLength) {
                                        val submitted = pin
                                        pin = ""
                                        onSubmit(submitted)
                                    }
                                }
                                else -> {
                                    if (pin.length < maxLength) pin += key
                                }
                            }
                            Unit
                        },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun PinKey(key: String, enabled: Boolean, contentColor: Color, onClick: () -> Unit) {
    val label = when (key) {
        KEY_DELETE -> "⌫"
        KEY_OK -> stringResource(R.string.pin_ok)
        else -> key
    }
    val description = if (key == KEY_DELETE) stringResource(R.string.pin_delete) else label
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(contentColor.copy(alpha = if (key == KEY_DELETE || key == KEY_OK) 0f else 0.08f))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Text(
            text = label,
            color = contentColor.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = if (key == KEY_OK) 18.sp else 26.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

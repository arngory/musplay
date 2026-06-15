package my.polik.musplay.presentation.components

import android.app.RemoteInput
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.input.RemoteInputIntentHelper
import my.polik.musplay.R

/**
 * Text input on the watch: the system RemoteInput (on Wear it offers a
 * voice/keyboard choice) + our own text field as a fallback for firmwares
 * without a RemoteInput activity (Huawei/Harmony). The pencil button launches
 * the system input, a tap on the field brings up the IME, the check confirms.
 */
@Composable
fun TextInputScreen(
    title: String,
    onDone: (String) -> Unit,
    onBack: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    var text by remember { mutableStateOf("") }

    val remoteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val entered = result.data
            ?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(REMOTE_INPUT_KEY) }
            ?.toString()
        if (!entered.isNullOrBlank()) {
            onDone(entered)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = screenWidth * 0.105f, vertical = screenWidth * 0.035f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(screenWidth * 0.04f, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = screenWidth * 0.07f)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Center),
                textAlign = TextAlign.Center
            )
        }

        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceContainer,
                    RoundedCornerShape(percent = 50)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(screenWidth * 0.04f)) {
            IconButton(onClick = {
                val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
                RemoteInputIntentHelper.putRemoteInputsExtra(
                    intent,
                    listOf(
                        RemoteInput.Builder(REMOTE_INPUT_KEY).setLabel(title).build()
                    )
                )
                // No system RemoteInput activity — the field above remains.
                runCatching { remoteLauncher.launch(intent) }
            }) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.input_system),
                    modifier = Modifier.size(screenWidth * 0.09f)
                )
            }
            IconButton(onClick = { if (text.isNotBlank()) onDone(text) }) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = stringResource(R.string.input_done),
                    modifier = Modifier.size(screenWidth * 0.09f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private const val REMOTE_INPUT_KEY = "musplay_text_input"

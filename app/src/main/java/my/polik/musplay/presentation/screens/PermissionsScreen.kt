package my.polik.musplay.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import my.polik.musplay.presentation.MainActivityHolder
import my.polik.musplay.repository.MusicRepository
import androidx.compose.ui.res.stringResource
import my.polik.musplay.R

@Composable
fun PermissionsScreen(
    repository: MusicRepository,
    onGranted: () -> Unit,
    onBack: () -> Unit
) {
    val rationaleText = stringResource(R.string.permissions_rationale)
    val deniedText = stringResource(R.string.permission_denied)
    var statusText by remember { mutableStateOf(rationaleText) }

    AppScaffold {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.permissions_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val activity = MainActivityHolder.activity
                    // Prefer the SAF folder picker - it's the more scoped option
                    // where a file manager is available (e.g. on Huawei/HarmonyOS).
                    activity.launchFolderPicker(
                        onFolderSelected = { uri ->
                            if (uri != null) {
                                repository.setFolder(uri)
                                onGranted()
                            }
                        },
                        onPickerUnavailable = {
                            // No file manager (common on Wear OS) - fall back to
                            // a plain "give access to audio" permission.
                            activity.requestAudioPermission { granted ->
                                if (granted) {
                                    repository.setUseMediaStore(true)
                                    onGranted()
                                } else {
                                    statusText = deniedText
                                }
                            }
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth(0.8f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.grant_access)) }
            }
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(0.8f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.back)) }
            }
        }
    }
}

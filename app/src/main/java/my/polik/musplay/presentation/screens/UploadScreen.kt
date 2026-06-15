package my.polik.musplay.presentation.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import my.polik.musplay.R
import my.polik.musplay.presentation.components.LiquidBackground
import my.polik.musplay.service.MusicUploadServer
import my.polik.musplay.ui.viewmodel.PlayerViewModel
import java.net.Inet4Address

/**
 * "Receive music" — receiving files over Wi-Fi. While the screen is open: the
 * HTTP server is alive and the screen stays on (keepScreenOn — the watch won't
 * sleep mid-transfer). Works only on the local network: without Wi-Fi a
 * placeholder is shown, no tunnels/NAT traversal.
 */
@Composable
fun UploadScreen(
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onFilesReceived: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val playbackState by playerViewModel.playbackState.collectAsState()

    val wifiIp = remember { wifiIpAddress(context) }
    var server by remember { mutableStateOf<MusicUploadServer?>(null) }
    var serverError by remember { mutableStateOf(false) }

    DisposableEffect(wifiIp) {
        view.keepScreenOn = true
        if (wifiIp != null) {
            server = runCatching {
                MusicUploadServer(context.applicationContext).also { it.start() }
            }.onFailure { serverError = true }.getOrNull()
        }
        onDispose {
            view.keepScreenOn = false
            val received = (server?.receivedCount?.value ?: 0) > 0
            server?.stop()
            server = null
            // Received files are already in MediaStore — just pull them into the library.
            if (received) onFilesReceived()
        }
    }

    val receivedCount by (server?.receivedCount
        ?: remember { kotlinx.coroutines.flow.MutableStateFlow(0) }).collectAsState()

    AppScaffold {
        LiquidBackground(
            colors = playbackState.backgroundColors,
            isPlaying = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = screenWidth * 0.105f, vertical = screenWidth * 0.035f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(screenWidth * 0.035f, Alignment.CenterVertically)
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
                        text = stringResource(R.string.wifi_upload),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                when {
                    wifiIp == null -> Text(
                        text = stringResource(R.string.wifi_no_network),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    serverError -> Text(
                        text = stringResource(R.string.wifi_server_error),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    else -> {
                        Text(
                            text = stringResource(R.string.wifi_upload_hint),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "http://$wifiIp:${MusicUploadServer.PORT}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.wifi_upload_received, receivedCount),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/** The active Wi-Fi network's IPv4 address, or null if the watch isn't on Wi-Fi. */
private fun wifiIpAddress(context: Context): String? {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return null
    val caps = cm.getNetworkCapabilities(network) ?: return null
    if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
    val props: LinkProperties = cm.getLinkProperties(network) ?: return null
    return props.linkAddresses
        .map { it.address }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { !it.isLoopbackAddress }
        ?.hostAddress
}

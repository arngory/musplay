package my.polik.musplay.presentation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import my.polik.musplay.presentation.navigation.MusplayNavHost
import my.polik.musplay.presentation.theme.MusplayTheme
import my.polik.musplay.repository.MusicRepository

class MainActivity : ComponentActivity() {
    private val repository by lazy { MusicRepository.getInstance(applicationContext) }

    private var pendingFolderCallback: ((Uri?) -> Unit)? = null
    private var pendingPermissionCallback: ((Boolean) -> Unit)? = null
    private var pendingDeleteCallback: ((Boolean) -> Unit)? = null

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        pendingFolderCallback?.invoke(uri)
        pendingFolderCallback = null
    }

    private val deleteRequestLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        pendingDeleteCallback?.invoke(result.resultCode == Activity.RESULT_OK)
        pendingDeleteCallback = null
    }

    /**
     * The system's media-file delete confirmation
     * ([android.provider.MediaStore.createDeleteRequest]): on API 30+, files
     * not owned by the app (e.g. pushed via adb push) can only be deleted
     * this way.
     */
    fun launchDeleteRequest(intentSender: android.content.IntentSender, onResult: (Boolean) -> Unit) {
        pendingDeleteCallback = onResult
        deleteRequestLauncher.launch(
            androidx.activity.result.IntentSenderRequest.Builder(intentSender).build()
        )
    }

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        pendingPermissionCallback?.invoke(granted)
        pendingPermissionCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        MainActivityHolder.activity = this
        setContent {
            MusplayTheme {
                MusplayNavHost(repository)
            }
        }
    }

    /**
     * Launches the SAF folder picker. Many Wear OS images don't ship a
     * DocumentsUI handler for ACTION_OPEN_DOCUMENT_TREE, so this falls back
     * to [onPickerUnavailable] if no app can handle the intent.
     */
    fun launchFolderPicker(onFolderSelected: (Uri?) -> Unit, onPickerUnavailable: () -> Unit) {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try {
            pendingFolderCallback = onFolderSelected
            folderPickerLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            pendingFolderCallback = null
            onPickerUnavailable()
        }
    }

    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }

    /**
     * Requests permission to read audio from shared storage, used as a
     * fallback when no folder picker is available (e.g. on Wear OS).
     */
    fun requestAudioPermission(onResult: (Boolean) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            onResult(true)
            return
        }
        pendingPermissionCallback = onResult
        audioPermissionLauncher.launch(audioPermission)
    }
}

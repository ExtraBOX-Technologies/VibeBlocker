package tech.extrabox.vibeblocker

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.telephony.TelephonyManager
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import tech.extrabox.vibeblocker.list.FileListStore
import tech.extrabox.vibeblocker.list.ListRepository
import tech.extrabox.vibeblocker.screening.PhoneNumbers
import tech.extrabox.vibeblocker.screening.ScreeningLog
import tech.extrabox.vibeblocker.storage.CallLogReader
import tech.extrabox.vibeblocker.storage.FolderListStore
import tech.extrabox.vibeblocker.ui.BlockNotifier

class VibeBlockerApp : Application() {

    // Everything the app keeps is in device-protected storage, which Android opens at boot rather
    // than at the first unlock, so calls are screened right after a restart. The phone's hardware
    // key still encrypts it; only the extra layer from the PIN is missing.
    private val storage: Context by lazy { createDeviceProtectedStorageContext() }

    internal val settings: SharedPreferences by lazy {
        storage.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE)
    }

    internal val repository: ListRepository by lazy {
        ListRepository(
            local = FileListStore(File(storage.filesDir, LOCAL_LIST_FILE)),
            sharedStore = ::folderStore,
        )
    }

    internal val screeningLog: ScreeningLog by lazy {
        ScreeningLog(File(storage.filesDir, LOG_FILE))
    }

    internal val blockNotifier: BlockNotifier by lazy { BlockNotifier(this) }

    internal val phoneNumbers: PhoneNumbers by lazy {
        PhoneNumbers(getSystemService(TelephonyManager::class.java))
    }

    internal val callLog: CallLogReader by lazy {
        CallLogReader(context = this, phoneNumbers = phoneNumbers)
    }

    /** One thread for all list and file work, so writes never interleave. */
    internal val background: ExecutorService = Executors.newSingleThreadExecutor()

    internal var folderUri: Uri?
        get() = settings.getString(KEY_FOLDER_URI, null)?.let(Uri::parse)
        set(value) = settings.edit().putString(KEY_FOLDER_URI, value?.toString()).apply()

    /** The main switch. Off, every call rings, whatever the list says. */
    internal var screeningOn: Boolean
        get() = settings.getBoolean(KEY_SCREENING_ON, true)
        set(value) = settings.edit().putBoolean(KEY_SCREENING_ON, value).apply()

    internal var silenceUnknownCallers: Boolean
        get() = settings.getBoolean(KEY_SILENCE_UNKNOWN, false)
        set(value) = settings.edit().putBoolean(KEY_SILENCE_UNKNOWN, value).apply()

    internal fun folderStore(): FolderListStore? {
        return folderUri?.let { FolderListStore(resolver = contentResolver, treeUri = it) }
    }

    companion object {
        private const val SETTINGS_FILE = "settings"
        private const val KEY_FOLDER_URI = "folder_uri"
        private const val KEY_SCREENING_ON = "screening_on"
        private const val KEY_SILENCE_UNKNOWN = "silence_unknown_callers"
        private const val LOCAL_LIST_FILE = "list.txt"
        private const val LOG_FILE = "screening-log.tsv"

        internal fun from(context: Context): VibeBlockerApp {
            return context.applicationContext as VibeBlockerApp
        }
    }
}

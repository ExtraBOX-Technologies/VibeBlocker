package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import tech.extrabox.vibeblocker.R
import tech.extrabox.vibeblocker.VibeBlockerApp
import tech.extrabox.vibeblocker.list.SyncStatus

/** What changes rarely: unknown callers, notifications, and the folder the list file is kept in. */
class SettingsActivity : Activity() {

    private val app: VibeBlockerApp
        get() = VibeBlockerApp.from(this)

    private lateinit var silenceUnknown: Switch
    private lateinit var notificationsStatus: TextView
    private lateinit var folderStatus: TextView
    private lateinit var pickFolder: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        silenceUnknown = findViewById(R.id.silence_unknown)
        notificationsStatus = findViewById(R.id.notifications_status)
        folderStatus = findViewById(R.id.folder_status)
        pickFolder = findViewById(R.id.pick_folder)

        findViewById<Button>(R.id.notification_settings).setOnClickListener {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            startActivity(intent)
        }
        pickFolder.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQUEST_FOLDER)
        }
    }

    override fun onResume() {
        super.onResume()
        silenceUnknown.setOnCheckedChangeListener(null)
        silenceUnknown.isChecked = app.silenceUnknownCallers && hasContactsPermission()
        silenceUnknown.setOnCheckedChangeListener { _, isChecked ->
            onSilenceUnknownChanged(isChecked)
        }
        notificationsStatus.setText(
            when {
                app.blockNotifier.isShowing() -> R.string.notifications_on
                else -> R.string.notifications_off
            },
        )
        syncAndShowFolder()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data.takeIf { resultCode == RESULT_OK }
        if (requestCode == REQUEST_FOLDER) {
            uri?.let(::useFolder)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CONTACTS) {
            val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
            app.silenceUnknownCallers = granted
            silenceUnknown.isChecked = granted
            if (!granted) {
                Toast.makeText(this, R.string.contacts_needed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun onSilenceUnknownChanged(isChecked: Boolean) {
        when {
            !isChecked -> app.silenceUnknownCallers = false
            hasContactsPermission() -> app.silenceUnknownCallers = true
            else -> requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), REQUEST_CONTACTS)
        }
    }

    private fun hasContactsPermission(): Boolean {
        val permission = checkSelfPermission(Manifest.permission.READ_CONTACTS)
        return permission == PackageManager.PERMISSION_GRANTED
    }

    private fun syncAndShowFolder() {
        app.background.execute {
            val status = app.repository.sync()
            val folderName = app.folderStore()?.let { store ->
                runCatching { store.folderName() }.getOrNull()
            }
            runOnUiThread { showFolder(status = status, folderName = folderName) }
        }
    }

    private fun showFolder(status: SyncStatus, folderName: String?) {
        val name = folderName ?: getString(R.string.folder_unnamed)
        folderStatus.text = when (status) {
            SyncStatus.NO_FOLDER -> getString(R.string.folder_none)
            SyncStatus.SYNCED -> getString(R.string.folder_synced, name)
            SyncStatus.FOLDER_UNAVAILABLE -> getString(R.string.folder_unavailable, name)
        }
        pickFolder.setText(
            when (status) {
                SyncStatus.NO_FOLDER -> R.string.pick_folder
                else -> R.string.change_folder
            },
        )
    }

    private fun useFolder(treeUri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        contentResolver.takePersistableUriPermission(treeUri, flags)
        app.folderUri
            ?.takeIf { it != treeUri }
            ?.let { old ->
                runCatching { contentResolver.releasePersistableUriPermission(old, flags) }
            }
        app.folderUri = treeUri
        syncAndShowFolder()
    }

    companion object {
        private const val REQUEST_FOLDER = 1
        private const val REQUEST_CONTACTS = 2
    }
}

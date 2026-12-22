package tech.extrabox.vibeblocker.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import tech.extrabox.vibeblocker.R

@Composable
internal fun AppRoot(model: AppViewModel) {
    val saved = rememberSaveableStateHolder()
    var isAdding by rememberSaveable { mutableStateOf(false) }
    AskAtStart()
    BackHandler(enabled = model.tab != Tab.CALLS) { model.tab = Tab.CALLS }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = model.tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen",
        ) { tab ->
            saved.SaveableStateProvider(tab.name) {
                when (tab) {
                    Tab.CALLS -> CallsScreen(model, onAdd = { isAdding = true })
                    Tab.LIST -> ListScreen(model, onAdd = { isAdding = true })
                    Tab.SETTINGS -> SettingsScreen(model)
                }
            }
        }
        TopFade()
        TabBar(model, Modifier.align(Alignment.BottomCenter))
    }
    if (isAdding) {
        AddNumberDialog(model, onClose = { isAdding = false })
    }
}

/** Asks once per launch for what the main screen and its notifications need. */
@Composable
private fun AskAtStart() {
    val context = LocalContext.current
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {}
    LaunchedEffect(Unit) {
        val wanted = buildList {
            add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val missing = wanted.filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (!hasAsked && missing.isNotEmpty()) {
            launcher.launch(missing.toTypedArray())
        }
        hasAsked = true
    }
}

@Composable
private fun TabBar(model: AppViewModel, modifier: Modifier = Modifier) {
    Surface(
        modifier.navigationBarsPadding().padding(bottom = 14.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 10.dp,
    ) {
        Row(Modifier.padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TabButton(model, Tab.CALLS, Icons.Rounded.Call, R.string.tab_calls)
            TabButton(
                model,
                Tab.LIST,
                Icons.AutoMirrored.Rounded.FormatListBulleted,
                R.string.list_title,
            )
            TabButton(model, Tab.SETTINGS, Icons.Rounded.Settings, R.string.settings_title)
        }
    }
}

@Composable
private fun TabButton(model: AppViewModel, tab: Tab, icon: ImageVector, label: Int) {
    val isChosen = model.tab == tab
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        if (isChosen) colors.primary else Color.Transparent,
        label = "tab",
    )
    val content = if (isChosen) colors.onPrimary else colors.onSurfaceVariant
    val name = stringResource(label)
    Row(
        Modifier
            .clip(CircleShape)
            .background(background)
            .selectable(selected = isChosen, role = Role.Tab) { model.tab = tab }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, if (isChosen) null else name, Modifier.size(22.dp), content)
        AnimatedVisibility(isChosen) {
            Text(
                name,
                color = content,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

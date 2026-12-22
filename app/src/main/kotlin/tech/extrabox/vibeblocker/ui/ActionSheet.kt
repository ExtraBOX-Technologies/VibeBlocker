package tech.extrabox.vibeblocker.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** What can be done with a number, sliding up from the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(
    title: String,
    detail: String,
    onClose: () -> Unit,
    actions: @Composable () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(bottom = 22.dp)) {
            Text(
                title,
                Modifier.padding(horizontal = 18.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            Detail(detail, Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp))
            actions()
        }
    }
}

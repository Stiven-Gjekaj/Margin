package io.github.stivengjekaj.margin.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stivengjekaj.margin.core.theme.Margin
import io.github.stivengjekaj.margin.core.ui.AppIcon
import io.github.stivengjekaj.margin.core.ui.ConfirmDialog
import io.github.stivengjekaj.margin.core.ui.MarginCard
import io.github.stivengjekaj.margin.core.ui.SectionHeader
import java.time.LocalDate

/** The rows that save and restore the backup file. */
@Composable
internal fun BackupRows(vm: SettingsViewModel) {
    val pending by vm.pendingRestore.collectAsStateWithLifecycle()
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) vm.exportBackup(uri) }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.pickRestore(uri) }
    NavRow(stringResource(R.string.bk_save), stringResource(R.string.bk_save_sub), AppIcon.Backup) { saver.launch("margin-backup-${LocalDate.now()}.json") }
    NavRow(stringResource(R.string.bk_restore), stringResource(R.string.bk_restore_sub), AppIcon.Restore) {
        opener.launch(arrayOf("application/json", "text/plain", "*/*"))
    }
    if (pending != null) {
        ConfirmDialog(
            title = stringResource(R.string.bk_restore),
            message = stringResource(R.string.bk_restore_confirm),
            confirmLabel = stringResource(R.string.bk_restore_go),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = vm::confirmRestore,
            onDismiss = vm::cancelRestore
        )
    }
}

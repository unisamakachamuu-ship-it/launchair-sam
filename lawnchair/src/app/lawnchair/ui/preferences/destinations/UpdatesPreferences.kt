package app.lawnchair.ui.preferences.destinations

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.about.ChangesDialog
import app.lawnchair.ui.preferences.about.NightlyBuildsRepository
import app.lawnchair.ui.preferences.about.UpdateSection
import app.lawnchair.ui.preferences.about.UpdateState
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.theme.preferenceGroupColor
import com.android.launcher3.BuildConfig
import com.android.launcher3.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs2 = preferenceManager2()
    val repository = remember(context) { NightlyBuildsRepository.getInstance(context) }
    val updateState by repository.updateState.collectAsStateWithLifecycle()

    val autoUpdateAdapter = prefs2.autoUpdateSam.getAdapter()
    val autoDownloadAdapter = prefs2.autoDownloadSamUpdate.getAdapter()

    val sheetState = rememberModalBottomSheetState(true)
    var openChangesSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(autoUpdateAdapter.state.value, autoDownloadAdapter.state.value) {
        if (autoUpdateAdapter.state.value) {
            repository.checkForUpdateIfStale(
                autoDownloadIfAvailable = autoDownloadAdapter.state.value,
            )
        }
    }

    if (openChangesSheet) {
        val current = updateState
        if (current is UpdateState.Available) {
            ChangesDialog(
                changelogState = current.changelogState,
                onDismiss = {
                    scope.launch {
                        sheetState.hide()
                    }.invokeOnCompletion {
                        openChangesSheet = false
                    }
                },
                onDownload = {
                    repository.downloadUpdate(autoInstallWhenReady = true)
                },
                sheetState = sheetState,
            )
        }
    }

    PreferenceLayout(
        label = stringResource(id = R.string.updates_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup {
            Surface(
                color = preferenceGroupColor(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(id = R.string.derived_app_name),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${BuildConfig.VERSION_DISPLAY_NAME} (${BuildConfig.COMMIT_HASH})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    UpdateSection(
                        updateState = updateState,
                        onViewChanges = { openChangesSheet = true },
                        onInstall = { file -> repository.installUpdate(file) },
                        onForceInstall = { file -> repository.installUpdate(file, forceInstall = true) },
                        onDismissMajorUpdate = { file -> repository.resetToDownloaded(file) },
                    )
                    when (updateState) {
                        is UpdateState.Available -> {
                            OutlinedButton(
                                onClick = { openChangesSheet = true },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(text = stringResource(id = R.string.updates_view_changes))
                            }
                        }

                        is UpdateState.Failed -> {
                            Button(
                                onClick = {
                                    repository.checkForUpdate(
                                        autoDownloadIfAvailable = autoDownloadAdapter.state.value,
                                    )
                                },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(text = stringResource(id = R.string.updates_retry))
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.updater)) {
            SwitchPreference(
                adapter = autoUpdateAdapter,
                label = stringResource(id = R.string.updates_auto_check_label),
                description = stringResource(id = R.string.updates_auto_check_description),
            )
            ExpandAndShrink(visible = autoUpdateAdapter.state.value) {
                SwitchPreference(
                    adapter = autoDownloadAdapter,
                    label = stringResource(id = R.string.updates_auto_download_label),
                    description = stringResource(id = R.string.updates_auto_download_description),
                )
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.updates_source_repo)) {
            ClickablePreference(
                label = stringResource(id = R.string.updates_check_now),
                subtitle = "${NightlyBuildsRepository.SAM_REPO_OWNER}/${NightlyBuildsRepository.SAM_REPO_NAME}",
                onClick = {
                    repository.checkForUpdate(
                        autoDownloadIfAvailable = autoDownloadAdapter.state.value,
                    )
                },
            )
            ClickablePreference(
                label = stringResource(id = R.string.updates_open_github_releases),
                subtitle = NightlyBuildsRepository.SAM_RELEASES_URL,
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        NightlyBuildsRepository.SAM_RELEASES_URL.toUri(),
                    )
                    context.startActivity(intent)
                },
            )
        }
    }
}

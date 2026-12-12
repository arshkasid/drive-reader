package app.drivereader.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.drivereader.R
import app.drivereader.core.ReadMode
import app.drivereader.core.Settings
import app.drivereader.ui.components.DriveReaderTopBar

/** UI label for a read mode: FULL = Read, ANNOUNCE = Announce, SILENT = Mute. */
fun ReadMode.labelRes(): Int = when (this) {
    ReadMode.FULL -> R.string.ui_mode_read
    ReadMode.ANNOUNCE -> R.string.ui_mode_announce
    ReadMode.SILENT -> R.string.ui_mode_mute
}

/** Stateful Apps screen. */
@Composable
fun AppsRoute(onBack: () -> Unit, viewModel: AppsViewModel = viewModel()) {
    val context = LocalContext.current
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    // Recompose rows whenever any setting is written (for example from another screen).
    val settingsVersion by Settings.changes.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    // Sort once per load, so rows do not jump around while the user changes modes.
    val sorted = remember(apps) { apps?.let { list -> AppList.sort(list) { Settings.mode(context, it) } } }
    val visible = remember(sorted, query) { sorted?.let { AppList.filter(it, query) } }

    AppsScreen(
        apps = visible,
        query = query,
        onQueryChange = { query = it },
        modeOf = { pkg -> Settings.mode(context, pkg) },
        settingsVersion = settingsVersion,
        onModeChange = { pkg, mode -> Settings.setMode(context, pkg, mode) },
        loadIcon = viewModel::loadIcon,
        onBack = onBack,
    )
}

/**
 * Stateless Apps screen.
 *
 * @param apps apps to show in order, or null while loading
 * @param settingsVersion bumps when settings change, so [modeOf] is read again
 */
@Composable
fun AppsScreen(
    apps: List<LaunchableApp>?,
    query: String,
    onQueryChange: (String) -> Unit,
    modeOf: (String) -> ReadMode,
    settingsVersion: Int,
    onModeChange: (String, ReadMode) -> Unit,
    loadIcon: suspend (String, Int) -> ImageBitmap?,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = { DriveReaderTopBar(title = stringResource(R.string.ui_apps_title), onBack = onBack) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.ui_apps_search)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.ui_apps_search_clear))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            when {
                apps == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    item(key = "header") {
                        Text(
                            stringResource(R.string.ui_apps_intro),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (apps.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(if (query.isBlank()) R.string.ui_apps_none else R.string.ui_apps_no_match),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    items(apps, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            mode = remember(app.packageName, settingsVersion) { modeOf(app.packageName) },
                            onModeChange = { onModeChange(app.packageName, it) },
                            loadIcon = loadIcon,
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRow(
    app: LaunchableApp,
    mode: ReadMode,
    onModeChange: (ReadMode) -> Unit,
    loadIcon: suspend (String, Int) -> ImageBitmap?,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.packageName, loadIcon)
            Spacer(Modifier.width(16.dp))
            Text(
                app.label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(8.dp))
        val modes = ReadMode.entries
        // Full row width (not indented under the name) so all three labels fit on narrow phones.
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, option ->
                val label = stringResource(option.labelRes())
                val description = stringResource(R.string.ui_apps_mode_description, label, app.label)
                SegmentedButton(
                    selected = option == mode,
                    onClick = { onModeChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    // No check mark: it does not fit three labels on a narrow phone, and the
                    // selected segment is already filled.
                    icon = {},
                    modifier = Modifier.semantics { contentDescription = description },
                ) {
                    Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AppIcon(packageName: String, loadIcon: suspend (String, Int) -> ImageBitmap?) {
    val sizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, packageName, sizePx) {
        value = loadIcon(packageName, sizePx)
    }
    val image = bitmap
    if (image != null) {
        Image(bitmap = image, contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Box(
            Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
        )
    }
}

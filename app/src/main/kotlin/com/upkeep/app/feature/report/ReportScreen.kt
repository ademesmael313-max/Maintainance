package com.upkeep.app.feature.report

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.report.HandoverOptions
import kotlinx.coroutines.launch

/**
 * Choose what goes into the handover PDF, then create it.
 *
 * The five switches are the whole of the decision: the report is a summary of rows the app
 * already has, so there is nothing else to configure and nothing to lose — the switches affect
 * the document, never the data.
 */
@Composable
fun ReportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReportViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val chooserTitle = stringResource(R.string.report_chooser)
    val failureMessage = stringResource(R.string.report_failed)
    val noHandler = stringResource(R.string.break_no_handler)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReportEvent.Ready -> {
                    val ok = context.sharePdf(event.uri, chooserTitle)
                    if (!ok) scope.launch { snackbarHostState.showSnackbar(noHandler) }
                }
            }
        }
    }

    LaunchedEffect(uiState.buildFailed) {
        if (uiState.buildFailed) snackbarHostState.showSnackbar(failureMessage)
    }

    UpkeepScreenScaffold(
        title = stringResource(R.string.report_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError -> UpkeepErrorState(modifier = contentModifier)

            else -> Column(
                modifier = contentModifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = UpkeepSpacing.lg)
                    .padding(bottom = UpkeepSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
            ) {
                Text(
                    text = stringResource(R.string.report_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.report_summary,
                        uiState.itemCount,
                        uiState.roomCount,
                        uiState.documentCount,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )

                OptionCard(options = uiState.options, viewModel = viewModel)

                if (uiState.isEmpty) {
                    Text(
                        text = stringResource(R.string.report_nothing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = viewModel::build,
                    enabled = !uiState.isBuilding && !uiState.isEmpty,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (uiState.isBuilding) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = UpkeepSpacing.sm),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(text = stringResource(R.string.report_building))
                    } else {
                        Text(text = stringResource(R.string.report_build))
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionCard(options: HandoverOptions, viewModel: ReportViewModel) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(UpkeepSpacing.sm)) {
            OptionRow(
                label = stringResource(R.string.report_include_serials),
                checked = options.includeSerials,
                onCheckedChange = viewModel::setIncludeSerials,
            )
            OptionRow(
                label = stringResource(R.string.report_include_tasks),
                checked = options.includeTasks,
                onCheckedChange = viewModel::setIncludeTasks,
            )
            OptionRow(
                label = stringResource(R.string.report_include_money),
                checked = options.includeMoney,
                onCheckedChange = viewModel::setIncludeMoney,
            )
            OptionRow(
                label = stringResource(R.string.report_include_documents),
                checked = options.includeDocuments,
                onCheckedChange = viewModel::setIncludeDocuments,
            )
            OptionRow(
                label = stringResource(R.string.report_include_contacts),
                checked = options.includeContacts,
                onCheckedChange = viewModel::setIncludeContacts,
            )
        }
    }
}

@Composable
private fun OptionRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = UpkeepSpacing.sm,
                    vertical = UpkeepSpacing.sm,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

/** Hands the PDF to whatever the user picks. A read grant for this one URI and no more. */
private fun Context.sharePdf(uri: Uri, chooserTitle: String): Boolean = runCatching {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    startActivity(Intent.createChooser(send, chooserTitle))
    true
}.getOrDefault(false)

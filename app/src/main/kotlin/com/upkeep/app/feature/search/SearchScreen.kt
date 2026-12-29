package com.upkeep.app.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upkeep.app.R
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.search.SearchHit
import com.upkeep.app.core.model.search.SearchKind
import com.upkeep.app.core.model.search.SnippetFormatter

/**
 * One search box for everything the app knows: the things, their tasks and serial numbers, and
 * every word recognised on a receipt.
 *
 * The snippet keeps the surrounding words — "…TOTAL **[battery]** 12.50…" — because a match on
 * its own rarely tells you which receipt it came from.
 */
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenDocument: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        // After composition; a missing focus target must not crash the screen.
        runCatching { focusRequester.requestFocus() }
    }

    UpkeepScreenScaffold(
        title = stringResource(R.string.search_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text(text = stringResource(R.string.search_placeholder)) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = UpkeepIcons.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = viewModel::clear) {
                            Icon(
                                imageVector = UpkeepIcons.Close,
                                contentDescription = stringResource(R.string.search_clear),
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = UpkeepSpacing.lg, vertical = UpkeepSpacing.sm)
                    .focusRequester(focusRequester),
            )

            if (uiState.isSearching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            when {
                uiState.tooShort -> SearchMessage(
                    title = stringResource(R.string.search_hint),
                    message = stringResource(R.string.search_empty_message),
                )

                uiState.hasError -> SearchMessage(title = stringResource(R.string.search_error))

                uiState.isEmpty -> SearchMessage(
                    title = stringResource(R.string.search_empty_title),
                    message = stringResource(R.string.search_empty_message),
                )

                else -> SearchResults(
                    results = uiState.results,
                    onOpenItem = onOpenItem,
                    onOpenTask = onOpenTask,
                    onOpenDocument = onOpenDocument,
                )
            }
        }
    }
}

@Composable
private fun SearchMessage(title: String, message: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(UpkeepSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchResults(
    results: List<SearchHit>,
    onOpenItem: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenDocument: (Long) -> Unit,
) {
    val grouped = results.groupBy { hit -> hit.kind }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        SearchKind.entries.forEach { kind ->
            val hits = grouped[kind].orEmpty()
            if (hits.isEmpty()) return@forEach

            item(key = "header-${kind.name}") {
                Text(
                    text = stringResource(kind.headerRes()),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(
                        start = UpkeepSpacing.lg,
                        end = UpkeepSpacing.lg,
                        top = UpkeepSpacing.md,
                        bottom = UpkeepSpacing.xs,
                    ),
                )
            }

            items(items = hits, key = { hit -> "${hit.kind.name}-${hit.refId}" }) { hit ->
                ResultRow(
                    hit = hit,
                    onClick = {
                        when (hit.kind) {
                            SearchKind.ITEM -> onOpenItem(hit.refId)
                            SearchKind.TASK -> onOpenTask(hit.refId)
                            SearchKind.DOCUMENT -> onOpenDocument(hit.refId)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ResultRow(hit: SearchHit, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(
                text = hit.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            val snippet = highlight(hit.snippet)
            if (snippet.text.isNotBlank()) {
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (hit.context != null) {
                Text(
                    text = hit.context,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        leadingContent = {
            Icon(
                imageVector = when (hit.kind) {
                    SearchKind.ITEM -> UpkeepIcons.Item
                    SearchKind.TASK -> UpkeepIcons.Clock
                    SearchKind.DOCUMENT -> UpkeepIcons.File
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick),
    )
}

/** Snippet markers become weight, not brackets: the matched words are the point. */
@Composable
private fun highlight(snippet: String?): AnnotatedString {
    val parts = SnippetFormatter.parse(snippet)
    if (parts.isEmpty()) return AnnotatedString(SnippetFormatter.plain(snippet))
    val accent = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        parts.forEach { part ->
            if (part.highlighted) {
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) {
                    append(part.text)
                }
            } else {
                append(part.text)
            }
        }
    }
}

private fun SearchKind.headerRes(): Int = when (this) {
    SearchKind.ITEM -> R.string.search_kind_items
    SearchKind.TASK -> R.string.search_kind_tasks
    SearchKind.DOCUMENT -> R.string.search_kind_documents
}

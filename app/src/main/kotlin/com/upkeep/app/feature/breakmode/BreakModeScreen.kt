package com.upkeep.app.feature.breakmode

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.upkeep.app.R
import com.upkeep.app.core.common.formatDate
import com.upkeep.app.core.design.component.LocalSnackbarHostState
import com.upkeep.app.core.design.component.PhotoImage
import com.upkeep.app.core.design.component.ProgressRing
import com.upkeep.app.core.design.component.UpkeepErrorState
import com.upkeep.app.core.design.component.UpkeepLoadingState
import com.upkeep.app.core.design.component.UpkeepScreenScaffold
import com.upkeep.app.core.design.component.labelRes
import com.upkeep.app.core.design.icon.UpkeepIcons
import com.upkeep.app.core.design.theme.UpkeepSpacing
import com.upkeep.app.core.model.contact.ContactTarget
import com.upkeep.app.core.model.warranty.WarrantyLapse
import java.io.File
import kotlinx.coroutines.launch

/**
 * Break mode: the screen you open when something has just stopped working.
 *
 * It is not a form and it is not a report — it is the four things a technician asks for, in the
 * order they ask for them, plus one button that hands the whole lot to a message. Everything is
 * read-only; the only writes it can cause are the two it links to (a receipt, an edit).
 */
@Composable
fun BreakModeScreen(
    onBack: () -> Unit,
    onEditItem: (Long) -> Unit,
    onAddDocument: (Long) -> Unit,
    onOpenDocument: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BreakModeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    UpkeepScreenScaffold(
        title = stringResource(R.string.break_mode_title),
        onBack = onBack,
        modifier = modifier,
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        val content = uiState.content

        when {
            uiState.isLoading -> UpkeepLoadingState(modifier = contentModifier)

            uiState.hasError || content == null -> UpkeepErrorState(modifier = contentModifier)

            else -> BreakModeBody(
                content = content,
                onEditItem = { onEditItem(content.item.id) },
                onAddDocument = { onAddDocument(content.item.id) },
                onOpenDocument = onOpenDocument,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun BreakModeBody(
    content: BreakModeContent,
    onEditItem: () -> Unit,
    onAddDocument: () -> Unit,
    onOpenDocument: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = content.item
    val context = LocalContext.current
    val snackbarHostState = LocalSnackbarHostState.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val contact = ContactTarget.of(item.technicianContact)

    val copiedMessage = stringResource(R.string.break_contact_copied)
    val noHandlerMessage = stringResource(R.string.break_no_handler)
    val chooserTitle = stringResource(R.string.break_share_chooser)
    val shareText = buildShareText(content)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = UpkeepSpacing.lg)
            .padding(bottom = UpkeepSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.lg),
    ) {
        // ---- what it is
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoImage(
                path = item.photoPath,
                contentDescription = stringResource(R.string.cd_break_photo, item.name),
                modifier = Modifier.size(72.dp),
                shape = MaterialTheme.shapes.medium,
            )
            Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
                Text(text = item.name, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = listOfNotNull(
                        stringResource(item.category.labelRes()),
                        content.roomName,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---- warranty
        WarrantyRow(content = content)

        // ---- serial number
        SectionTitle(text = stringResource(R.string.item_field_serial))
        Text(
            text = item.serialNumber?.takeIf { value -> value.isNotBlank() }
                ?: stringResource(R.string.break_serial_missing),
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
        )

        // ---- receipt
        SectionTitle(text = stringResource(R.string.break_receipts_title))
        if (content.receipts.isEmpty()) {
            Text(
                text = stringResource(R.string.break_receipts_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onAddDocument) {
                Text(text = stringResource(R.string.break_receipts_add))
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm),
            ) {
                content.receipts.take(3).forEach { row ->
                    val thumbnail = row.document.thumbnailPath
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(
                                role = Role.Button,
                                onClick = { onOpenDocument(row.document.id) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumbnail != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(File(thumbnail))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = stringResource(
                                    R.string.cd_break_receipt,
                                    item.name,
                                ),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = UpkeepIcons.File,
                                contentDescription = stringResource(
                                    R.string.cd_break_receipt,
                                    item.name,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // ---- last service
        SectionTitle(text = stringResource(R.string.break_last_service_title))
        val lastLog = content.lastLog
        if (lastLog == null) {
            Text(
                text = stringResource(R.string.break_last_service_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
                Text(
                    text = formatDate(lastLog.dateDone),
                    style = MaterialTheme.typography.titleMedium,
                )
                content.lastLogTaskTitle?.let { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                lastLog.performedBy?.takeIf { it.isNotBlank() }?.let { who ->
                    Text(
                        text = stringResource(R.string.break_last_service_by, who),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // ---- who to call
        SectionTitle(text = stringResource(R.string.break_contact_title))
        if (contact == null) {
            Text(
                text = stringResource(R.string.break_contact_missing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onEditItem) {
                Text(text = stringResource(R.string.break_contact_edit))
            }
        } else {
            Text(
                text = item.technicianContact.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.sm)) {
                when (contact) {
                    is ContactTarget.Phone -> OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.number}"))
                            if (!context.startSafely(intent)) {
                                scope.launch { snackbarHostState.showSnackbar(noHandlerMessage) }
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.break_contact_call))
                    }

                    is ContactTarget.Email -> OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_SENDTO,
                                Uri.parse("mailto:${contact.address}"),
                            )
                            if (!context.startSafely(intent)) {
                                scope.launch { snackbarHostState.showSnackbar(noHandlerMessage) }
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.break_contact_email))
                    }

                    is ContactTarget.Clipboard -> OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(contact.text))
                            scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
                        },
                    ) {
                        Text(text = stringResource(R.string.break_contact_copy))
                    }
                }
            }
        }

        // ---- one button that hands everything over
        Button(
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                if (!context.startSafely(Intent.createChooser(send, chooserTitle))) {
                    scope.launch { snackbarHostState.showSnackbar(noHandlerMessage) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.break_share))
        }
    }
}

@Composable
private fun WarrantyRow(content: BreakModeContent) {
    val end = content.item.warrantyEndDate
    val daysLeft = content.daysOfWarrantyLeft
    val remaining = WarrantyLapse.remainingFraction(
        purchased = content.item.purchaseDate,
        ends = end,
        today = java.time.LocalDate.now(),
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (daysLeft != null && daysLeft < 0) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(UpkeepSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(UpkeepSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (remaining != null) {
                ProgressRing(
                    progress = remaining,
                    size = 52.dp,
                    strokeWidth = 5.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    trackColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f),
                    content = {
                        Icon(
                            imageVector = UpkeepIcons.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            } else {
                Icon(
                    imageVector = UpkeepIcons.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(UpkeepSpacing.xs)) {
                Text(
                    text = when {
                        end == null -> stringResource(R.string.break_warranty_unknown)
                        daysLeft != null && daysLeft < 0 ->
                            stringResource(R.string.break_warranty_expired, formatDate(end))
                        else -> stringResource(R.string.break_warranty_covered, formatDate(end))
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (daysLeft != null) {
                    Text(
                        text = if (daysLeft < 0) {
                            stringResource(R.string.break_warranty_days_overdue, -daysLeft)
                        } else {
                            stringResource(R.string.break_warranty_days, daysLeft)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Box(
            modifier = Modifier
                .padding(top = UpkeepSpacing.xs)
                .height(1.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

/**
 * The message a technician gets. Built from the same rows the screen draws, so it can never say
 * something the screen contradicts, and it only contains what is actually recorded: an absent
 * serial number is left out rather than printed as "unknown".
 */
@Composable
private fun buildShareText(content: BreakModeContent): String {
    val item = content.item
    val lines = buildList {
        add(stringResource(R.string.break_share_heading, item.name))

        val end = item.warrantyEndDate
        val daysLeft = content.daysOfWarrantyLeft
        val warranty = when {
            end == null -> stringResource(R.string.break_warranty_unknown)
            daysLeft != null && daysLeft < 0 ->
                stringResource(R.string.break_warranty_expired, formatDate(end))
            else -> stringResource(R.string.break_warranty_covered, formatDate(end))
        }
        add(stringResource(R.string.break_share_warranty, warranty))

        item.serialNumber?.takeIf { it.isNotBlank() }?.let { serial ->
            add(stringResource(R.string.break_share_serial, serial))
        }
        content.lastLog?.let { log ->
            add(stringResource(R.string.break_share_last_service, formatDate(log.dateDone)))
        }
        item.technicianContact?.takeIf { it.isNotBlank() }?.let { contact ->
            add(stringResource(R.string.break_share_contact, contact))
        }
        item.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            add(stringResource(R.string.break_share_notes, notes))
        }
    }
    return lines.joinToString(separator = "\n")
}

/** Sends the intent if anything can handle it; false rather than a crash if nothing can. */
private fun android.content.Context.startSafely(intent: Intent): Boolean = runCatching {
    startActivity(intent)
    true
}.getOrDefault(false)

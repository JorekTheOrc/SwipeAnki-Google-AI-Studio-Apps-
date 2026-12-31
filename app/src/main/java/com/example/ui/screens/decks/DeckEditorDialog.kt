package com.example.ui.screens.decks

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DeckEntity
import com.example.data.local.FolderEntity
import com.example.data.local.parseTagsCsv
import com.example.domain.prompt.PromptBuilder
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnChip
import com.example.ui.theme.ShadcnTextField
import com.example.ui.theme.ShadcnTheme

@Composable
fun DeckEditorDialog(
    title: String,
    confirmText: String,
    folders: List<FolderEntity>,
    initialDeck: DeckEntity? = null,
    defaultFolderId: Long? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, languageCode: String, tags: List<String>, folderId: Long?) -> Unit
) {
    val colors = ShadcnTheme.colors
    var name by remember(initialDeck) { mutableStateOf(initialDeck?.name.orEmpty()) }
    var tagsInput by remember(initialDeck) {
        mutableStateOf(
            initialDeck?.tagsCsv?.parseTagsCsv()?.joinToString(", ").orEmpty()
        )
    }
    var selectedLangCode by remember(initialDeck) {
        mutableStateOf(initialDeck?.languageCode?.ifBlank { "auto" } ?: "auto")
    }
    var selectedFolderId by remember(initialDeck, defaultFolderId) {
        mutableStateOf(initialDeck?.folderId ?: defaultFolderId)
    }
    var langPickerExpanded by remember { mutableStateOf(false) }
    var langSearch by remember { mutableStateOf("") }

    val allLangs = PromptBuilder.languageSuggestions
    val filteredLangs = remember(langSearch) {
        val q = langSearch.trim().lowercase()
        if (q.isEmpty()) allLangs
        else allLangs.filter { (label, code) ->
            label.lowercase().contains(q) || code.lowercase().contains(q)
        }
    }
    val parsedTagsPreview = remember(tagsInput) { tagsInput.parseTagsCsv() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        shape = RoundedCornerShape(12.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShadcnTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Название",
                    placeholder = "Например: Турецкий A1",
                    modifier = Modifier.testTag("deck_editor_name_input")
                )

                // Tags input + live chips preview
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShadcnTextField(
                        value = tagsInput,
                        onValueChange = { tagsInput = it },
                        label = stringResource(R.string.decks_tags_input_label),
                        placeholder = stringResource(R.string.decks_tags_input_hint),
                        modifier = Modifier.testTag("deck_editor_tags_input")
                    )
                    if (parsedTagsPreview.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            parsedTagsPreview.forEach { tag ->
                                ShadcnBadge(
                                    text = "#$tag",
                                    variant = ShadcnBadgeVariant.Secondary
                                )
                            }
                        }
                    }
                }

                // Folder assignment
                if (folders.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.decks_folders_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.foreground
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShadcnChip(
                                text = stringResource(R.string.decks_folder_none),
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null },
                                modifier = Modifier.testTag("deck_editor_folder_none")
                            )
                            folders.forEach { folder ->
                                ShadcnChip(
                                    text = folder.name,
                                    selected = selectedFolderId == folder.id,
                                    onClick = { selectedFolderId = folder.id },
                                    modifier = Modifier.testTag("deck_editor_folder_${folder.id}")
                                )
                            }
                        }
                    }
                }

                // TTS Language selector (with Auto-detect + searchable full list + custom BCP-47)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.decks_tts_lang_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground
                    )
                    Surface(
                        onClick = { langPickerExpanded = !langPickerExpanded },
                        shape = RoundedCornerShape(8.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.input),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("deck_editor_lang_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Language,
                                    contentDescription = null,
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = PromptBuilder.languageLabelForCode(selectedLangCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ShadcnBadge(
                                    text = selectedLangCode,
                                    variant = ShadcnBadgeVariant.Outline
                                )
                                Icon(
                                    imageVector = if (langPickerExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = langPickerExpanded) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShadcnTextField(
                                value = langSearch,
                                onValueChange = { langSearch = it },
                                placeholder = stringResource(R.string.decks_tts_search_hint),
                                modifier = Modifier.testTag("deck_editor_lang_search")
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.muted,
                                border = BorderStroke(1.dp, colors.border),
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    filteredLangs.forEach { (label, code) ->
                                        val isSelected = selectedLangCode.equals(code, ignoreCase = true)
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isSelected) colors.primary else colors.card,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) colors.primary else colors.border
                                            ),
                                            tonalElevation = 0.dp,
                                            shadowElevation = 0.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    selectedLangCode = code
                                                    langPickerExpanded = false
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isSelected) colors.primaryForeground else colors.foreground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = code,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSelected) {
                                                        colors.primaryForeground.copy(alpha = 0.8f)
                                                    } else {
                                                        colors.mutedForeground
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    // Allow applying a custom BCP-47 tag if user typed something not in list
                                    val customQuery = langSearch.trim()
                                    if (filteredLangs.isEmpty() && customQuery.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = colors.card,
                                            border = BorderStroke(1.dp, colors.primary),
                                            tonalElevation = 0.dp,
                                            shadowElevation = 0.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clickable {
                                                    selectedLangCode = customQuery
                                                    langPickerExpanded = false
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Использовать код «$customQuery»",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.foreground
                                                )
                                                Spacer(modifier = Modifier.height(1.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            ShadcnButton(
                text = confirmText,
                onClick = {
                    onConfirm(
                        name.trim(),
                        selectedLangCode.ifBlank { "auto" },
                        parsedTagsPreview,
                        selectedFolderId
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_deck_editor_button")
            )
        },
        dismissButton = {
            ShadcnButton(
                text = "Отмена",
                onClick = onDismiss,
                variant = ShadcnButtonVariant.Ghost
            )
        }
    )
}

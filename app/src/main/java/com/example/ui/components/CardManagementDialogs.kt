package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BulkTagAction
import com.example.data.local.CardPayload
import com.example.data.local.CardType
import com.example.data.local.DeckEntity
import com.example.data.local.FolderEntity
import com.example.data.local.StudyCard
import com.example.data.local.parseTagsCsv
import com.example.domain.study.ListeningTestGenerator
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnChip
import com.example.ui.theme.ShadcnSwitchRow
import com.example.ui.theme.ShadcnTextField
import com.example.ui.theme.ShadcnTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardEditorDialog(
    studyCard: StudyCard? = null,
    isDerivedListeningWarning: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (payload: CardPayload, tags: List<String>, explanation: String, ttsText: String) -> Unit
) {
    val colors = ShadcnTheme.colors
    val isCreateMode = studyCard == null
    val cardKey = studyCard?.entity?.id ?: -1L
    val initialPayload = studyCard?.payload

    var selectedType by remember(cardKey) {
        mutableStateOf(studyCard?.cardType ?: CardType.FLASHCARD)
    }

    // Common fields
    var tagsText by remember(cardKey) { mutableStateOf(studyCard?.tags?.joinToString(", ").orEmpty()) }
    var explanation by remember(cardKey) { mutableStateOf(studyCard?.entity?.explanation.orEmpty()) }
    var ttsText by remember(cardKey) { mutableStateOf(studyCard?.entity?.ttsText.orEmpty()) }

    // Flashcard
    var front by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.Flashcard)?.front.orEmpty())
    }
    var frontContext by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.Flashcard)?.frontContext.orEmpty())
    }
    var back by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.Flashcard)?.back.orEmpty())
    }

    // SwipeBool
    var statement by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.SwipeBool)?.statement.orEmpty())
    }
    var isCorrectBool by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.SwipeBool)?.isCorrect ?: true)
    }
    var correction by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.SwipeBool)?.correction.orEmpty())
    }

    // ClozeMc & ListeningMc shared state
    var question by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.ClozeMc)?.question.orEmpty())
    }
    var speechText by remember(cardKey) {
        mutableStateOf(
            when (initialPayload) {
                is CardPayload.ListeningMc -> initialPayload.speechText
                is CardPayload.ListeningOrder -> initialPayload.speechText
                else -> ""
            }
        )
    }
    var translationHint by remember(cardKey) {
        mutableStateOf(
            when (initialPayload) {
                is CardPayload.ListeningMc -> initialPayload.translationHint
                is CardPayload.ListeningOrder -> initialPayload.translationHint
                else -> ""
            }
        )
    }
    val optionsList = remember(cardKey) {
        mutableStateListOf<String>().apply {
            val initial = when (initialPayload) {
                is CardPayload.ClozeMc -> initialPayload.options
                is CardPayload.ListeningMc -> initialPayload.options
                else -> emptyList()
            }
            if (initial.isNotEmpty()) {
                addAll(initial)
            } else {
                addAll(listOf("", "", "", ""))
            }
        }
    }
    var correctIndex by remember(cardKey) {
        mutableIntStateOf(
            when (initialPayload) {
                is CardPayload.ClozeMc -> initialPayload.correctIndex
                is CardPayload.ListeningMc -> initialPayload.correctIndex
                else -> 0
            }
        )
    }

    // WordOrder & ListeningOrder shared state
    var prompt by remember(cardKey) {
        mutableStateOf((initialPayload as? CardPayload.WordOrder)?.prompt.orEmpty())
    }
    var correctTokensText by remember(cardKey) {
        mutableStateOf(
            when (initialPayload) {
                is CardPayload.WordOrder -> initialPayload.correctTokens.joinToString(" ")
                is CardPayload.ListeningOrder -> initialPayload.correctTokens.joinToString(" ")
                else -> ""
            }
        )
    }
    var extraTokensText by remember(cardKey) {
        mutableStateOf(
            when (initialPayload) {
                is CardPayload.WordOrder -> initialPayload.extraTokens.joinToString(", ")
                is CardPayload.ListeningOrder -> initialPayload.extraTokens.joinToString(", ")
                else -> ""
            }
        )
    }

    fun parseWordTokens(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        return ListeningTestGenerator.tokenize(trimmed).ifEmpty {
            trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
        }
    }

    fun parseExtraTokens(raw: String): List<String> =
        raw.split(",", ";", "\n")
            .flatMap { segment -> segment.trim().split(Regex("\\s+")) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val isValid: Boolean = when (selectedType) {
        CardType.FLASHCARD -> front.isNotBlank() && back.isNotBlank()
        CardType.SWIPE_BOOL -> statement.isNotBlank() && (isCorrectBool || correction.isNotBlank())
        CardType.CLOZE_MC -> {
            val cleaned = optionsList.map { it.trim() }.filter { it.isNotEmpty() }
            question.isNotBlank() && cleaned.size >= 2 && correctIndex in optionsList.indices && optionsList[correctIndex].isNotBlank()
        }
        CardType.WORD_ORDER -> prompt.isNotBlank() && parseWordTokens(correctTokensText).size >= 2
        CardType.LISTENING_MC -> {
            val cleaned = optionsList.map { it.trim() }.filter { it.isNotEmpty() }
            speechText.isNotBlank() && cleaned.size >= 2 && correctIndex in optionsList.indices && optionsList[correctIndex].isNotBlank()
        }
        CardType.LISTENING_ORDER -> speechText.isNotBlank() && parseWordTokens(correctTokensText).size >= 2
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        shape = RoundedCornerShape(12.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(
                        if (isCreateMode) R.string.card_editor_create_title else R.string.card_editor_title
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                ShadcnBadge(
                    text = selectedType.badgeLabel,
                    variant = ShadcnBadgeVariant.Secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isCreateMode) {
                    val creatableTypes = listOf(
                        CardType.FLASHCARD,
                        CardType.SWIPE_BOOL,
                        CardType.CLOZE_MC,
                        CardType.WORD_ORDER
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        creatableTypes.forEach { cardType ->
                            ShadcnChip(
                                text = cardType.displayName,
                                selected = selectedType == cardType,
                                onClick = { selectedType = cardType },
                                modifier = Modifier.testTag("create_card_type_${cardType.name.lowercase()}")
                            )
                        }
                    }
                }

                if (isDerivedListeningWarning) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.warningSoft,
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = stringResource(R.string.card_editor_underlying_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.foreground,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                when (selectedType) {
                    CardType.FLASHCARD -> {
                        ShadcnTextField(
                            value = front,
                            onValueChange = { front = it },
                            label = stringResource(R.string.card_editor_front),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_front_input")
                        )
                        ShadcnTextField(
                            value = frontContext,
                            onValueChange = { frontContext = it },
                            label = stringResource(R.string.card_editor_context),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_context_input")
                        )
                        ShadcnTextField(
                            value = back,
                            onValueChange = { back = it },
                            label = stringResource(R.string.card_editor_back),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_back_input")
                        )
                    }

                    CardType.SWIPE_BOOL -> {
                        ShadcnTextField(
                            value = statement,
                            onValueChange = { statement = it },
                            label = stringResource(R.string.card_editor_statement),
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier.testTag("edit_card_statement_input")
                        )
                        ShadcnSwitchRow(
                            title = stringResource(R.string.card_editor_is_correct),
                            checked = isCorrectBool,
                            onCheckedChange = { isCorrectBool = it },
                            testTag = "edit_card_bool_switch"
                        )
                        if (!isCorrectBool) {
                            ShadcnTextField(
                                value = correction,
                                onValueChange = { correction = it },
                                label = stringResource(R.string.card_editor_correction),
                                singleLine = false,
                                maxLines = 4,
                                modifier = Modifier.testTag("edit_card_correction_input")
                            )
                        }
                    }

                    CardType.CLOZE_MC -> {
                        ShadcnTextField(
                            value = question,
                            onValueChange = { question = it },
                            label = stringResource(R.string.card_editor_question),
                            placeholder = "She ___ to Paris last year.",
                            singleLine = false,
                            maxLines = 4,
                            modifier = Modifier.testTag("edit_card_question_input")
                        )
                        OptionsEditorBlock(
                            options = optionsList,
                            correctIndex = correctIndex,
                            onSelectCorrect = { correctIndex = it },
                            onOptionChange = { idx, text -> optionsList[idx] = text },
                            onAddOption = { if (optionsList.size < 6) optionsList.add("") },
                            onRemoveOption = { idx ->
                                if (optionsList.size > 2) {
                                    optionsList.removeAt(idx)
                                    if (correctIndex >= optionsList.size) {
                                        correctIndex = optionsList.lastIndex
                                    } else if (idx < correctIndex) {
                                        correctIndex = (correctIndex - 1).coerceAtLeast(0)
                                    }
                                }
                            }
                        )
                    }

                    CardType.WORD_ORDER -> {
                        ShadcnTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = stringResource(R.string.card_editor_prompt),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_prompt_input")
                        )
                        ShadcnTextField(
                            value = correctTokensText,
                            onValueChange = { correctTokensText = it },
                            label = stringResource(R.string.card_editor_correct_phrase),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_tokens_input")
                        )
                        ShadcnTextField(
                            value = extraTokensText,
                            onValueChange = { extraTokensText = it },
                            label = stringResource(R.string.card_editor_extra_tokens),
                            placeholder = "are, does, went",
                            singleLine = false,
                            maxLines = 2,
                            modifier = Modifier.testTag("edit_card_extra_tokens_input")
                        )
                    }

                    CardType.LISTENING_MC -> {
                        ShadcnTextField(
                            value = speechText,
                            onValueChange = { speechText = it },
                            label = stringResource(R.string.card_editor_speech_text),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_speech_input")
                        )
                        ShadcnTextField(
                            value = translationHint,
                            onValueChange = { translationHint = it },
                            label = stringResource(R.string.card_editor_translation_hint),
                            singleLine = false,
                            maxLines = 2,
                            modifier = Modifier.testTag("edit_card_hint_input")
                        )
                        OptionsEditorBlock(
                            options = optionsList,
                            correctIndex = correctIndex,
                            onSelectCorrect = { correctIndex = it },
                            onOptionChange = { idx, text -> optionsList[idx] = text },
                            onAddOption = { if (optionsList.size < 6) optionsList.add("") },
                            onRemoveOption = { idx ->
                                if (optionsList.size > 2) {
                                    optionsList.removeAt(idx)
                                    if (correctIndex >= optionsList.size) {
                                        correctIndex = optionsList.lastIndex
                                    } else if (idx < correctIndex) {
                                        correctIndex = (correctIndex - 1).coerceAtLeast(0)
                                    }
                                }
                            }
                        )
                    }

                    CardType.LISTENING_ORDER -> {
                        ShadcnTextField(
                            value = speechText,
                            onValueChange = { speechText = it },
                            label = stringResource(R.string.card_editor_speech_text),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_speech_input")
                        )
                        ShadcnTextField(
                            value = correctTokensText,
                            onValueChange = { correctTokensText = it },
                            label = stringResource(R.string.card_editor_correct_phrase),
                            singleLine = false,
                            maxLines = 3,
                            modifier = Modifier.testTag("edit_card_tokens_input")
                        )
                        ShadcnTextField(
                            value = extraTokensText,
                            onValueChange = { extraTokensText = it },
                            label = stringResource(R.string.card_editor_extra_tokens),
                            singleLine = false,
                            maxLines = 2,
                            modifier = Modifier.testTag("edit_card_extra_tokens_input")
                        )
                        ShadcnTextField(
                            value = translationHint,
                            onValueChange = { translationHint = it },
                            label = stringResource(R.string.card_editor_translation_hint),
                            singleLine = false,
                            maxLines = 2,
                            modifier = Modifier.testTag("edit_card_hint_input")
                        )
                    }
                }

                HorizontalDivider(color = colors.border, thickness = 1.dp)

                ShadcnTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = stringResource(R.string.decks_tags_input_label),
                    placeholder = stringResource(R.string.decks_tags_input_hint),
                    modifier = Modifier.testTag("edit_card_tags_input")
                )
                ShadcnTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = stringResource(R.string.card_editor_explanation),
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.testTag("edit_card_explanation_input")
                )
                ShadcnTextField(
                    value = ttsText,
                    onValueChange = { ttsText = it },
                    label = stringResource(R.string.card_editor_tts_text),
                    placeholder = stringResource(R.string.card_editor_tts_hint),
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.testTag("edit_card_tts_input")
                )
            }
        },
        confirmButton = {
            ShadcnButton(
                text = if (isCreateMode) "Создать" else "Сохранить",
                enabled = isValid,
                onClick = {
                    val newPayload: CardPayload = when (selectedType) {
                        CardType.FLASHCARD -> CardPayload.Flashcard(
                            front = front.trim(),
                            frontContext = frontContext.trim(),
                            back = back.trim()
                        )
                        CardType.SWIPE_BOOL -> CardPayload.SwipeBool(
                            statement = statement.trim(),
                            isCorrect = isCorrectBool,
                            correction = if (isCorrectBool) "" else correction.trim()
                        )
                        CardType.CLOZE_MC -> {
                            val selectedText = optionsList[correctIndex].trim()
                            val cleanOptions = optionsList.map { it.trim() }.filter { it.isNotEmpty() }
                            val mappedIdx = cleanOptions.indexOf(selectedText).coerceAtLeast(0)
                            CardPayload.ClozeMc(
                                question = question.trim(),
                                options = cleanOptions,
                                correctIndex = mappedIdx
                            )
                        }
                        CardType.WORD_ORDER -> CardPayload.WordOrder(
                            prompt = prompt.trim(),
                            correctTokens = parseWordTokens(correctTokensText),
                            extraTokens = parseExtraTokens(extraTokensText)
                        )
                        CardType.LISTENING_MC -> {
                            val selectedText = optionsList[correctIndex].trim()
                            val cleanOptions = optionsList.map { it.trim() }.filter { it.isNotEmpty() }
                            val mappedIdx = cleanOptions.indexOf(selectedText).coerceAtLeast(0)
                            CardPayload.ListeningMc(
                                speechText = speechText.trim(),
                                options = cleanOptions,
                                correctIndex = mappedIdx,
                                translationHint = translationHint.trim()
                            )
                        }
                        CardType.LISTENING_ORDER -> CardPayload.ListeningOrder(
                            speechText = speechText.trim(),
                            correctTokens = parseWordTokens(correctTokensText),
                            extraTokens = parseExtraTokens(extraTokensText),
                            translationHint = translationHint.trim()
                        )
                    }
                    onSave(
                        newPayload,
                        tagsText.parseTagsCsv(),
                        explanation.trim(),
                        ttsText.trim()
                    )
                },
                modifier = Modifier.testTag("confirm_edit_card_button")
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

@Composable
private fun OptionsEditorBlock(
    options: List<String>,
    correctIndex: Int,
    onSelectCorrect: (Int) -> Unit,
    onOptionChange: (Int, String) -> Unit,
    onAddOption: () -> Unit,
    onRemoveOption: (Int) -> Unit
) {
    val colors = ShadcnTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.card_editor_options_label),
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground
            )
            if (options.size < 6) {
                TextButton(onClick = onAddOption) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Добавить",
                        color = colors.primary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
        options.forEachIndexed { index, option ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RadioButton(
                    selected = index == correctIndex,
                    onClick = { onSelectCorrect(index) },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = colors.primary,
                        unselectedColor = colors.mutedForeground
                    )
                )
                ShadcnTextField(
                    value = option,
                    onValueChange = { onOptionChange(index, it) },
                    placeholder = "Вариант ${index + 1}",
                    modifier = Modifier.weight(1f)
                )
                if (options.size > 2) {
                    IconButton(onClick = { onRemoveOption(index) }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Удалить вариант",
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BulkTagsDialog(
    selectedCount: Int,
    onDismiss: () -> Unit,
    onApply: (tags: List<String>, action: BulkTagAction) -> Unit
) {
    val colors = ShadcnTheme.colors
    var tagsInput by remember { mutableStateOf("") }
    var action by remember { mutableStateOf(BulkTagAction.ADD) }
    val parsedTags = remember(tagsInput) { tagsInput.parseTagsCsv() }
    val canApply = action == BulkTagAction.REPLACE || parsedTags.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        shape = RoundedCornerShape(12.dp),
        title = { Text(stringResource(R.string.bulk_tags_title, selectedCount)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BulkTagAction.entries.forEach { item ->
                        ShadcnChip(
                            text = item.label,
                            selected = action == item,
                            onClick = { action = item },
                            modifier = Modifier.testTag("bulk_tag_action_${item.name.lowercase()}")
                        )
                    }
                }
                ShadcnTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = stringResource(R.string.decks_tags_input_label),
                    placeholder = stringResource(R.string.decks_tags_input_hint),
                    modifier = Modifier.testTag("bulk_tags_input")
                )
                Text(
                    text = when (action) {
                        BulkTagAction.ADD -> stringResource(R.string.bulk_tags_hint_add)
                        BulkTagAction.REPLACE -> stringResource(R.string.bulk_tags_hint_replace)
                        BulkTagAction.REMOVE -> stringResource(R.string.bulk_tags_hint_remove)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground
                )
            }
        },
        confirmButton = {
            ShadcnButton(
                text = "Применить",
                enabled = canApply,
                onClick = { onApply(parsedTags, action) },
                modifier = Modifier.testTag("confirm_bulk_tags_button")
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

@Composable
fun BulkMoveDeckDialog(
    selectedCount: Int,
    targetDecks: List<DeckEntity>,
    folders: List<FolderEntity>,
    onDismiss: () -> Unit,
    onSelectDeck: (Long) -> Unit
) {
    val colors = ShadcnTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        titleContentColor = colors.foreground,
        textContentColor = colors.mutedForeground,
        shape = RoundedCornerShape(12.dp),
        title = {
            Text(
                text = if (selectedCount == 1) {
                    stringResource(R.string.deck_detail_move_title)
                } else {
                    stringResource(R.string.bulk_move_title, selectedCount)
                }
            )
        },
        text = {
            if (targetDecks.isEmpty()) {
                Text(
                    text = stringResource(R.string.deck_detail_move_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedForeground
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    targetDecks.forEach { targetDeck ->
                        val targetFolder = targetDeck.folderId?.let { fId ->
                            folders.find { it.id == fId }?.name
                        }
                        Surface(
                            onClick = { onSelectDeck(targetDeck.id) },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.border),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("move_target_deck_${targetDeck.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = targetDeck.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!targetFolder.isNullOrBlank()) {
                                    ShadcnBadge(
                                        text = targetFolder,
                                        variant = ShadcnBadgeVariant.Outline,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Folder,
                                                contentDescription = null,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = colors.foreground)
            }
        }
    )
}

@Composable
fun BulkActionBar(
    selectedCount: Int,
    isExcludedTab: Boolean,
    onTagsClick: () -> Unit,
    onMoveClick: () -> Unit,
    onExcludeOrRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = colors.card,
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BulkBarActionButton(
                icon = Icons.Outlined.Label,
                label = stringResource(R.string.bulk_action_tags),
                enabled = selectedCount > 0,
                isDestructive = false,
                onClick = onTagsClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_tags_button")
            )
            BulkBarActionButton(
                icon = Icons.AutoMirrored.Outlined.DriveFileMove,
                label = stringResource(R.string.bulk_action_move),
                enabled = selectedCount > 0,
                isDestructive = false,
                onClick = onMoveClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_move_button")
            )
            BulkBarActionButton(
                icon = if (isExcludedTab) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                label = stringResource(
                    if (isExcludedTab) R.string.bulk_action_restore else R.string.bulk_action_exclude
                ),
                enabled = selectedCount > 0,
                isDestructive = false,
                onClick = onExcludeOrRestoreClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_exclude_restore_button")
            )
            BulkBarActionButton(
                icon = Icons.Outlined.DeleteOutline,
                label = stringResource(R.string.bulk_action_delete),
                enabled = selectedCount > 0,
                isDestructive = true,
                onClick = onDeleteClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_delete_button")
            )
        }
    }
}

@Composable
private fun BulkBarActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    isDestructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val tint = when {
        !enabled -> colors.mutedForeground.copy(alpha = 0.45f)
        isDestructive -> colors.destructive
        else -> colors.foreground
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = colors.card,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.heightIn(min = 50.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

package com.example.ui.screens.study

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CardPayload
import com.example.data.local.TokenChip
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnDivider
import com.example.ui.theme.ShadcnTheme

@Composable
fun FlashcardFrontFace(
    payload: CardPayload.Flashcard,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = payload.front,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.foreground,
                textAlign = TextAlign.Center
            )
            if (payload.frontContext.isNotBlank()) {
                Text(
                    text = "«${payload.frontContext}»",
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Flip,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Нажмите на карточку, чтобы перевернуть",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedForeground
            )
        }
    }
}

@Composable
fun FlashcardBackFace(
    payload: CardPayload.Flashcard,
    explanation: String,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = payload.front,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedForeground,
            textAlign = TextAlign.Center
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = payload.back,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.foreground,
                textAlign = TextAlign.Center
            )
            if (explanation.isNotBlank()) {
                ExplanationBox(explanation = explanation)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Flip,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Нажмите, чтобы вернуть лицевую сторону",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedForeground
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyCardBody(
    payload: CardPayload,
    explanation: String,
    state: StudyUiState,
    onTogglePoolToken: (TokenChip) -> Unit,
    onReturnSelectedToken: (TokenChip) -> Unit,
    onClearTokens: () -> Unit,
    onSpeakNormal: () -> Unit = {},
    onSpeakSlow: () -> Unit = {},
    onOpenVolumePanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (payload) {
            is CardPayload.Flashcard -> {
                // Rendered via 3D flip faces in StudyScreen
            }

            is CardPayload.SwipeBool -> {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Есть ли ошибка в предложении?",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "«${payload.statement}»",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 30.sp
                    ),
                    color = colors.foreground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!state.swipeBoolAnswered) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ShadcnBadge(
                            text = stringResource(R.string.study_bool_hint_left),
                            variant = ShadcnBadgeVariant.Destructive
                        )
                        ShadcnBadge(
                            text = stringResource(R.string.study_bool_hint_right),
                            variant = ShadcnBadgeVariant.Success
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.swipeBoolAnswered,
                    enter = fadeIn() + expandVertically()
                ) {
                    val wasCorrect = state.swipeBoolUserWasCorrect == true
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShadcnDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (wasCorrect) Icons.Outlined.CheckCircle else Icons.Outlined.Close,
                                contentDescription = null,
                                tint = if (wasCorrect) colors.success else colors.destructive,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (wasCorrect) {
                                    if (payload.isCorrect) "Вы правы — ошибок нет" else "Вы правы — здесь ошибка"
                                } else {
                                    if (payload.isCorrect) "На самом деле ошибок нет" else "Неверно — здесь есть ошибка"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (wasCorrect) colors.success else colors.destructive
                            )
                        }
                        if (!payload.isCorrect && payload.correction.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.successSoft,
                                border = BorderStroke(1.dp, colors.success.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = stringResource(R.string.study_correction_title),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.success
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = payload.correction,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.foreground
                                    )
                                }
                            }
                        }
                        ExplanationBox(explanation = explanation)
                    }
                }
            }

            is CardPayload.ClozeMc -> {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = payload.question,
                    style = MaterialTheme.typography.titleLarge.copy(lineHeight = 30.sp),
                    color = colors.foreground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = state.selectedClozeOptionIndex != null,
                    enter = fadeIn() + expandVertically()
                ) {
                    val isRight = state.selectedClozeOptionIndex == payload.correctIndex
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShadcnDivider()
                        ShadcnBadge(
                            text = if (isRight) "Верный выбор" else "Ошибка • правильно: ${payload.options.getOrElse(payload.correctIndex) { "" }}",
                            variant = if (isRight) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Destructive
                        )
                        ExplanationBox(explanation = explanation)
                    }
                }
            }

            is CardPayload.WordOrder -> {
                WordOrderBodyContent(
                    prompt = payload.prompt,
                    correctTokens = payload.correctTokens,
                    explanation = explanation,
                    translationHint = "",
                    state = state,
                    onTogglePoolToken = onTogglePoolToken,
                    onReturnSelectedToken = onReturnSelectedToken,
                    onClearTokens = onClearTokens
                )
            }

            is CardPayload.ListeningMc -> {
                ListeningControlsPanel(
                    isMuted = state.isMediaMuted,
                    onSpeakNormal = onSpeakNormal,
                    onSpeakSlow = onSpeakSlow,
                    onOpenVolumePanel = onOpenVolumePanel
                )
                AnimatedVisibility(
                    visible = state.selectedListeningMcOptionIndex != null,
                    enter = fadeIn() + expandVertically()
                ) {
                    val isRight = state.selectedListeningMcOptionIndex == payload.correctIndex
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ShadcnDivider()
                        ShadcnBadge(
                            text = if (isRight) {
                                stringResource(R.string.listening_correct_badge)
                            } else {
                                stringResource(R.string.listening_wrong_badge)
                            },
                            variant = if (isRight) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Destructive
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.successSoft,
                            border = BorderStroke(1.dp, colors.success.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = payload.speechText,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.foreground
                                )
                                if (payload.translationHint.isNotBlank()) {
                                    Text(
                                        text = payload.translationHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedForeground
                                    )
                                }
                            }
                        }
                        ExplanationBox(explanation = explanation)
                    }
                }
            }

            is CardPayload.ListeningOrder -> {
                ListeningControlsPanel(
                    isMuted = state.isMediaMuted,
                    onSpeakNormal = onSpeakNormal,
                    onSpeakSlow = onSpeakSlow,
                    onOpenVolumePanel = onOpenVolumePanel
                )
                WordOrderBodyContent(
                    prompt = stringResource(R.string.listening_order_prompt),
                    correctTokens = payload.correctTokens,
                    explanation = explanation,
                    translationHint = payload.translationHint,
                    state = state,
                    onTogglePoolToken = onTogglePoolToken,
                    onReturnSelectedToken = onReturnSelectedToken,
                    onClearTokens = onClearTokens
                )
            }
        }
    }
}

@Composable
private fun ListeningControlsPanel(
    isMuted: Boolean,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onOpenVolumePanel: () -> Unit
) {
    val colors = ShadcnTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isMuted) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = colors.warningSoft,
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("listening_muted_warning")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.listening_muted_warning),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.warning,
                        modifier = Modifier.weight(1f)
                    )
                    ShadcnButton(
                        text = stringResource(R.string.listening_open_volume),
                        onClick = onOpenVolumePanel,
                        variant = ShadcnButtonVariant.Outline,
                        modifier = Modifier.testTag("listening_volume_button")
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Headphones,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.listening_hint_title),
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedForeground
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShadcnButton(
                text = stringResource(R.string.listening_play_normal),
                onClick = onSpeakNormal,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("listening_play_normal_button")
            )
            ShadcnButton(
                text = stringResource(R.string.listening_play_slow),
                onClick = onSpeakSlow,
                variant = ShadcnButtonVariant.Outline,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.SlowMotionVideo,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("listening_play_slow_button")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordOrderBodyContent(
    prompt: String,
    correctTokens: List<String>,
    explanation: String,
    translationHint: String,
    state: StudyUiState,
    onTogglePoolToken: (TokenChip) -> Unit,
    onReturnSelectedToken: (TokenChip) -> Unit,
    onClearTokens: () -> Unit
) {
    val colors = ShadcnTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = prompt,
            style = MaterialTheme.typography.titleMedium.copy(lineHeight = 23.sp),
            color = colors.foreground
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.muted,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    !state.wordOrderChecked -> colors.border
                    state.wordOrderWasCorrect == true -> colors.success
                    else -> colors.destructive
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
        ) {
            Box(modifier = Modifier.padding(10.dp)) {
                if (state.wordOrderSelected.isEmpty()) {
                    Text(
                        text = stringResource(R.string.study_word_order_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedForeground
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.wordOrderSelected.forEach { chip ->
                            WordTokenChip(
                                text = chip.text,
                                selected = true,
                                enabled = !state.wordOrderChecked,
                                onClick = { onReturnSelectedToken(chip) },
                                testTag = "selected_token_${chip.id}"
                            )
                        }
                    }
                }
            }
        }

        if (!state.wordOrderChecked) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Банк слов:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedForeground
                )
                if (state.wordOrderSelected.isNotEmpty()) {
                    ShadcnButton(
                        text = stringResource(R.string.study_clear_tokens),
                        onClick = onClearTokens,
                        variant = ShadcnButtonVariant.Ghost,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("word_order_clear_button")
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.wordOrderPool.forEach { chip ->
                    WordTokenChip(
                        text = chip.text,
                        selected = false,
                        enabled = true,
                        onClick = { onTogglePoolToken(chip) },
                        testTag = "pool_token_${chip.id}"
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.wordOrderChecked,
            enter = fadeIn() + expandVertically()
        ) {
            val wasCorrect = state.wordOrderWasCorrect == true
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShadcnDivider()
                ShadcnBadge(
                    text = if (wasCorrect) "Идеальный порядок!" else "Есть неточность",
                    variant = if (wasCorrect) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Destructive
                )
                if (!wasCorrect || translationHint.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.successSoft,
                        border = BorderStroke(1.dp, colors.success.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = correctTokens.joinToString(" "),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.foreground
                            )
                            if (translationHint.isNotBlank()) {
                                Text(
                                    text = translationHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedForeground
                                )
                            }
                        }
                    }
                }
                ExplanationBox(explanation = explanation)
            }
        }
    }
}

@Composable
fun ExplanationBox(explanation: String) {
    val colors = ShadcnTheme.colors
    if (explanation.isBlank()) return
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colors.muted,
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.study_explanation_title),
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedForeground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 19.sp),
                color = colors.foreground
            )
        }
    }
}

@Composable
private fun WordTokenChip(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ShadcnTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.primary else colors.card,
        contentColor = if (selected) colors.primaryForeground else colors.foreground,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = if (selected) colors.primaryForeground else colors.foreground,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

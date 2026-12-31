package com.example.ui.screens.study

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CardPayload
import com.example.data.local.StudyFocus
import com.example.domain.srs.Sm2Scheduler
import com.example.ui.components.CardEditorDialog
import com.example.ui.theme.ShadcnBadge
import com.example.ui.theme.ShadcnBadgeVariant
import com.example.ui.theme.ShadcnButton
import com.example.ui.theme.ShadcnButtonVariant
import com.example.ui.theme.ShadcnCard
import com.example.ui.theme.ShadcnProgressBar
import com.example.ui.theme.ShadcnTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun StudyScreen(
    viewModel: StudyViewModel,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onExit() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = ShadcnTheme.colors
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    val cardOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var isDragging by remember { mutableStateOf(false) }
    var dragLiveOffset by remember { mutableStateOf(Offset.Zero) }
    var crossedThreshold by remember { mutableStateOf(false) }
    var isAnimatingOut by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val swipeThresholdPx = remember(density) { with(density) { 80.dp.toPx() } }
    val flickVelocityPx = remember(density) { with(density) { 520.dp.toPx() } }

    LaunchedEffect(state.cardGenerationKey) {
        isDragging = false
        dragLiveOffset = Offset.Zero
        crossedThreshold = false
        isAnimatingOut = false
        cardOffset.snapTo(Offset.Zero)
    }

    val excludedSnackbarMsg = stringResource(R.string.study_card_excluded_toast)
    val undoLabel = stringResource(R.string.action_undo)
    val updatedSnackbarMsg = stringResource(R.string.study_card_updated_toast)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is StudyEvent.HeartLost -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                is StudyEvent.ComboReached -> haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                is StudyEvent.Undone -> haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                is StudyEvent.CardUpdated -> {
                    snackbarHostState.showSnackbar(updatedSnackbarMsg)
                }
                is StudyEvent.CardExcluded -> {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val res = snackbarHostState.showSnackbar(
                        message = excludedSnackbarMsg,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoLastExclude()
                    }
                }
                is StudyEvent.QuestCompleted -> {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbarHostState.showSnackbar("Квест «${event.title}» выполнен! +${event.rewardXp} XP")
                }
            }
        }
    }

    val activeOffset = if (isDragging) dragLiveOffset else cardOffset.value
    val latestState by rememberUpdatedState(state)

    fun performCommitSwipe(isRight: Boolean, flyOutWidthPx: Float, startOffset: Offset) {
        if (isAnimatingOut) return
        val current = latestState.currentCard ?: return
        val isSwipeBoolFirstPass = current.payload is CardPayload.SwipeBool && !latestState.swipeBoolAnswered

        scope.launch {
            isDragging = false
            cardOffset.snapTo(startOffset)

            if (isSwipeBoolFirstPass) {
                viewModel.onCardSwiped(isRight)
                cardOffset.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    )
                )
            } else {
                isAnimatingOut = true
                val exitTarget = Offset(
                    x = if (isRight) flyOutWidthPx * 1.45f else -flyOutWidthPx * 1.45f,
                    y = startOffset.y + with(density) { 42.dp.toPx() }
                )
                cardOffset.animateTo(
                    targetValue = exitTarget,
                    animationSpec = tween(durationMillis = 210)
                )
                viewModel.onCardSwiped(isRight)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("study_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.study_close_cd),
                        tint = colors.foreground
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.deckName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.foreground,
                        maxLines = 1
                    )
                    Text(
                        text = state.modeTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground,
                        maxLines = 1
                    )
                }

                if (state.showHeartsUi && state.phase == StudyPhase.ACTIVE) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (state.xpBonusDisabled) colors.muted else colors.destructiveSoft,
                        border = BorderStroke(
                            1.dp,
                            if (state.xpBonusDisabled) colors.border else colors.destructive.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.testTag("study_hearts_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (state.heartsRemaining > 0) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Сердца",
                                tint = if (state.heartsRemaining > 0) colors.destructive else colors.mutedForeground,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${state.heartsRemaining}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.heartsRemaining > 0) colors.destructive else colors.mutedForeground
                            )
                        }
                    }
                }
            }

            // Progress bar
            ShadcnProgressBar(
                progress = state.progressFraction,
                indicatorColor = if (state.phase == StudyPhase.FINISHED) colors.success else colors.success,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                height = 6.dp
            )

            // Live Counters Row (matching reference video!)
            if (state.phase == StudyPhase.ACTIVE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.warningSoft,
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("counter_again_badge")
                    ) {
                        Text(
                            text = state.againCount.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = colors.warning,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${state.completedCount} / ${state.initialTotal}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.foreground
                        )
                        AnimatedVisibility(visible = state.gamificationEnabled && state.comboMultiplier >= 2) {
                            ShadcnBadge(
                                text = "x${state.comboMultiplier}",
                                variant = ShadcnBadgeVariant.Success,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.successSoft,
                        border = BorderStroke(1.dp, colors.success.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("counter_known_badge")
                    ) {
                        Text(
                            text = state.knownCount.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = colors.success,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            when (state.phase) {
                StudyPhase.LOADING -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                }

                StudyPhase.EMPTY -> {
                    val emptySub = when (state.focusFilter) {
                        StudyFocus.NEW_ONLY -> stringResource(R.string.study_empty_new_subtitle)
                        StudyFocus.HARD_ONLY -> stringResource(R.string.study_empty_hard_subtitle)
                        StudyFocus.DEFAULT -> stringResource(R.string.study_empty_subtitle)
                    }
                    SessionMessageCard(
                        title = stringResource(R.string.study_empty_title),
                        subtitle = emptySub,
                        actionLabel = stringResource(R.string.study_back_to_decks),
                        onAction = onExit
                    )
                }

                StudyPhase.FINISHED -> {
                    SessionFinishedCard(
                        completed = state.completedCount,
                        accuracyPercent = state.accuracyPercent,
                        gamificationEnabled = state.gamificationEnabled,
                        showHearts = state.showHeartsUi,
                        sessionXpEarned = state.sessionXpEarned,
                        sessionCoinsEarned = state.sessionCoinsEarned,
                        heartsRemaining = state.heartsRemaining,
                        onBack = onExit
                    )
                }

                StudyPhase.ACTIVE -> {
                    val currentCard = state.currentCard ?: return@Column
                    val nextCard = state.nextCard

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        val stageWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(320f)
                        val dragFraction = (activeOffset.x / swipeThresholdPx).coerceIn(-1f, 1f)
                        val absFraction = abs(dragFraction)

                        val flipRotation by animateFloatAsState(
                            targetValue = if (state.isFlashcardRevealed && currentCard.payload is CardPayload.Flashcard) 180f else 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "card_flip"
                        )

                        val isAnsweredTest = currentCard.payload !is CardPayload.Flashcard && state.isCurrentTestAnswered
                        val answeredBorderTarget = if (state.currentTestWasCorrect) colors.success else colors.destructive
                        val answeredSurfaceTarget = if (state.currentTestWasCorrect) colors.successSoft else colors.destructiveSoft

                        val dynamicBorderColor = when {
                            isAnsweredTest && absFraction > 0.06f -> lerp(colors.border, answeredBorderTarget, absFraction)
                            !isAnsweredTest && dragFraction > 0.06f -> lerp(colors.border, colors.success, absFraction)
                            !isAnsweredTest && dragFraction < -0.06f -> lerp(colors.border, colors.warning, absFraction)
                            else -> colors.border
                        }
                        val dynamicSurfaceColor = when {
                            isAnsweredTest && absFraction > 0.06f -> lerp(colors.card, answeredSurfaceTarget, absFraction * 0.85f)
                            !isAnsweredTest && dragFraction > 0.06f -> lerp(colors.card, colors.successSoft, absFraction * 0.85f)
                            !isAnsweredTest && dragFraction < -0.06f -> lerp(colors.card, colors.warningSoft, absFraction * 0.85f)
                            else -> colors.card
                        }

                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Card Deck Stage (zero outer scroll conflict!)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                // Peeking next card smoothly lifting into place
                                if (nextCard != null) {
                                    val peekScale = 0.96f + (0.04f * absFraction)
                                    val peekY = 10f * (1f - absFraction)
                                    ShadcnCard(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(vertical = 8.dp)
                                            .graphicsLayer {
                                                scaleX = peekScale
                                                scaleY = peekScale
                                                translationY = with(density) { peekY.dp.toPx() }
                                                alpha = 0.72f + (0.28f * absFraction)
                                            },
                                        borderColor = colors.border,
                                        containerColor = colors.card
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            ShadcnBadge(
                                                text = nextCard.cardType.badgeLabel,
                                                variant = ShadcnBadgeVariant.Secondary
                                            )
                                            CardStatusBadge(
                                                repetitions = nextCard.entity.repetitions,
                                                lapses = nextCard.entity.lapses
                                            )
                                        }
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (nextCard.cardType.isListening) "Аудиозадание" else nextCard.summaryTitle(),
                                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                                color = colors.foreground.copy(alpha = 0.8f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 3
                                            )
                                        }
                                    }
                                }

                                // Active Interactive Card with 2D Drag + Velocity Flick + 3D Flip
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(vertical = 8.dp)
                                        .pointerInput(currentCard.entity.id, state.cardGenerationKey) {
                                            if (currentCard.payload is CardPayload.Flashcard) {
                                                detectTapGestures(
                                                    onTap = {
                                                        if (!isAnimatingOut && !isDragging) {
                                                            viewModel.toggleFlashcardFlip()
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                        .pointerInput(currentCard.entity.id, state.cardGenerationKey) {
                                            val velocityTracker = VelocityTracker()
                                            var trackedOffset = Offset.Zero
                                            detectDragGestures(
                                                onDragStart = {
                                                    if (!latestState.canSwipeToRate || isAnimatingOut) return@detectDragGestures
                                                    velocityTracker.resetTracking()
                                                    trackedOffset = Offset.Zero
                                                    isDragging = true
                                                    dragLiveOffset = cardOffset.value
                                                },
                                                onDragEnd = {
                                                    if (!isDragging) return@detectDragGestures
                                                    val currentDrag = dragLiveOffset
                                                    val velX = velocityTracker.calculateVelocity().x
                                                    val shouldSwipeRight = currentDrag.x >= swipeThresholdPx ||
                                                        (velX >= flickVelocityPx && currentDrag.x > swipeThresholdPx * 0.35f)
                                                    val shouldSwipeLeft = currentDrag.x <= -swipeThresholdPx ||
                                                        (velX <= -flickVelocityPx && currentDrag.x < -swipeThresholdPx * 0.35f)

                                                    when {
                                                        shouldSwipeRight -> performCommitSwipe(true, stageWidthPx, currentDrag)
                                                        shouldSwipeLeft -> performCommitSwipe(false, stageWidthPx, currentDrag)
                                                        else -> scope.launch {
                                                            isDragging = false
                                                            crossedThreshold = false
                                                            cardOffset.snapTo(currentDrag)
                                                            cardOffset.animateTo(
                                                                targetValue = Offset.Zero,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                    stiffness = Spring.StiffnessMedium
                                                                )
                                                            )
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    if (!isDragging) return@detectDragGestures
                                                    val currentDrag = dragLiveOffset
                                                    scope.launch {
                                                        isDragging = false
                                                        crossedThreshold = false
                                                        cardOffset.snapTo(currentDrag)
                                                        cardOffset.animateTo(Offset.Zero, spring())
                                                    }
                                                },
                                                onDrag = { change, dragAmount ->
                                                    if (!latestState.canSwipeToRate || isAnimatingOut) return@detectDragGestures
                                                    change.consume()
                                                    trackedOffset += dragAmount
                                                    velocityTracker.addPosition(change.uptimeMillis, trackedOffset)
                                                    val updated = dragLiveOffset + dragAmount
                                                    dragLiveOffset = updated
                                                    val nowCrossed = abs(updated.x) >= swipeThresholdPx
                                                    if (nowCrossed && !crossedThreshold) {
                                                        crossedThreshold = true
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    } else if (!nowCrossed && crossedThreshold) {
                                                        crossedThreshold = false
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("study_active_card")
                                ) {
                                    val showBackFace = currentCard.payload is CardPayload.Flashcard && flipRotation > 90f

                                    ShadcnCard(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                translationX = activeOffset.x
                                                translationY = activeOffset.y * 0.45f
                                                rotationZ = (activeOffset.x / stageWidthPx) * 22f
                                                if (currentCard.payload is CardPayload.Flashcard) {
                                                    rotationY = flipRotation
                                                    cameraDistance = 12f * density.density
                                                }
                                            }
                                            .graphicsLayer {
                                                // Mirror back face horizontally so text reads left-to-right
                                                if (showBackFace) rotationY = 180f
                                            },
                                        borderColor = dynamicBorderColor,
                                        containerColor = dynamicSurfaceColor
                                    ) {
                                        // Card Top Header (type badge + status + Edit + Exclude + TTS)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                ShadcnBadge(
                                                    text = currentCard.cardType.badgeLabel,
                                                    variant = ShadcnBadgeVariant.Secondary
                                                )
                                                CardStatusBadge(
                                                    repetitions = currentCard.entity.repetitions,
                                                    lapses = currentCard.entity.lapses
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { viewModel.openEditCurrentCard() },
                                                    modifier = Modifier.testTag("study_edit_card_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Edit,
                                                        contentDescription = stringResource(R.string.study_edit_card_cd),
                                                        tint = colors.mutedForeground,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { viewModel.excludeCurrentCard() },
                                                    modifier = Modifier.testTag("study_exclude_card_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.VisibilityOff,
                                                        contentDescription = stringResource(R.string.study_exclude_card_cd),
                                                        tint = colors.mutedForeground,
                                                        modifier = Modifier.size(19.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { viewModel.speakCurrentCard() },
                                                    modifier = Modifier.testTag("study_tts_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                                        contentDescription = stringResource(R.string.study_tts_cd),
                                                        tint = colors.foreground,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Swipe Overlay Stamp while dragging
                                        if (absFraction > 0.22f && state.canSwipeToRate) {
                                            val isRight = dragFraction > 0f
                                            val isSwipeBoolFirst = currentCard.payload is CardPayload.SwipeBool && !state.swipeBoolAnswered
                                            val isAnsweredTest = currentCard.payload !is CardPayload.Flashcard && state.isCurrentTestAnswered
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = if (isRight) Arrangement.Start else Arrangement.End
                                            ) {
                                                ShadcnBadge(
                                                    text = when {
                                                        isSwipeBoolFirst && isRight -> "ВЕРНО"
                                                        isSwipeBoolFirst && !isRight -> "ОШИБКА"
                                                        isAnsweredTest -> "ДАЛЬШЕ"
                                                        isRight -> "ЗНАЮ"
                                                        else -> "ПОВТОРИТЬ"
                                                    },
                                                    variant = when {
                                                        isAnsweredTest -> ShadcnBadgeVariant.Secondary
                                                        isRight -> ShadcnBadgeVariant.Success
                                                        else -> ShadcnBadgeVariant.Warning
                                                    }
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        if (currentCard.payload is CardPayload.Flashcard) {
                                            if (showBackFace) {
                                                FlashcardBackFace(
                                                    payload = currentCard.payload,
                                                    explanation = currentCard.entity.explanation,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            } else {
                                                FlashcardFrontFace(
                                                    payload = currentCard.payload,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        } else {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f)
                                                    .verticalScroll(rememberScrollState()),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                StudyCardBody(
                                                    payload = currentCard.payload,
                                                    explanation = currentCard.entity.explanation,
                                                    state = state,
                                                    onTogglePoolToken = viewModel::toggleWordOrderTokenFromPool,
                                                    onReturnSelectedToken = viewModel::returnWordOrderTokenToPool,
                                                    onClearTokens = viewModel::clearWordOrderSelection,
                                                    onSpeakNormal = { viewModel.speakCurrentCard(slow = false) },
                                                    onSpeakSlow = { viewModel.speakCurrentCard(slow = true) },
                                                    onOpenVolumePanel = viewModel::openVolumePanel
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Multiple-choice options cleanly below the card
                            when (val p = currentCard.payload) {
                                is CardPayload.ClozeMc -> {
                                    MultipleChoiceOptionsGrid(
                                        options = p.options,
                                        correctIndex = p.correctIndex,
                                        selectedIndex = state.selectedClozeOptionIndex,
                                        testTagPrefix = "cloze_option",
                                        onSelectOption = viewModel::selectClozeOption
                                    )
                                }
                                is CardPayload.ListeningMc -> {
                                    MultipleChoiceOptionsGrid(
                                        options = p.options,
                                        correctIndex = p.correctIndex,
                                        selectedIndex = state.selectedListeningMcOptionIndex,
                                        testTagPrefix = "listening_option",
                                        singleColumn = true,
                                        onSelectOption = viewModel::selectListeningMcOption
                                    )
                                }
                                else -> Unit
                            }

                            // Bottom Controls: Flashcard keeps [Повторить] [Undo] [Знаю]; ALL answered tests show [Undo] [Дальше]!
                            StudyBottomControls(
                                payload = currentCard.payload,
                                state = state,
                                onCheckWordOrder = viewModel::checkWordOrder,
                                onUndo = viewModel::undoLastSwipe,
                                onSwipeLeft = { performCommitSwipe(false, stageWidthPx, activeOffset) },
                                onSwipeRight = { performCommitSwipe(true, stageWidthPx, activeOffset) },
                                onAdvanceTest = {
                                    performCommitSwipe(
                                        state.currentTestWasCorrect,
                                        stageWidthPx,
                                        Offset.Zero
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )
    }

    if (state.showOutOfHeartsDialog) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = colors.card,
            titleContentColor = colors.foreground,
            textContentColor = colors.mutedForeground,
            shape = RoundedCornerShape(12.dp),
            title = {
                Text(
                    text = stringResource(R.string.study_out_of_hearts_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.study_out_of_hearts_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                ShadcnButton(
                    text = stringResource(R.string.study_continue_no_xp),
                    onClick = viewModel::continueWithoutXpBonus,
                    modifier = Modifier.testTag("continue_no_xp_button")
                )
            },
            dismissButton = {
                ShadcnButton(
                    text = stringResource(R.string.study_finish_session),
                    onClick = {
                        viewModel.dismissOutOfHeartsAndFinish()
                        onExit()
                    },
                    variant = ShadcnButtonVariant.Ghost,
                    modifier = Modifier.testTag("finish_out_of_hearts_button")
                )
            }
        )
    }

    state.editingTarget?.let { target ->
        CardEditorDialog(
            studyCard = target.studyCard,
            isDerivedListeningWarning = target.isDerivedListeningWarning,
            onDismiss = viewModel::dismissEditCard,
            onSave = viewModel::saveEditedCard
        )
    }
}

@Composable
private fun CardStatusBadge(repetitions: Int, lapses: Int) {
    when {
        repetitions >= 1 -> ShadcnBadge(
            text = stringResource(R.string.study_status_learned),
            variant = ShadcnBadgeVariant.Success
        )
        lapses >= 1 -> ShadcnBadge(
            text = stringResource(R.string.study_status_review),
            variant = ShadcnBadgeVariant.Warning
        )
        else -> ShadcnBadge(
            text = stringResource(R.string.study_status_new),
            variant = ShadcnBadgeVariant.Outline
        )
    }
}

@Composable
private fun MultipleChoiceOptionsGrid(
    options: List<String>,
    correctIndex: Int,
    selectedIndex: Int?,
    testTagPrefix: String,
    singleColumn: Boolean = false,
    onSelectOption: (Int) -> Unit
) {
    val colors = ShadcnTheme.colors
    val rows = options.mapIndexed { index, option -> index to option }
        .chunked(if (singleColumn) 1 else 2)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { (index, option) ->
                    val isAnswered = selectedIndex != null
                    val isCorrect = index == correctIndex
                    val isSelected = index == selectedIndex

                    val bg = when {
                        !isAnswered -> colors.card
                        isCorrect -> colors.successSoft
                        isSelected -> colors.destructiveSoft
                        else -> colors.muted
                    }
                    val border = when {
                        !isAnswered -> colors.border
                        isCorrect -> colors.success
                        isSelected -> colors.destructive
                        else -> colors.border
                    }
                    val fg = when {
                        !isAnswered -> colors.foreground
                        isCorrect -> colors.success
                        isSelected -> colors.destructive
                        else -> colors.mutedForeground
                    }

                    Surface(
                        onClick = { onSelectOption(index) },
                        enabled = !isAnswered,
                        shape = RoundedCornerShape(8.dp),
                        color = bg,
                        border = BorderStroke(1.dp, border),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("${testTagPrefix}_$index")
                    ) {
                        Box(
                            contentAlignment = if (singleColumn) Alignment.CenterStart else Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = fg,
                                textAlign = if (singleColumn) TextAlign.Start else TextAlign.Center
                            )
                        }
                    }
                }
                if (!singleColumn && rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StudyBottomControls(
    payload: CardPayload,
    state: StudyUiState,
    onCheckWordOrder: () -> Unit,
    onUndo: () -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    onAdvanceTest: () -> Unit
) {
    val colors = ShadcnTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            (payload is CardPayload.WordOrder || payload is CardPayload.ListeningOrder) && !state.wordOrderChecked -> {
                ShadcnButton(
                    text = stringResource(R.string.study_check_answer),
                    onClick = onCheckWordOrder,
                    enabled = state.wordOrderSelected.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("study_check_button")
                )
            }

            payload is CardPayload.SwipeBool && !state.swipeBoolAnswered -> {
                SwipeActionPill(
                    label = "Ошибка",
                    icon = Icons.Outlined.Close,
                    isSuccess = false,
                    onClick = onSwipeLeft,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("swipe_left_button")
                )
                UndoRoundButton(enabled = state.canUndo, onClick = onUndo)
                SwipeActionPill(
                    label = "Верно",
                    icon = Icons.Outlined.Check,
                    isSuccess = true,
                    onClick = onSwipeRight,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("swipe_right_button")
                )
            }

            payload !is CardPayload.Flashcard && state.isCurrentTestAnswered -> {
                UndoRoundButton(enabled = state.canUndo, onClick = onUndo)
                ShadcnButton(
                    text = stringResource(R.string.study_next_card),
                    onClick = onAdvanceTest,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("study_next_button")
                )
            }

            payload is CardPayload.Flashcard -> {
                SwipeActionPill(
                    label = "Повторить",
                    icon = Icons.Outlined.Close,
                    isSuccess = false,
                    onClick = onSwipeLeft,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rate_again_button")
                )
                UndoRoundButton(enabled = state.canUndo, onClick = onUndo)
                SwipeActionPill(
                    label = "Знаю",
                    icon = Icons.Outlined.Check,
                    isSuccess = true,
                    onClick = onSwipeRight,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rate_good_button")
                )
            }

            else -> {
                UndoRoundButton(enabled = state.canUndo, onClick = onUndo)
                Text(
                    text = "Выберите ответ выше, чтобы продолжить",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SwipeActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSuccess: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShadcnTheme.colors
    val container = if (isSuccess) colors.success else colors.warningSoft
    val content = if (isSuccess) androidx.compose.ui.graphics.Color.White else colors.warning
    val border = if (isSuccess) null else BorderStroke(1.dp, colors.warning.copy(alpha = 0.65f))

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = container,
        contentColor = content,
        border = border,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.heightIn(min = 52.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun UndoRoundButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = ShadcnTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = colors.card,
        contentColor = if (enabled) colors.foreground else colors.mutedForeground.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, colors.border),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(50.dp)
            .testTag("study_undo_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.Undo,
                contentDescription = stringResource(R.string.study_undo_cd),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SessionFinishedCard(
    completed: Int,
    accuracyPercent: Int,
    gamificationEnabled: Boolean,
    showHearts: Boolean,
    sessionXpEarned: Int,
    sessionCoinsEarned: Int,
    heartsRemaining: Int,
    onBack: () -> Unit
) {
    val colors = ShadcnTheme.colors
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = stringResource(R.string.study_session_done_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.foreground
                )
                Text(
                    text = stringResource(R.string.study_session_done_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShadcnBadge(text = "Пройдено: $completed", variant = ShadcnBadgeVariant.Secondary)
                    ShadcnBadge(text = "Точность: $accuracyPercent%", variant = ShadcnBadgeVariant.Success)
                }
                if (gamificationEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShadcnBadge(text = "+$sessionXpEarned XP", variant = ShadcnBadgeVariant.Outline)
                        ShadcnBadge(text = "+$sessionCoinsEarned монет", variant = ShadcnBadgeVariant.Warning)
                    }
                }
                if (showHearts) {
                    ShadcnBadge(
                        text = "Осталось сердец: $heartsRemaining/${Sm2Scheduler.MAX_HEARTS}",
                        variant = if (heartsRemaining > 0) ShadcnBadgeVariant.Success else ShadcnBadgeVariant.Destructive
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                ShadcnButton(
                    text = stringResource(R.string.study_back_to_decks),
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_done_back_button")
                )
            }
        }
    }
}

@Composable
private fun SessionMessageCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = ShadcnTheme.colors
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        ShadcnCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.foreground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                ShadcnButton(
                    text = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

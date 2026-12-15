// The step pages (heading, centered column, button row) are adapted from HyperIsland
// (1812z/HyperIsland, compose/page/onboarding/OnboardingPage.kt).
// Copyright (C) 2026 1812z and HyperIsland contributors, GPL-3.0-only.
// Modified by Lucas04-nhr, 2026: own steps, page transitions, and start and finish pages;
// agreeing needs the code shown in the statement after a wait.
// SPDX-License-Identifier: GPL-3.0-only

@file:JvmName("OnboardingScreen")

package io.github.local.esimh4probe

import androidx.activity.compose.setContent
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.local.esimh4ui.AppMiuixTheme
import io.github.local.esimh4ui.MiuixCard
import io.github.local.esimh4ui.ThemeConfig
import kotlin.math.hypot
import kotlin.math.max
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.window.WindowDialog

private const val INTRO_MS = 1800
private const val OUTRO_MS = 1000
private const val REVEAL_MS = 600
private const val SLIDE_MS = 400

/** How long the end of the statement shows a progress bar before the code. */
private const val CODE_WAIT_MS = 10_000L

/**
 * What [OnboardingActivity] shows; the activity writes it on the UI thread.
 *
 * @param code the code shown inside the statement until the user agreed.
 * @param introPlayed true when the activity was rebuilt: the start page then skips its animation.
 */
class OnboardingState(initialStep: Int, val code: String, var introPlayed: Boolean) {
    var step by mutableIntStateOf(initialStep)
        private set

    /** The last step change opened or closed the circle around the start page's button. */
    var revealing by mutableStateOf(false)
        private set

    /** The user scrolled to the end of the statement. */
    var statementRead by mutableStateOf(false)

    /** How much of the wait for the code has passed; it starts at the end of the statement. */
    var codeWaitedMs by mutableLongStateOf(0L)

    /** The wait is over and the code is visible. */
    val codeShown by derivedStateOf { codeWaitedMs >= CODE_WAIT_MS }

    /** The user agreed already and only came back to the statement. */
    var accepted by mutableStateOf(false)

    /** The finish page plays its closing animation, then the app opens. */
    var closing by mutableStateOf(false)
        private set

    fun close() {
        closing = true
    }

    fun moveTo(target: Int) {
        if (target == step) return
        revealing = step == Onboarding.STEP_START || target == Onboarding.STEP_START
        step = target
    }
}

/** The page of [OnboardingActivity]: a setup wizard like the one of a new Xiaomi phone. */
fun setOnboardingContent(activity: OnboardingActivity, state: OnboardingState) {
    activity.setContent {
        val controller = remember {
            ThemeController(if (ThemeConfig.dynamicColor) ColorSchemeMode.MonetSystem else ColorSchemeMode.System)
        }
        AppMiuixTheme(controller = controller) {
            // Center of the start page's button, where the next page opens from
            var revealCenter by remember { mutableStateOf(Offset.Unspecified) }
            AnimatedContent(
                targetState = state.step,
                modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface),
                transitionSpec = { stepTransition() },
                label = "onboardingStep",
            ) { step ->
                when (step) {
                    Onboarding.STEP_START -> StartPage(
                        state = state,
                        onButtonPlaced = { revealCenter = it.center },
                        onNext = { activity.next() },
                    )
                    Onboarding.STEP_DONE -> DonePage(
                        closing = state.closing,
                        onOpen = { activity.next() },
                        onClosed = { activity.openApp() },
                    )
                    else -> Box(circularReveal(state.revealing) { revealCenter }) {
                        if (step == Onboarding.STEP_LEGAL) {
                            LegalStep(activity, state)
                        } else {
                            InfoStep(activity, step)
                        }
                    }
                }
            }
        }
    }
}

/** The start page stays under the circle, the finish page fades in, all others slide. */
private fun AnimatedContentTransitionScope<Int>.stepTransition(): ContentTransform {
    val from = initialState
    val to = targetState
    return when {
        from == Onboarding.STEP_START || to == Onboarding.STEP_START -> ContentTransform(
            targetContentEnter = EnterTransition.None,
            // Practically opaque: keeps the old page until the circle is done
            initialContentExit = fadeOut(tween(REVEAL_MS), targetAlpha = 0.999f),
            targetContentZIndex = to.toFloat(),
            sizeTransform = null,
        )
        from == Onboarding.STEP_DONE || to == Onboarding.STEP_DONE -> ContentTransform(
            targetContentEnter = fadeIn(tween(SLIDE_MS)),
            initialContentExit = fadeOut(tween(SLIDE_MS)),
            targetContentZIndex = to.toFloat(),
            sizeTransform = null,
        )
        else -> {
            val direction = if (to > from) 1 else -1
            ContentTransform(
                targetContentEnter = slideInHorizontally(tween(SLIDE_MS)) { it * direction },
                initialContentExit = slideOutHorizontally(tween(SLIDE_MS)) { -it * direction },
                targetContentZIndex = to.toFloat(),
                sizeTransform = null,
            )
        }
    }
}

/** Shows the page through a circle that grows from [center] on enter and shrinks on exit. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
private fun AnimatedContentScope.circularReveal(revealing: Boolean, center: () -> Offset): Modifier {
    val progress = transition.animateFloat(
        transitionSpec = { tween(if (revealing) REVEAL_MS else SLIDE_MS, easing = FastOutSlowInEasing) },
        label = "onboardingReveal",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    if (!revealing) return Modifier
    val path = remember { Path() }
    return Modifier.drawWithContent {
        val p = progress.value
        if (p >= 1f) {
            drawContent()
            return@drawWithContent
        }
        val c = center().let { if (it == Offset.Unspecified) Offset(size.width / 2f, size.height * 0.8f) else it }
        val radius = p * hypot(max(c.x, size.width - c.x), max(c.y, size.height - c.y))
        path.reset()
        path.addOval(Rect(c, radius))
        clipPath(path) { this@drawWithContent.drawContent() }
    }
}

/** Where [value] is between [from] and [to], as an eased 0..1. */
private fun phase(value: Float, from: Float, to: Float): Float =
    FastOutSlowInEasing.transform(((value - from) / (to - from)).coerceIn(0f, 1f))

/** A ring of light that spreads from [center] while [progress] goes from 0 to 1, and returns on the way back. */
private fun Modifier.lightRing(color: Color, progress: () -> Float, center: (Size) -> Offset): Modifier = drawBehind {
    val p = progress()
    if (p <= 0f || p >= 1f) return@drawBehind
    val c = center(size)
    val radius = p * size.height
    drawCircle(
        brush = Brush.radialGradient(
            0.5f to Color.Transparent,
            0.8f to color.copy(alpha = 0.3f * (1f - p)),
            1f to Color.Transparent,
            center = c,
            radius = radius,
        ),
        radius = radius,
        center = c,
    )
}

/** The logo's part of the intro: fades in and grows. Backwards in the outro. */
private fun Modifier.introIcon(value: () -> Float): Modifier = graphicsLayer {
    val p = phase(value(), 0.1f, 0.6f)
    alpha = p
    scaleX = 0.85f + 0.15f * p
    scaleY = 0.85f + 0.15f * p
}

/** The text's part of the intro: fades in and rises. Backwards in the outro. */
private fun Modifier.introText(value: () -> Float): Modifier = graphicsLayer {
    val p = phase(value(), 0.3f, 0.8f)
    alpha = p
    translationY = (1f - p) * 30.dp.toPx()
}

/** The button's part of the intro: fades in. Backwards in the outro. */
private fun Modifier.introButton(value: () -> Float): Modifier = graphicsLayer {
    alpha = phase(value(), 0.65f, 1f)
}

@Composable
private fun rememberFullScreenTexture(): TextureSettings =
    remember { TextureSettings().apply { fullScreen = true } }

/** The first page: light spreads from the logo, then the name and the round button appear. */
@Composable
private fun StartPage(state: OnboardingState, onButtonPlaced: (Rect) -> Unit, onNext: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val isDark = isSystemInDarkTheme()
    val nameBrush = rememberNameBrush(isDark)
    val intro = remember { Animatable(if (state.introPlayed) 1f else 0f) }
    LaunchedEffect(Unit) {
        intro.animateTo(1f, tween(INTRO_MS, easing = LinearEasing))
        state.introPlayed = true
    }
    val ready by remember { derivedStateOf { intro.value >= 0.85f } }
    BgEffectBackground(
        isDark = isDark,
        surface = colors.surface,
        modifier = Modifier.fillMaxSize(),
        alpha = { phase(intro.value, 0f, 0.7f) },
        settings = rememberFullScreenTexture(),
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .lightRing(
                    color = colors.primary,
                    progress = { phase(intro.value, 0f, 0.8f) },
                    center = { Offset(it.width / 2f, it.height * 0.36f) },
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(3f))
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_launcher_monochrome),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier
                    .size(144.dp)
                    .introIcon { intro.value }
                    .brushTint(nameBrush),
            )
            BasicText(
                text = stringResource(R.string.app_name),
                modifier = Modifier.introText { intro.value },
                style = TextStyle(
                    brush = nameBrush,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(Modifier.weight(4f))
            Box(
                modifier = Modifier
                    .introButton { intro.value }
                    .size(64.dp)
                    .onGloballyPositioned { onButtonPlaced(it.boundsInRoot()) }
                    .clip(CircleShape)
                    .background(colors.surfaceContainer.copy(alpha = 0.6f))
                    .clickable(enabled = ready, role = Role.Button, onClick = onNext),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(io.github.local.esimh4ui.R.drawable.ic_chevron_right_24),
                    contentDescription = stringResource(R.string.onboarding_next),
                    tint = colors.onSurface,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * The last page: the same light behind a check mark, and the button that opens the app. [closing]
 * plays the start page's intro backwards down to the plain background, then calls [onClosed].
 */
@Composable
private fun DonePage(closing: Boolean, onOpen: () -> Unit, onClosed: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val visible = remember { Animatable(1f) }
    var iconCenter by remember { mutableStateOf(Offset.Unspecified) }
    LaunchedEffect(closing) {
        if (!closing) return@LaunchedEffect
        visible.animateTo(0f, tween(OUTRO_MS, easing = LinearEasing))
        onClosed()
    }
    BgEffectBackground(
        isDark = isSystemInDarkTheme(),
        surface = colors.surface,
        modifier = Modifier.fillMaxSize(),
        alpha = { phase(visible.value, 0f, 0.7f) },
        settings = rememberFullScreenTexture(),
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .lightRing(
                    color = colors.primary,
                    progress = { phase(visible.value, 0f, 0.8f) },
                    center = { if (iconCenter == Offset.Unspecified) Offset(it.width / 2f, it.height * 0.4f) else iconCenter },
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                StepHeading(
                    icon = R.drawable.ic_check_circle_24,
                    title = stringResource(R.string.onboarding_done_title),
                    subtitle = stringResource(R.string.onboarding_done_text),
                    iconModifier = Modifier
                        .onGloballyPositioned { iconCenter = it.boundsInRoot().center }
                        .introIcon { visible.value },
                    textModifier = Modifier.introText { visible.value },
                )
            }
            TextButton(
                text = stringResource(R.string.onboarding_open),
                onClick = onOpen,
                modifier = Modifier
                    .introButton { visible.value }
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

/** The welcome and setup steps: cards to read, with back and continue below. */
@Composable
private fun InfoStep(activity: OnboardingActivity, step: Int) {
    val setup = step == Onboarding.STEP_SETUP
    StepScaffold(
        icon = if (setup) R.drawable.ic_settings_24 else R.drawable.ic_sim_card_24,
        title = Onboarding.title(activity, step),
        subtitle = if (setup) stringResource(R.string.onboarding_setup_subtitle) else null,
        controls = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(
                    text = stringResource(R.string.onboarding_previous),
                    onClick = { activity.previous() },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.onboarding_next),
                    onClick = { activity.next() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        },
    ) {
        SectionCards(remember { Onboarding.sections(activity, step) })
    }
}

/**
 * The statement, with the code below its last section. Reaching the end starts the wait for the
 * code; the agree button works once the code is visible and then asks for it.
 */
@Composable
private fun LegalStep(activity: OnboardingActivity, state: OnboardingState) {
    // Fixed while the page is shown, so that it does not change while it slides away after agreeing
    val accepted = remember { state.accepted }
    var askCode by remember { mutableStateOf(false) }
    LaunchedEffect(state.statementRead) {
        if (accepted || !state.statementRead) return@LaunchedEffect
        // Counts frame times: an animation would end at once when the system animations are off
        var last = withFrameMillis { it }
        while (!state.codeShown) {
            val now = withFrameMillis { it }
            state.codeWaitedMs += now - last
            last = now
        }
    }
    StepScaffold(
        icon = R.drawable.ic_shield_24,
        title = Onboarding.title(activity, Onboarding.STEP_LEGAL),
        subtitle = if (accepted) null else stringResource(R.string.onboarding_legal_subtitle),
        onEndReached = { activity.onStatementRead() },
        controls = {
            if (accepted) {
                TextButton(
                    text = stringResource(R.string.onboarding_next),
                    onClick = { activity.next() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            } else {
                TextButton(
                    text = stringResource(
                        if (state.statementRead) R.string.onboarding_agree else R.string.onboarding_scroll_hint,
                    ),
                    onClick = { askCode = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.codeShown,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
                TextButton(
                    text = stringResource(R.string.onboarding_decline),
                    onClick = { activity.decline() },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
    ) {
        SectionCards(remember { Onboarding.legal(activity) })
        if (!accepted) {
            SmallTitle(text = stringResource(R.string.onboarding_code_title))
            MiuixCard {
                CardText(stringResource(R.string.onboarding_code_text))
                CodeOrProgress(state)
            }
        }
    }
    CodeDialog(
        show = askCode,
        code = state.code,
        onDismiss = { askCode = false },
        onConfirm = { input ->
            askCode = false
            activity.agree(input)
        },
    )
}

/** The code, or the progress bar of the wait for it. */
@Composable
private fun CodeOrProgress(state: OnboardingState) {
    val shown = state.codeShown
    Box(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Invisible digits keep the height, so that the page does not move when the code appears
        Text(
            text = if (shown) state.code else "0".repeat(AgreementCode.LENGTH),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (shown) Modifier else Modifier.alpha(0f).clearAndSetSemantics {}),
            color = MiuixTheme.colorScheme.primary,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center,
        )
        if (!shown) {
            val waited = state.codeWaitedMs
            val secondsLeft = ((CODE_WAIT_MS - waited + 999) / 1000).toInt()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_code_wait, secondsLeft),
                        modifier = Modifier.weight(1f),
                        fontSize = 14.sp,
                    )
                    Text(
                        text = "${waited * 100 / CODE_WAIT_MS}%",
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = waited.toFloat() / CODE_WAIT_MS,
                )
            }
        }
    }
}

@Composable
private fun CodeDialog(show: Boolean, code: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    // Empty again each time the dialog opens
    var input by remember(show) { mutableStateOf("") }
    val matches = AgreementCode.matches(code, input)
    WindowDialog(
        show = show,
        title = stringResource(R.string.onboarding_code_dialog_title),
        summary = stringResource(R.string.onboarding_code_dialog_text),
        onDismissRequest = onDismiss,
    ) {
        Column {
            TextField(
                value = input,
                onValueChange = { text -> input = text.filter { it in '0'..'9' }.take(AgreementCode.LENGTH) },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.onboarding_code_title),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
            if (!matches && input.length == AgreementCode.LENGTH) {
                Text(
                    text = stringResource(R.string.onboarding_code_wrong),
                    modifier = Modifier.padding(top = 8.dp),
                    color = MiuixTheme.colorScheme.error,
                    fontSize = 14.sp,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.onboarding_next),
                    onClick = { onConfirm(input) },
                    modifier = Modifier.weight(1f),
                    enabled = matches,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

/** A step: icon, title and [content] in a scrolling column, with [controls] fixed below it. */
@Composable
private fun StepScaffold(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String?,
    controls: @Composable ColumnScope.() -> Unit,
    onEndReached: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    if (onEndReached != null) {
        LaunchedEffect(scroll) {
            // maxValue is Int.MAX_VALUE until the column has been measured
            snapshotFlow { scroll.maxValue != Int.MAX_VALUE && scroll.value >= scroll.maxValue }.first { it }
            onEndReached()
        }
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val contentWidth = if (maxWidth >= 600.dp) maxWidth * 0.6f else maxWidth
        Column(Modifier.width(contentWidth)) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 6.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 56.dp, bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StepHeading(icon, title, subtitle)
                }
                content()
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
                content = controls,
            )
        }
    }
}

@Composable
private fun StepHeading(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String?,
    iconModifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
) {
    Icon(
        imageVector = ImageVector.vectorResource(icon),
        contentDescription = null,
        tint = MiuixTheme.colorScheme.primary,
        modifier = iconModifier.size(70.dp),
    )
    Spacer(Modifier.height(18.dp))
    Text(
        text = title,
        modifier = textModifier,
        style = MiuixTheme.textStyles.title1,
        textAlign = TextAlign.Center,
    )
    if (subtitle != null) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            modifier = textModifier.widthIn(max = 460.dp),
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SectionCards(sections: List<InfoPageActivity.Section>) {
    for (section in sections) {
        SmallTitle(text = section.title)
        MiuixCard { CardText(section.note.orEmpty()) }
    }
}

@Composable
private fun CardText(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 14.sp,
    )
}

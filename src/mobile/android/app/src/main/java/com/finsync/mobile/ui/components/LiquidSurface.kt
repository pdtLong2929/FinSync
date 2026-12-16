package com.finsync.mobile.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.finsync.mobile.R
import com.finsync.mobile.ui.theme.DockTokens
import com.finsync.mobile.ui.theme.LayoutTokens
import com.finsync.mobile.ui.theme.LiquidTokens
import com.finsync.mobile.ui.theme.MetalTokens
import com.finsync.mobile.ui.theme.Space
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

internal object LiquidSurfaceTokens {
    val radius = RoundedCornerShape(26.dp)
    val rim = Color(0xFFFEFDFF)
    val porcelain = Color(0xFFFDFBFF)
    val porcelainEdge = Color(0xFFE4DFF1)
    val shade = Color(0xFFA497D3)
    val violet = Color(0xFF8953F4)
    val contour = Color(0xFFB7ABD9)
    val readingElevation = 3.dp
    val bevel = 1.dp
    val backingOffset = 5.dp
    const val backingScale = 0.965f
    const val pressScale = 0.985f
    const val pressDuration = 120
}

internal object ChromeNavigationTokens {
    val icon = 24.dp
    val indicatorWidth = 44.dp
    val indicatorHeight = 32.dp
    val minimumTarget = 64.dp
    val gap = 4.dp
    val outerInset = 12.dp
    val innerInset = 8.dp
    val dockShape = RoundedCornerShape(24.dp)
    val tileShape = RoundedCornerShape(16.dp)
    val indicatorShape = RoundedCornerShape(12.dp)
}

internal val LocalAtmosphereProvided = compositionLocalOf { false }

@Composable
fun Modifier.liquidAtmosphere(): Modifier {
    if (LocalAtmosphereProvided.current) return this
    val image = ImageBitmap.imageResource(R.drawable.finsync_spatial_atmosphere)
    return drawWithCache {
        val scene = IntSize(image.width, (image.height * 0.86f).roundToInt())
        val scale = max(size.width / scene.width, size.height / scene.height)
        val drawn = IntSize((scene.width * scale).roundToInt(), (scene.height * scale).roundToInt())
        val offset = IntOffset(
            ((size.width - drawn.width) / 2f).roundToInt(),
            ((size.height - drawn.height) / 2f).roundToInt(),
        )
        val veil = Brush.verticalGradient(
            0f to LiquidTokens.pearl.copy(alpha = 0.12f),
            0.45f to LiquidTokens.day.copy(alpha = 0.12f),
            1f to LiquidTokens.day.copy(alpha = 0.08f),
        )
        onDrawBehind {
            clipRect {
                drawImage(
                    image,
                    srcSize = scene,
                    dstOffset = offset,
                    dstSize = drawn,
                    filterQuality = FilterQuality.Low,
                )
                drawRect(veil)
            }
        }
    }
}

fun Modifier.liquidGlass(
    shape: Shape = LiquidSurfaceTokens.radius,
    elevation: Dp = LiquidSurfaceTokens.readingElevation,
    tint: Color = LiquidSurfaceTokens.porcelain,
): Modifier = shadow(
    elevation,
    shape,
    clip = false,
    ambientColor = LiquidSurfaceTokens.shade.copy(alpha = 0.25f),
    spotColor = LiquidSurfaceTokens.shade.copy(alpha = 0.4f),
)
    .clip(shape)
    .drawWithCache {
        val plane = Brush.linearGradient(
            listOf(LiquidSurfaceTokens.rim, tint, lerp(tint, LiquidTokens.lavender, 0.055f)),
            end = Offset(size.width * 0.75f, size.height),
        )
        val light = Brush.radialGradient(
            listOf(LiquidSurfaceTokens.rim.copy(alpha = 0.85f), Color.Transparent),
            center = Offset(size.width * 0.12f, -size.height * 0.15f),
            radius = size.width * 0.65f,
        )
        val innerLip = Path().apply {
            moveTo(size.width * 0.06f, size.height * 0.97f)
            cubicTo(
                size.width * 0.32f,
                size.height * 0.99f,
                size.width * 0.73f,
                size.height * 0.99f,
                size.width * 0.94f,
                size.height * 0.97f,
            )
        }
        onDrawBehind {
            drawRect(plane)
            drawRect(light)
            drawPath(
                innerLip,
                LiquidSurfaceTokens.contour.copy(alpha = 0.18f),
                style = Stroke(LiquidSurfaceTokens.bevel.toPx()),
            )
        }
    }
    .border(
        1.dp,
        Brush.linearGradient(
            listOf(
                LiquidSurfaceTokens.rim,
                LiquidSurfaceTokens.porcelainEdge.copy(alpha = 0.65f),
                LiquidSurfaceTokens.rim,
            ),
        ),
        shape,
    )

fun Modifier.spatialGlass(
    shape: Shape = LiquidSurfaceTokens.radius,
    prominent: Boolean = false,
): Modifier = clip(shape)
    .drawWithCache {
        val body = Brush.linearGradient(
            0f to LiquidSurfaceTokens.rim.copy(alpha = if (prominent) 0.78f else 0.94f),
            0.42f to LiquidTokens.pearl.copy(alpha = if (prominent) 0.68f else 0.84f),
            1f to LiquidTokens.mistLilac.copy(alpha = if (prominent) 0.64f else 0.80f),
            end = Offset(size.width, size.height),
        )
        val edgeLight = Brush.radialGradient(
            listOf(LiquidSurfaceTokens.rim.copy(alpha = 0.55f), Color.Transparent),
            Offset(size.width * 0.1f, 0f),
            size.width * 0.65f,
        )
        onDrawBehind {
            drawRect(body)
            drawRect(edgeLight)
        }
    }
    .border(
        LiquidSurfaceTokens.bevel,
        Brush.linearGradient(
            listOf(
                LiquidSurfaceTokens.rim,
                LiquidTokens.silver.copy(alpha = 0.5f),
                LiquidSurfaceTokens.rim.copy(alpha = 0.85f),
            ),
        ),
        shape,
    )

fun Modifier.liquidLens(shape: Shape = CircleShape): Modifier = shadow(
    8.dp,
    shape,
    clip = false,
    ambientColor = LiquidSurfaceTokens.violet.copy(alpha = 0.22f),
    spotColor = LiquidSurfaceTokens.shade.copy(alpha = 0.5f),
)
    .clip(shape)
    .drawWithCache {
        val w = size.width
        val h = size.height
        val body = Brush.linearGradient(
            0f to LiquidSurfaceTokens.rim,
            0.19f to LiquidTokens.silver,
            0.35f to Color(0xFFB4A7F0),
            0.62f to Color(0xFF957ADD),
            0.82f to LiquidTokens.lavender,
            1f to LiquidSurfaceTokens.rim,
            end = Offset(w * 0.7f, h),
        )
        val gleam = Brush.radialGradient(
            listOf(LiquidSurfaceTokens.rim.copy(alpha = 0.95f), Color.Transparent),
            Offset(w * 0.26f, h * 0.15f),
            w * 0.65f,
        )
        val lip = Path().apply {
            moveTo(0f, h * 0.24f)
            cubicTo(w * 0.3f, h * 0.01f, w * 0.7f, h * 0.35f, w, h * 0.16f)
        }
        onDrawBehind {
            drawRect(body)
            drawRect(gleam)
            drawPath(lip, LiquidSurfaceTokens.rim.copy(alpha = 0.6f), style = Stroke(0.7.dp.toPx()))
        }
    }
    .border(
        1.2.dp,
        Brush.linearGradient(listOf(LiquidSurfaceTokens.rim, LiquidTokens.lavender, LiquidSurfaceTokens.rim)),
        shape,
    )

fun Modifier.liquidSelected(action: Boolean = false): Modifier = drawWithCache {
    val body = if (action) {
        Brush.linearGradient(
            listOf(LiquidTokens.heroDeep, LiquidTokens.violet, LiquidTokens.heroDeep),
            end = Offset(size.width, size.height),
        )
    } else {
        Brush.linearGradient(
            0f to Color(0xFFB5A2EC),
            0.35f to Color(0xFF7960CE),
            0.72f to Color(0xFF7852D7),
            1f to Color(0xFFB38AFF),
            end = Offset(size.width * 0.4f, size.height),
        )
    }
    val gloss = Brush.radialGradient(
        listOf(LiquidSurfaceTokens.rim.copy(alpha = if (action) 0.22f else 0.6f), Color.Transparent),
        Offset(size.width * 0.25f, 0f),
        if (action) size.height * 0.9f else size.width * 0.7f,
    )
    val reflection = Path().apply {
        moveTo(0f, size.height * 0.2f)
        cubicTo(
            size.width * 0.25f,
            -size.height * 0.05f,
            size.width * 0.68f,
            size.height * 0.28f,
            size.width,
            size.height * 0.08f,
        )
    }
    val edge = Path().apply {
        moveTo(size.width * 0.08f, size.height * 0.94f)
        cubicTo(
            size.width * 0.32f,
            size.height * 0.99f,
            size.width * 0.7f,
            size.height * 0.99f,
            size.width * 0.92f,
            size.height * 0.94f,
        )
    }
    onDrawBehind {
        drawRect(body)
        drawRect(gloss)
        drawPath(
            reflection,
            LiquidSurfaceTokens.rim.copy(alpha = if (action) 0.24f else 0.38f),
            style = Stroke(LiquidSurfaceTokens.bevel.toPx()),
        )
        drawPath(edge, LiquidTokens.ice.copy(alpha = 0.42f), style = Stroke(LiquidSurfaceTokens.bevel.toPx()))
    }
}

fun Modifier.pearlChrome(): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val base = Brush.linearGradient(
        0f to LiquidTokens.pearl,
        0.22f to LiquidTokens.pearlSilver,
        0.36f to LiquidTokens.white,
        0.53f to LiquidTokens.mistLilac,
        0.69f to LiquidTokens.pearl,
        0.87f to LiquidTokens.pearlSilver,
        1f to LiquidTokens.mistBlue,
        start = Offset.Zero,
        end = Offset(w, h),
    )
    onDrawBehind { drawRect(base) }
}

@Composable
fun LiquidCard(
    modifier: Modifier = Modifier,
    foil: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier, propagateMinConstraints = true) {
        if (foil) {
            Box(
                Modifier.matchParentSize()
                    .graphicsLayer {
                        translationY = LiquidSurfaceTokens.backingOffset.toPx()
                        scaleX = LiquidSurfaceTokens.backingScale
                    }
                    .drawWithCache {
                        val thickness = LiquidSurfaceTokens.backingOffset.toPx() * 1.6f
                        val lip = Brush.verticalGradient(
                            listOf(LiquidTokens.silver, LiquidTokens.ice, LiquidTokens.silver),
                            startY = size.height - thickness,
                            endY = size.height,
                        )
                        onDrawBehind {
                            drawRoundRect(
                                lip,
                                Offset(0f, size.height - thickness),
                                Size(size.width, thickness),
                                CornerRadius(thickness / 2),
                            )
                        }
                    },
            )
        }
        Box(
            Modifier.fillMaxWidth()
                .then(if (foil) Modifier.spatialGlass(prominent = true) else Modifier.liquidGlass()),
        ) {
            if (foil) {
                Box(
                    Modifier.matchParentSize().drawWithCache {
                        val reflectedLight = Brush.radialGradient(
                            listOf(LiquidTokens.lavender.copy(alpha = 0.35f), Color.Transparent),
                            Offset(size.width * 0.83f, size.height * 0.78f),
                            size.width * 0.6f,
                        )
                        onDrawBehind { drawRect(reflectedLight) }
                    },
                )
                Image(
                    painterResource(R.drawable.overview_liquid_silver),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().graphicsLayer { alpha = 0.45f },
                    contentScale = ContentScale.FillBounds,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(Space.medium),
                verticalArrangement = Arrangement.spacedBy(Space.small),
                content = content,
            )
        }
    }
}

@Composable
fun FinanceCard(
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().liquidGlass(
            shape = LiquidTokens.panelShape,
            elevation = if (emphasized) DockTokens.elevation else LiquidSurfaceTokens.readingElevation,
            tint = if (emphasized) LiquidTokens.lilacTile else LiquidSurfaceTokens.porcelain,
        ),
        shape = LiquidTokens.panelShape,
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = LiquidTokens.ink,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.medium),
            verticalArrangement = Arrangement.spacedBy(Space.small),
            content = content,
        )
    }
}

@Composable
fun ChromeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && enabled) LiquidSurfaceTokens.pressScale else 1f,
        tween(LiquidSurfaceTokens.pressDuration),
        label = "chrome-press",
    )
    val finish = if (enabled) Modifier.liquidSelected(action = true) else Modifier.background(DockTokens.silver)
    Button(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = DockTokens.actionHeight)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(
                DockTokens.elevation,
                CircleShape,
                ambientColor = DockTokens.shadow.copy(alpha = 0.18f),
                spotColor = DockTokens.shadow.copy(alpha = 0.24f),
            )
            .clip(CircleShape)
            .then(finish)
            .border(
                BorderStroke(
                    DockTokens.edge,
                    Brush.linearGradient(
                        listOf(DockTokens.reflection, DockTokens.violetLight, DockTokens.lilac),
                    ),
                ),
                CircleShape,
            ),
        enabled = enabled,
        shape = CircleShape,
        interactionSource = interactions,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = DockTokens.onAction,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = DockTokens.text,
        ),
        content = content,
    )
}

@Composable
fun MetalOutlineButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = DockTokens.quickActionHeight)
            .liquidGlass(CircleShape, 2.dp),
        enabled = enabled,
        shape = CircleShape,
        border = null,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = LiquidTokens.ink,
        ),
        content = content,
    )
}

@Composable
fun MetalDialog(
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        title = title,
        text = text,
        modifier = Modifier.liquidGlass(RoundedCornerShape(28.dp)),
        containerColor = Color.Transparent,
        shape = RoundedCornerShape(28.dp),
    )
}

@Composable
fun MetalProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    accent: Color = LiquidTokens.violet,
) {
    val value = progress().coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(MetalTokens.chartHeight)
            .clip(RoundedCornerShape(50))
            .background(LiquidTokens.lilacTile)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(value)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(accent, lerp(accent, LiquidTokens.cyan, 0.25f), accent),
                    ),
                ),
        )
    }
}

@Composable
fun MetalEyebrow(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = MetalTokens.tracking),
        color = LiquidTokens.violet,
    )
}

@Composable
fun ChromeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    supportingText: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label,
        singleLine = singleLine,
        minLines = minLines,
        readOnly = readOnly,
        supportingText = supportingText,
        trailingIcon = trailingIcon,
        leadingIcon = leadingIcon,
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        enabled = enabled,
        visualTransformation = visualTransformation,
        textStyle = textStyle,
        shape = RoundedCornerShape(MetalTokens.fieldRadius),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = Color(0xFFF5F3FB),
            focusedContainerColor = LiquidTokens.pearl,
            unfocusedBorderColor = LiquidTokens.lineLight,
            focusedBorderColor = LiquidTokens.violet,
        ),
    )
}

@Composable
fun StatusPill(
    label: String,
    modifier: Modifier = Modifier,
    positive: Boolean = false,
    warning: Boolean = false,
    error: Boolean = false,
    accent: Boolean = false,
) {
    val (container, content) = when {
        error -> Color(0xFFF8E8EE) to LiquidTokens.expenseLight
        warning -> Color(0xFFFFF3E0) to Color(0xFF8C4C08)
        positive -> LiquidTokens.cyanTile to LiquidTokens.incomeLight
        accent -> LiquidTokens.violet to DockTokens.onAction
        else -> LiquidTokens.lilacTile to DockTokens.selectedText
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = content,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun CategoryBadgeIcon(
    name: String,
    tint: Color = LiquidTokens.lilacTile,
) {
    val lower = name.lowercase(Locale.ROOT)
    val iconRes = when {
        "food" in lower || "dining" in lower -> R.drawable.ic_category_food
        "transport" in lower || "travel" in lower -> R.drawable.ic_category_transport
        "shop" in lower -> R.drawable.ic_category_shopping
        "hous" in lower || "rent" in lower -> R.drawable.ic_category_housing
        "util" in lower || "bill" in lower -> R.drawable.ic_category_utilities
        "entertain" in lower -> R.drawable.ic_category_entertainment
        "health" in lower -> R.drawable.ic_category_health
        "edu" in lower -> R.drawable.ic_category_education
        "salary" in lower || "income" in lower -> R.drawable.ic_category_salary
        "gift" in lower -> R.drawable.ic_category_gift
        else -> R.drawable.ic_category_other
    }
    Box(
        Modifier
            .size(MetalTokens.badge)
            .liquidGlass(RoundedCornerShape(14.dp), 1.dp, tint),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
fun LiquidTopHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    backTestTag: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.medium, vertical = Space.small)
            .heightIn(min = LiquidTokens.minTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.small),
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(LiquidTokens.minTarget)
                    .then(if (backTestTag != null) Modifier.testTag(backTestTag) else Modifier),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = LiquidTokens.ink,
                )
            }
        }
        Text(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = LiquidTokens.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun LiquidPage(
    title: String,
    onBack: (() -> Unit)? = null,
    backTestTag: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    floatingActionButton: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        modifier = Modifier.liquidAtmosphere(),
        containerColor = Color.Transparent,
        topBar = { LiquidTopHeader(title, onBack, backTestTag, trailing) },
        bottomBar = { bottomBar?.invoke() },
        floatingActionButton = { floatingActionButton?.invoke() },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = LayoutTokens.maxContentWidth).fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(
                    start = Space.medium,
                    end = Space.medium,
                    top = Space.small,
                    bottom = Space.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

data class ChromeTab(
    val key: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
)

private fun Modifier.premiumDockSurface(): Modifier = shadow(
    DockTokens.elevation,
    ChromeNavigationTokens.dockShape,
    ambientColor = DockTokens.shadow.copy(alpha = 0.12f),
    spotColor = DockTokens.shadow.copy(alpha = 0.16f),
)
    .clip(ChromeNavigationTokens.dockShape)
    .drawWithCache {
        val plane = Brush.linearGradient(
            listOf(DockTokens.reflection, DockTokens.pearl, DockTokens.mist),
            end = Offset(size.width * 0.7f, size.height),
        )
        val gleam = Brush.radialGradient(
            listOf(DockTokens.reflection.copy(alpha = 0.60f), Color.Transparent),
            Offset(size.width * 0.20f, 0f),
            size.width * 0.65f,
        )
        onDrawBehind {
            drawRect(plane)
            drawRect(gleam)
        }
    }
    .border(
        DockTokens.edge,
        Brush.linearGradient(listOf(DockTokens.reflection, DockTokens.silver, DockTokens.reflection)),
        ChromeNavigationTokens.dockShape,
    )

private fun Modifier.premiumDockIndicator(): Modifier = clip(ChromeNavigationTokens.indicatorShape)
    .drawWithCache {
        val body = Brush.linearGradient(
            listOf(DockTokens.violet, DockTokens.cobalt),
            end = Offset(size.width, size.height),
        )
        val reflection = Path().apply {
            moveTo(0f, size.height * 0.18f)
            cubicTo(
                size.width * 0.32f,
                -size.height * 0.04f,
                size.width * 0.66f,
                size.height * 0.30f,
                size.width,
                size.height * 0.12f,
            )
        }
        onDrawBehind {
            drawRect(body)
            drawPath(
                reflection,
                DockTokens.reflection.copy(alpha = 0.24f),
                style = Stroke(DockTokens.edge.toPx()),
            )
        }
    }
    .border(
        DockTokens.edge,
        Brush.linearGradient(listOf(DockTokens.lilac, DockTokens.cobalt)),
        ChromeNavigationTokens.indicatorShape,
    )

private fun Modifier.premiumDockAction(): Modifier = shadow(
    DockTokens.elevation,
    ChromeNavigationTokens.tileShape,
    ambientColor = DockTokens.shadow.copy(alpha = 0.14f),
    spotColor = DockTokens.shadow.copy(alpha = 0.28f),
)
    .clip(ChromeNavigationTokens.tileShape)
    .drawWithCache {
        val bevel = Brush.linearGradient(
            0f to DockTokens.reflection,
            0.23f to DockTokens.silver,
            0.48f to DockTokens.reflection,
            0.72f to DockTokens.lilac,
            1f to DockTokens.reflection,
            end = Offset(size.width, size.height),
        )
        val core = Brush.linearGradient(
            listOf(DockTokens.violet, LiquidTokens.heroDeep),
            end = Offset(size.width * 0.7f, size.height),
        )
        val inset = 3.dp.toPx()
        val shine = Brush.radialGradient(
            listOf(DockTokens.reflection.copy(alpha = 0.32f), Color.Transparent),
            Offset(size.width * 0.22f, size.height * 0.12f),
            size.width * 0.7f,
        )
        onDrawBehind {
            drawRect(bevel)
            drawRoundRect(
                core,
                Offset(inset, inset),
                Size(size.width - inset * 2, size.height - inset * 2),
                CornerRadius(13.dp.toPx()),
            )
            drawRoundRect(
                shine,
                Offset(inset, inset),
                Size(size.width - inset * 2, size.height - inset * 2),
                CornerRadius(13.dp.toPx()),
            )
        }
    }
    .border(DockTokens.edge, DockTokens.reflection, ChromeNavigationTokens.tileShape)

@Composable
fun ChromeNavigation(
    tabs: List<ChromeTab>,
    selectedKey: String,
    onAdd: (() -> Unit)? = null,
    addLabel: String = "Add transaction",
    onSelect: (String) -> Unit,
) {
    val largeText = LocalDensity.current.fontScale > LiquidTokens.largeFont
    val action: @Composable () -> Unit = {
        if (onAdd != null) {
            FilledIconButton(
                onClick = onAdd,
                modifier = Modifier
                    .size(DockTokens.actionHeight)
                    .premiumDockAction()
                    .semantics { contentDescription = addLabel },
                shape = ChromeNavigationTokens.tileShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = DockTokens.onAction,
                ),
            ) {
                Icon(
                    painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(DockTokens.quickActionIcon),
                )
            }
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (largeText) Space.small else ChromeNavigationTokens.outerInset,
                vertical = Space.small,
            )
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.small),
    ) {
        if (largeText && onAdd != null) action()
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .premiumDockSurface()
                .padding(if (largeText) ChromeNavigationTokens.gap else ChromeNavigationTokens.innerInset)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                if (index == tabs.size / 2 && onAdd != null && !largeText) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { action() }
                }
                val active = tab.key == selectedKey
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .heightIn(min = ChromeNavigationTokens.minimumTarget)
                            .testTag("chrome-tab-${tab.key}")
                            .clip(ChromeNavigationTokens.tileShape)
                            .selectable(selected = active, role = Role.Tab, onClick = { onSelect(tab.key) })
                            .padding(vertical = ChromeNavigationTokens.gap),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ChromeNavigationTokens.gap),
                    ) {
                        Box(
                            Modifier
                                .size(ChromeNavigationTokens.indicatorWidth, ChromeNavigationTokens.indicatorHeight)
                                .then(if (active) Modifier.premiumDockIndicator() else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(tab.icon),
                                contentDescription = null,
                                modifier = Modifier.size(ChromeNavigationTokens.icon),
                                tint = if (active) DockTokens.onAction else DockTokens.text,
                            )
                        }
                        Text(
                            stringResource(tab.label),
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            color = if (active) DockTokens.selectedText else DockTokens.text,
                        )
                    }
                }
            }
        }
    }
}

fun formatMoneyDisplay(amount: String, currency: String): String {
    val parsed = amount.toBigDecimalOrNull() ?: return "$amount $currency"
    return if (currency == "VND") {
        val symbols = DecimalFormatSymbols(Locale("vi", "VN")).apply {
            groupingSeparator = '.'
        }
        val df = DecimalFormat("#,##0", symbols)
        "${df.format(parsed.setScale(0, java.math.RoundingMode.HALF_UP))} ₫"
    } else {
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("#,##0.00", symbols)
        "$currency ${df.format(parsed)}"
    }
}

fun formatBigDecimalDisplay(amount: BigDecimal, currency: String): String =
    formatMoneyDisplay(amount.toPlainString(), currency)

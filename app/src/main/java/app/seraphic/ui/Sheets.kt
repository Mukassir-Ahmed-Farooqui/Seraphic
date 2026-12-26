package app.seraphic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun BoxScope.Scrim(visible: Boolean, color: Color = Color.Black.copy(alpha = 0.55f), onDismiss: () -> Unit) {
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(color).clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss))
    }
}

/** `.sheet`: bottom sheet, s1, 30dp top radii, hairline top, padding 14 24 40, grab handle. Drag down to dismiss. */
@Composable
fun BoxScope.Sheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = S
    val ins = LocalInsets.current
    Scrim(visible, onDismiss = onDismiss)
    if (visible) BackHandler(onBack = onDismiss)
    AnimatedVisibility(
        visible, Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 420f)) { it },
        exit = slideOutVertically(tween(220)) { it },
    ) {
        val drag = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(0, drag.value.roundToInt()) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { scope.launch { if (drag.value > 120.dp.toPx()) onDismiss() else drag.animateTo(0f, spring()) } },
                        onVerticalDrag = { ch, dy -> ch.consume(); scope.launch { drag.snapTo((drag.value + dy).coerceAtLeast(0f)) } },
                    )
                }
                .clip(shape)
                .background(c.s1)
                .border(1.dp, c.line, shape)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 40.dp + ins.bottomExtra),
        ) {
            Grab(Modifier.padding(bottom = 18.dp))
            content()
        }
    }
}

/** Centered floating panel (folder). */
@Composable
fun BoxScope.Panel(visible: Boolean, onDismiss: () -> Unit, top: androidx.compose.ui.unit.Dp = 200.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = S
    Scrim(visible, c.bg.copy(alpha = 0.82f), onDismiss)
    if (visible) BackHandler(onBack = onDismiss)
    AnimatedVisibility(
        visible, Modifier.align(Alignment.TopCenter).padding(top = top, start = 24.dp, end = 24.dp),
        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.8f, stiffness = 500f), initialScale = 0.94f),
        exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.96f),
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(c.s1).border(1.dp, c.line, shape)
                .clickable(remember { MutableInteractionSource() }, null) {}
                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 16.dp),
            content = content,
        )
    }
}

/** Quiet toast, bottom-centered pill. */
@Composable
fun BoxScope.Toast(text: String?) {
    val c = S
    val ins = LocalInsets.current
    AnimatedVisibility(
        text != null, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp + ins.bottomExtra, start = 24.dp, end = 24.dp),
        enter = fadeIn(tween(160)) + slideInVertically(tween(220)) { it / 2 }, exit = fadeOut(tween(200)),
    ) {
        val shape = RoundedCornerShape(18.dp)
        Box(Modifier.clip(shape).background(c.s3).border(1.dp, c.line, shape).padding(horizontal = 16.dp, vertical = 11.dp)) {
            Txt(text ?: "", T.small)
        }
    }
}

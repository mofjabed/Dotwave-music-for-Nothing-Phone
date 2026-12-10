package app.dotwave.music.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.shape.RoundedCornerShape
import app.dotwave.music.ui.theme.LocalDw
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

private const val ROW = "reorder-row-"

/**
 * A list whose rows can be dragged into a new order by their handle. [row] gets the
 * modifier to put on its drag handle and whether that row is being dragged. [onMove] is
 * called once, when the finger lifts.
 */
@Composable
fun <T> ReorderList(
    items: List<T>,
    key: (Int, T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    header: LazyListScope.() -> Unit = {},
    footer: LazyListScope.() -> Unit = {},
    row: @Composable (index: Int, item: T, handle: Modifier, dragging: Boolean) -> Unit,
) {
    val state = rememberLazyListState()
    val hx = rememberHaptics()
    var from by remember { mutableStateOf<Int?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableFloatStateOf(1f) }
    val target = from?.let { (it + (offset / rowH).roundToInt()).coerceIn(0, items.lastIndex) }
    var lastTarget by remember { mutableStateOf<Int?>(null) }
    if (target != lastTarget) { if (lastTarget != null && target != null) hx.tick(); lastTarget = target }

    // Scroll while a row is held near the top or bottom edge.
    LaunchedEffect(from) {
        if (from == null) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val info = state.layoutInfo
            val me = info.visibleItemsInfo.firstOrNull { it.key == ROW + key(from!!, items[from!!]) } ?: continue
            val top = me.offset + offset
            val edge = 80.dp.value * 2.5f
            val speed = when {
                top < info.viewportStartOffset + edge -> -12f
                top + me.size > info.viewportEndOffset - edge -> 12f
                else -> 0f
            }
            if (speed != 0f) { val used = state.scrollBy(speed); offset += used }
        }
    }

    LazyColumn(modifier, state = state, contentPadding = contentPadding) {
        header()
        itemsIndexed(items, key = { i, t -> ROW + key(i, t) }) { i, t ->
            val dragging = from == i
            val shiftTarget = when {
                from == null || target == null || dragging -> 0f
                i in (from!! + 1)..target -> -rowH
                i in target until from!! -> rowH
                else -> 0f
            }
            val shift by animateFloatAsState(shiftTarget, label = "shift")
            val handle = Modifier.pointerInput(i, items.size) {
                detectDragGestures(
                    onDragStart = { from = i; offset = 0f; hx.tap()
                        state.layoutInfo.visibleItemsInfo.firstOrNull { it.index >= 0 && it.key == ROW + key(i, t) }?.let { rowH = it.size.toFloat() } },
                    onDragEnd = { val f = from; val to = target; from = null; offset = 0f; if (f != null && to != null && f != to) onMove(f, to) },
                    onDragCancel = { from = null; offset = 0f },
                ) { change, d -> change.consume(); offset += d.y }
            }
            androidx.compose.foundation.layout.Box(
                Modifier.zIndex(if (dragging) 1f else 0f).graphicsLayer {
                    translationY = if (dragging) offset else shift
                    if (dragging) { scaleX = 1.02f; scaleY = 1.02f }
                }.then(if (dragging) Modifier.background(LocalDw.current.tile, RoundedCornerShape(16.dp)) else Modifier),
            ) { row(i, t, handle, dragging) }
        }
        footer()
    }
}

package com.bookorbit.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bookorbit.core.model.BookCard
import com.bookorbit.ui.LocalImageUrls
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Where cards sit in the fan. Kept apart from the drawing so it can be tested. */
object CarouselMath {
    /** The card at the front for a (possibly fractional, possibly negative) scroll position. */
    fun front(position: Float, count: Int): Int = if (count <= 0) 0 else Math.floorMod(position.roundToInt(), count)

    /** How far [index] is from the front, going the short way round the ring: 0 is front, -1 left, 1 right. */
    fun offset(index: Int, position: Float, count: Int): Float {
        if (count <= 1) return 0f
        val raw = ((index - position) % count + count) % count
        return if (raw > count / 2f) raw - count else raw
    }

    /** Settle on the next card once a swipe passes a fifth of the way, else fall back. */
    fun settle(start: Int, position: Float): Int = when {
        position - start > 0.2f -> maxOf(start + 1, position.roundToInt())
        position - start < -0.2f -> minOf(start - 1, position.roundToInt())
        else -> start
    }
}

/**
 * A fan of covers: the front one upright, the rest tilted behind it. Swipe or tap a cover behind to
 * bring it forward; tap the front one to open it. The movement is short so it stays clean on e-ink.
 */
@Composable
fun BookCarousel(
    books: List<BookCard>,
    onFrontChanged: (Int) -> Unit,
    onOpen: (BookCard) -> Unit,
    modifier: Modifier = Modifier,
    initialFront: Int = 0,
) {
    if (books.isEmpty()) return
    val count = books.size
    val imageUrls = LocalImageUrls.current
    val scope = rememberCoroutineScope()
    val ids = books.map { it.id }
    val position = remember(ids) { Animatable(initialFront.coerceIn(0, count - 1).toFloat()) }
    val dragStart = remember(ids) { intArrayOf(position.value.roundToInt()) }
    val front by remember(ids) { derivedStateOf { CarouselMath.front(position.value, count) } }
    LaunchedEffect(front, ids) { onFrontChanged(front) }

    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
        // Big enough to read the title, small enough to leave room for the two on each side.
        val coverWidth = (maxWidth * 0.36f).coerceIn(110.dp, 220.dp)
        val step = with(LocalDensity.current) { coverWidth.toPx() * 0.72f }
        Box(
            Modifier
                .fillMaxWidth()
                .height(coverWidth * 1.5f + 36.dp)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = count > 1,
                    state = rememberDraggableState { delta -> scope.launch { position.snapTo(position.value - delta / step) } },
                    onDragStarted = { dragStart[0] = position.value.roundToInt() },
                    onDragStopped = { position.animateTo(CarouselMath.settle(dragStart[0], position.value).toFloat(), tween(160)) },
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            books.forEachIndexed { index, book ->
                key(book.id) {
                    val d = CarouselMath.offset(index, position.value, count)
                    val far = abs(d)
                    if (far < 2.6f) {
                        Box(
                            Modifier
                                .zIndex(-far)
                                .width(coverWidth)
                                .graphicsLayer {
                                    val scale = 1f - 0.11f * far.coerceAtMost(2f)
                                    scaleX = scale
                                    scaleY = scale
                                    rotationZ = d * 8f
                                    translationX = d * step
                                    translationY = far * 15.dp.toPx()
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    if (far < 0.5f) onOpen(book) else scope.launch { position.animateTo(position.value + d, tween(160)) }
                                },
                        ) {
                            BookCover(
                                model = if (book.hasCover) imageUrls.cover(book.id) else null,
                                title = book.title,
                                modifier = Modifier.fillMaxWidth(),
                                alignment = Alignment.Center,
                                overlay = {
                                    // The ones behind step back a little.
                                    if (far > 0.05f) {
                                        Box(
                                            Modifier.fillMaxSize()
                                                .background(MaterialTheme.colorScheme.background.copy(alpha = (far * 0.22f).coerceAtMost(0.45f))),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Which card is in front, as a row of dots. */
@Composable
fun CarouselDots(count: Int, front: Int, modifier: Modifier = Modifier) {
    if (count < 2) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val on = i == front
            Box(
                Modifier
                    .size(width = if (on) 18.dp else 7.dp, height = 7.dp)
                    .clip(CircleShape)
                    .background(if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.outline),
            )
        }
    }
}

package io.github.eternalbuilds.kit.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// A fast scroller for long lists, like the one in Android's Contacts and Files apps: a thumb at
// the right edge that appears while the list scrolls and can be dragged to jump through it, with
// a label beside it naming where you are, such as "M" or "29 Dec". Compose has no draggable
// scroller of its own (Material 3's scrollbar only shows the position), so this is built on
// LazyListState. It is an extra for touch users: the list itself still scrolls, and screen
// readers use the list as usual, so the scroller is hidden from them.
// ---------------------------------------------------------------------------------------------

private val ThumbHeight = 48.dp
private val ThumbWidth = 6.dp
private val TouchWidth = 32.dp

/**
 * Draws the scroller over the right edge of the list using [state]. Put it in a Box with the
 * list, aligned to the end. [label] gives the text for an item index, or null for none.
 */
@Composable
fun FastScroller(state: LazyListState, label: (Int) -> String?, modifier: Modifier = Modifier) {
  val scope = rememberCoroutineScope()
  var dragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  // How far through the list the top item is, from 0 to 1.
  val fraction by remember {
    derivedStateOf {
      val info = state.layoutInfo
      val total = info.totalItemsCount
      val visible = info.visibleItemsInfo
      if (total == 0 || visible.isEmpty()) return@derivedStateOf 0f
      val first = visible.first()
      val within = if (first.size > 0) (-first.offset).toFloat() / first.size else 0f
      val scrollable = (total - visible.size).coerceAtLeast(1)
      ((first.index + within) / scrollable).coerceIn(0f, 1f)
    }
  }
  val canScroll by remember { derivedStateOf { state.canScrollForward || state.canScrollBackward } }

  // Shown while scrolling or dragging, then fades out.
  var shown by remember { mutableStateOf(false) }
  LaunchedEffect(state.isScrollInProgress, dragging) {
    if (state.isScrollInProgress || dragging) shown = true
    else {
      delay(1500)
      shown = false
    }
  }
  if (!canScroll) return
  val alpha by animateFloatAsState(if (shown) 1f else 0f, label = "scroller")

  BoxWithConstraints(modifier.fillMaxHeight().width(TouchWidth + 140.dp)) {
    val density = LocalDensity.current
    val trackPx = with(density) { (maxHeight - ThumbHeight).toPx() }.coerceAtLeast(1f)
    val at = if (dragging) dragFraction else fraction
    val thumbY = (at * trackPx).roundToInt()

    fun jump(fractionTo: Float) {
      dragFraction = fractionTo.coerceIn(0f, 1f)
      val total = state.layoutInfo.totalItemsCount
      val visible = state.layoutInfo.visibleItemsInfo.size
      val index = (dragFraction * (total - visible).coerceAtLeast(0)).roundToInt().coerceIn(0, (total - 1).coerceAtLeast(0))
      scope.launch { state.scrollToItem(index) }
    }

    // The label, beside the thumb, while scrolling or dragging.
    val text = if (alpha > 0f) label(state.firstVisibleItemIndex) else null
    AnimatedVisibility(
        visible = shown && text != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier =
            Modifier.align(Alignment.TopEnd)
                .offset { IntOffset(-with(density) { (TouchWidth + 4.dp).roundToPx() }, thumbY) }
                .clearAndSetSemantics {},
    ) {
      Surface(
          shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 24.dp, bottomEnd = 4.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          shadowElevation = 2.dp,
      ) {
        Text(
            text ?: "",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
      }
    }

    // The thumb, in a wider touch area so it is easy to grab.
    Box(
        Modifier.align(Alignment.TopEnd)
            .offset { IntOffset(0, thumbY) }
            .size(TouchWidth, ThumbHeight)
            .alpha(alpha)
            .clearAndSetSemantics {}
            .pointerInput(trackPx) {
              detectVerticalDragGestures(
                  onDragStart = { dragging = true; dragFraction = fraction },
                  onDragEnd = { dragging = false },
                  onDragCancel = { dragging = false },
              ) { change, amount ->
                change.consume()
                jump(dragFraction + amount / trackPx)
              }
            },
        contentAlignment = Alignment.Center,
    ) {
      Row {
        Box(
            Modifier.size(ThumbWidth, ThumbHeight)
                .background(
                    if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    RoundedCornerShape(50),
                ))
      }
    }
  }
}

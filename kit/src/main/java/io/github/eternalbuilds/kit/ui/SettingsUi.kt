package io.github.eternalbuilds.kit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.eternalbuilds.kit.R
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// The settings look shared by EternalBuilds apps: a tinted page with rows grouped in rounded
// cards, each group under a coloured header, like Android's own Settings app.
// ---------------------------------------------------------------------------------------------

/** The page behind the cards. */
@Composable fun pageBackground(): Color = MaterialTheme.colorScheme.surfaceContainerLow

/** A card's background: lighter than the page, white in light mode. */
@Composable fun cardBackground(): Color = MaterialTheme.colorScheme.surfaceContainerLowest

/** List rows inside a card take the card's colour. */
@Composable fun transparentListItem(): ListItemColors = ListItemDefaults.colors(containerColor = Color.Transparent)

/**
 * A settings page: a top bar with a back arrow, and [content] in a scrolling column on the
 * tinted page background, with the page's side margins.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(
    title: String,
    onBack: () -> Unit,
    snackbar: SnackbarHostState? = null,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
  Scaffold(
      snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
      topBar = {
        TopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = {
              IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.kit_back))
              }
            },
            actions = { actions() },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = pageBackground()),
        )
      },
      bottomBar = bottomBar,
      floatingActionButton = floatingActionButton,
      containerColor = pageBackground(),
  ) { padding ->
    Column(
        modifier =
            Modifier.fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        content = content,
    )
  }
}

/** A group's title, above its card. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
  Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.primary,
      modifier = modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp),
  )
}

/** A rounded card holding a group of rows. Separate rows with [RowDivider]. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Card(
      modifier = modifier.fillMaxWidth(),
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = cardBackground()),
  ) {
    Column(modifier = Modifier.padding(vertical = 4.dp), content = content)
  }
}

/** A thin line between two rows of a card. */
@Composable
fun RowDivider() {
  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

/** The arrow at the end of a row that opens another page. */
@Composable
fun Chevron() {
  Icon(
      Icons.AutoMirrored.Outlined.KeyboardArrowRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

/**
 * Something worth knowing before acting, shown below a card, like the footers in Android's
 * Settings. For what must not be missed; other explanations go in an [InfoButton].
 */
@Composable
fun Footer(text: String, modifier: Modifier = Modifier) {
  Row(verticalAlignment = Alignment.Top, modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
    Icon(
        Icons.Outlined.Info,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 1.dp, end = 8.dp).size(16.dp),
    )
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/** A small info button that shows [info] in a Material rich tooltip titled [title]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoButton(title: String, info: String) {
  val state = rememberTooltipState(isPersistent = true)
  val scope = rememberCoroutineScope()
  TooltipBox(
      positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
      tooltip = { RichTooltip(title = { Text(title) }) { Text(info) } },
      state = state,
  ) {
    IconButton(onClick = { scope.launch { state.show() } }, modifier = Modifier.size(32.dp)) {
      Icon(
          Icons.Outlined.Info,
          contentDescription = stringResource(R.string.kit_about, title),
          modifier = Modifier.size(18.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/** One error line: an error icon, then the message, announced when it appears. */
@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) {
  Row(
      verticalAlignment = Alignment.Top,
      modifier = modifier.padding(top = 4.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
  ) {
    Icon(
        Icons.Outlined.ErrorOutline,
        contentDescription = stringResource(R.string.kit_error),
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(top = 1.dp, end = 6.dp).size(16.dp),
    )
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
  }
}

enum class BannerTone {
  OK,
  WARN,
  ERROR,
  NEUTRAL,
}

/** A rounded notice with an optional action, such as "Backup folder needs access · Fix". */
@Composable
fun Banner(
    tone: BannerTone,
    title: String,
    text: String?,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
  val dark = isSystemInDarkTheme()
  val (bg, fg) =
      when (tone) {
        BannerTone.OK -> if (dark) Color(0xFF173D28) to Color(0xFFA6E9C0) else Color(0xFFDDF3E4) to Color(0xFF1E7A43)
        BannerTone.WARN -> if (dark) Color(0xFF453411) to Color(0xFFF5D38A) else Color(0xFFFFF1D2) to Color(0xFF7A5200)
        BannerTone.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        BannerTone.NEUTRAL -> cardBackground() to MaterialTheme.colorScheme.onSurface
      }
  Card(
      modifier = modifier.fillMaxWidth(),
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = bg, contentColor = fg),
  ) {
    Row(
        modifier = Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
      if (tone == BannerTone.OK) {
        Box(Modifier.size(9.dp).background(fg, CircleShape))
        Spacer(Modifier.size(10.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        text?.let {
          Text(
              it,
              style = MaterialTheme.typography.bodySmall,
              color = if (tone == BannerTone.NEUTRAL) MaterialTheme.colorScheme.onSurfaceVariant else fg,
              modifier = Modifier.padding(top = 2.dp),
          )
        }
      }
      if (action != null) {
        if (tone == BannerTone.NEUTRAL) TextButton(onClick = onAction) { Text(action) }
        else Button(onClick = onAction) { Text(action) }
      }
    }
  }
}

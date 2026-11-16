package com.tvguide.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.tvguide.app.MainActivity
import com.tvguide.app.R
import com.tvguide.app.domain.detail.TitleRef
import com.tvguide.app.domain.model.TitleKind
import com.tvguide.app.domain.widget.WidgetContent
import com.tvguide.app.domain.widget.WidgetItem
import com.tvguide.app.domain.widget.WidgetItemKind
import com.tvguide.app.ui.OpenTitleIntent
import com.tvguide.app.ui.theme.AppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** One row ready to draw: the item plus its poster picture. */
private data class WidgetRowModel(val item: WidgetItem, val poster: Bitmap)

/** Everything the widget draws, prepared before drawing (Glance cannot load pictures while drawing). */
private data class WidgetModel(val header: String, val emptyText: String, val rows: List<WidgetRowModel>, val scrolls: Boolean)

/**
 * The home screen widget (design: docs/designs/home-widget): Liked shows with a NEW or UPCOMING episode, one column.
 * The header stays fixed; the rows sit in a bordered box that scrolls when there is more than one row. It reads saved
 * data only, so it never needs the network.
 */
class TvGuideWidget : GlanceAppWidget() {
    // Single: one layout for every size, because nothing depends on the widget size (the list just scrolls).
    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val live = WidgetEntryPoint.from(context).liveContent()
        // The first model is built BEFORE provideContent, so the first frame is never blank.
        val firstModel = buildModel(context, live.content.first())
        provideContent {
            // Why a flow after the first load: a Glance session that is still alive does not call provideGlance again on
            // an update, so the content must reload itself (stale Liked shows and watched chips were the bug).
            val model by produceState(initialValue = firstModel) {
                live.content.collect { content ->
                    try {
                        value = buildModel(context, content)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (problem: Exception) {
                        // Keep the last model on screen; the next refresh request tries again.
                    }
                }
            }
            WidgetView(model)
        }
    }

    private suspend fun buildModel(context: Context, content: WidgetContent): WidgetModel {
        return WidgetModel(
            header = context.getString(R.string.widget_header, context.getString(R.string.app_name)),
            emptyText = context.getString(R.string.widget_empty),
            rows = content.items.map { WidgetRowModel(it, WidgetPosterBitmaps.forItem(context, it)) },
            scrolls = content.scrolls,
        )
    }
}

private val TextPrimary = ColorProvider(AppColors.OnScrim) // the widget background is dark on every theme
private val TextOnNew = ColorProvider(AppColors.WidgetOnNew)
private val TextDate = ColorProvider(AppColors.WidgetDate)
private val TextOnWatchedNew = ColorProvider(Color.White)

private const val CORNER_POSTER_DP = 6
private const val POSTER_WIDTH_DP = 36
private const val POSTER_HEIGHT_DP = 54
private const val OUTER_PADDING_DP = 8
private const val HEADER_PADDING_DP = 4
private const val LIST_PADDING_DP = 4
private const val ROW_PADDING_DP = 6
private const val TITLE_CHIP_GAP_DP = 4

@Composable
private fun WidgetView(model: WidgetModel) {
    val context = LocalContext.current
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    val base = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_background)).padding(OUTER_PADDING_DP.dp)
    if (model.rows.isEmpty()) {
        EmptyView(model, base.clickable(openApp))
    } else {
        ItemsView(model, base, openApp)
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text = text,
        modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = HEADER_PADDING_DP.dp),
        style = TextStyle(color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
    )
}

@Composable
private fun EmptyView(model: WidgetModel, modifier: GlanceModifier) {
    Column(modifier = modifier) {
        Header(model.header)
        Column(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = model.emptyText,
                style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
            )
        }
    }
}

@Composable
private fun ItemsView(model: WidgetModel, modifier: GlanceModifier, openApp: androidx.glance.action.Action) {
    val context = LocalContext.current
    Column(modifier = modifier) {
        Box(modifier = GlanceModifier.fillMaxWidth().padding(bottom = HEADER_PADDING_DP.dp).clickable(openApp)) { Header(model.header) }
        // The border is a drawable with a stroke (Glance cannot draw strokes); it wraps the list below the header.
        Box(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                .background(ImageProvider(R.drawable.widget_list_border)).padding(LIST_PADDING_DP.dp),
        ) {
            if (model.scrolls) {
                // Stable ids keep the scroll position when the widget is redrawn.
                LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                    items(model.rows, itemId = { it.item.titleId.hashCode().toLong() }) { row -> ItemRow(context, row) }
                }
            } else {
                ItemRow(context, model.rows.single()) // one item is just shown, nothing to scroll
            }
        }
    }
}

@Composable
private fun ItemRow(context: Context, row: WidgetRowModel) {
    val ref = TitleRef(row.item.titleId, TitleKind.TV) // the widget only lists TV shows
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(ROW_PADDING_DP.dp).clickable(actionStartActivity(OpenTitleIntent.create(context, ref))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(row.poster),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.size(width = POSTER_WIDTH_DP.dp, height = POSTER_HEIGHT_DP.dp).cornerRadius(CORNER_POSTER_DP.dp),
        )
        Spacer(GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(text = row.item.titleName, style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.size(TITLE_CHIP_GAP_DP.dp))
            Chip(row.item)
        }
    }
}

/** NEW (amber, dimmer once watched) or the short date (blue outline). */
@Composable
private fun Chip(item: WidgetItem) {
    val (background, textColor) = when {
        item.kind == WidgetItemKind.UPCOMING -> R.drawable.widget_chip_date to TextDate
        item.watched -> R.drawable.widget_chip_new_watched to TextOnWatchedNew
        else -> R.drawable.widget_chip_new to TextOnNew
    }
    Text(
        text = item.chip,
        modifier = GlanceModifier.background(ImageProvider(background)).padding(horizontal = 7.dp, vertical = 2.dp),
        style = TextStyle(color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold),
    )
}

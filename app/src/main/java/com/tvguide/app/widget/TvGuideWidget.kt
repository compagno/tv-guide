package com.tvguide.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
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
import com.tvguide.app.domain.widget.WidgetRows
import com.tvguide.app.ui.OpenTitleIntent
import com.tvguide.app.ui.theme.AppColors

/** One row ready to draw: the item plus its poster picture. */
private data class WidgetRowModel(val item: WidgetItem, val poster: Bitmap)

/** Everything the widget draws, prepared before drawing (Glance cannot load pictures while drawing). */
private data class WidgetModel(val header: String, val emptyText: String, val rows: List<WidgetRowModel>, val totalCount: Int)

/**
 * The home screen widget (design: docs/designs/home-widget): Liked shows with a NEW or UPCOMING episode, one column.
 * It reads saved data only. [SizeMode.Exact] gives the real height so [WidgetRows] can drop whole rows instead of
 * shrinking text.
 */
class TvGuideWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = loadModel(context)
        provideContent { WidgetView(model) }
    }

    private suspend fun loadModel(context: Context): WidgetModel {
        val content: WidgetContent = WidgetEntryPoint.from(context).itemsProvider().load()
        return WidgetModel(
            header = context.getString(R.string.widget_header, context.getString(R.string.app_name)),
            emptyText = context.getString(R.string.widget_empty),
            rows = content.items.map { WidgetRowModel(it, WidgetPosterBitmaps.forItem(context, it)) },
            totalCount = content.totalCount,
        )
    }
}

private val TextPrimary = ColorProvider(AppColors.OnBackground)
private val TextAccent = ColorProvider(AppColors.Accent)
private val TextOnNew = ColorProvider(AppColors.OnNewEpisode)
private val TextDate = ColorProvider(AppColors.AccentSecondary)
private val TextOnWatchedNew = ColorProvider(Color.White)

private const val CORNER_POSTER_DP = 6
private const val POSTER_WIDTH_DP = 36

@Composable
private fun WidgetView(model: WidgetModel) {
    val context = LocalContext.current
    val openApp = actionStartActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    val base = GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_background)).padding(WidgetRows.OUTER_PADDING_DP.dp)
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
        modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = WidgetRows.HEADER_PADDING_DP.dp),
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
    // Bigger system text needs more room per row, so the height is divided by the font scale before counting rows.
    val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val heightDp = (LocalSize.current.height.value / fontScale).toInt()
    val layout = WidgetRows.rowsFor(heightDp, model.totalCount)
    val shown = model.rows.take(layout.rows)
    // Glance allows about 10 direct children per container, so the rows live in ONE inner Column (at most 10 rows)
    // and the outer Column has just three children: header, rows, "+N more".
    Column(modifier = modifier) {
        Header(model.header)
        // Every row gets a slot of equal height with the row centred in it: the free space is shared evenly (design: space-evenly).
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            shown.forEach { row ->
                Column(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) { ItemRow(context, row) }
            }
        }
        if (layout.showMore) MoreLine(context.getString(R.string.widget_more, model.totalCount - shown.size), openApp)
    }
}

@Composable
private fun ItemRow(context: Context, row: WidgetRowModel) {
    val ref = TitleRef(row.item.titleId, TitleKind.TV) // the widget only lists TV shows
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(WidgetRows.ROW_PADDING_DP.dp).clickable(actionStartActivity(OpenTitleIntent.create(context, ref))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(row.poster),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.size(width = POSTER_WIDTH_DP.dp, height = WidgetRows.POSTER_HEIGHT_DP.dp).cornerRadius(CORNER_POSTER_DP.dp),
        )
        Spacer(GlanceModifier.width(12.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(text = row.item.titleName, style = TextStyle(color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.size(WidgetRows.TITLE_CHIP_GAP_DP.dp))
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

@Composable
private fun MoreLine(text: String, openApp: androidx.glance.action.Action) {
    Text(
        text = text,
        modifier = GlanceModifier.fillMaxWidth().padding(4.dp).clickable(openApp),
        style = TextStyle(color = TextAccent, fontSize = 12.sp, textAlign = TextAlign.Center),
    )
}

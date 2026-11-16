package com.tvguide.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.tvguide.app.domain.appearance.HexColor
import com.tvguide.app.ui.theme.AppColors
import com.tvguide.app.ui.theme.ColorMath
import com.tvguide.app.ui.theme.Sizes
import com.tvguide.app.ui.theme.Spacing
import java.util.Locale

/**
 * Hue, Saturation and Brightness sliders plus a hex field for ONE colour (the custom accent, or one colour of the Colours
 * page). The sliders follow the finger through [onLiveChange] and the colour is saved only when the finger lifts
 * ([onFinished]); a valid typed hex is applied at once through [onApplyHex]. [pickerKey] keeps the state of different
 * colours apart (over rotation too).
 */
@Composable
internal fun ColourPicker(
    colour: Int,
    thumb: Color,
    pickerKey: Any,
    onLiveChange: (Int) -> Unit,
    onFinished: (Int) -> Unit,
    onApplyHex: (String) -> Boolean,
) {
    // The sliders keep their own HSV values while dragging: a round trip through hex would lose the hue of grey colours.
    // rememberSaveable keeps that hue over a rotation.
    var hsv by rememberSaveable(pickerKey, stateSaver = HsvSaver) { mutableStateOf(ColorMath.toHsv(Color(colour))) }
    LaunchedEffect(colour) {
        if (ColorMath.fromHsv(hsv.hue, hsv.saturation, hsv.value).toOpaqueArgb() != colour) hsv = ColorMath.toHsv(Color(colour))
    }
    fun liveArgb(h: ColorMath.Hsv = hsv) = ColorMath.fromHsv(h.hue, h.saturation, h.value).toOpaqueArgb()
    fun move(hue: Float = hsv.hue, saturation: Float = hsv.saturation, value: Float = hsv.value) {
        hsv = ColorMath.Hsv(hue, saturation, value)
        onLiveChange(liveArgb(hsv))
    }
    fun finish() = onFinished(liveArgb())
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        ColourSlider("Hue", hsv.hue, 0f..MAX_HUE, thumb, hueTrack(), onFinished = ::finish) { move(hue = it) }
        ColourSlider(
            "Saturation", hsv.saturation * PERCENT, 0f..PERCENT, thumb,
            listOf(ColorMath.fromHsv(hsv.hue, 0f, hsv.value), ColorMath.fromHsv(hsv.hue, 1f, hsv.value)),
            onFinished = ::finish,
        ) { move(saturation = it / PERCENT) }
        ColourSlider(
            "Brightness", hsv.value * PERCENT, MIN_BRIGHTNESS..PERCENT, thumb,
            listOf(Color.Black, ColorMath.fromHsv(hsv.hue, hsv.saturation, 1f)),
            onFinished = ::finish,
        ) { move(value = it / PERCENT) }
        HexField(HexColor.format(colour), pickerKey, onApplyHex)
    }
}

internal const val OPAQUE_ALPHA = 0xFF000000.toInt()

/** The colour as an opaque ARGB number. */
internal fun Color.toOpaqueArgb(): Int = toArgb() or OPAQUE_ALPHA

private const val MAX_HUE = 359f
private const val PERCENT = 100f
private const val MIN_BRIGHTNESS = 10f
private const val HUE_STOPS = 6
private const val HUE_STEP = 60f
private const val MAX_HEX_LENGTH = 7

/** The hue track: every 60 degrees at full saturation and brightness, wrapping back to the start. */
internal fun hueTrack(): List<Color> = (0..HUE_STOPS).map { ColorMath.fromHsv(it * HUE_STEP, 1f, 1f) }

/** The hue wheel colours (a little softer) for the rainbow ring of the Custom swatch. */
internal fun rainbowColours(saturation: Float): List<Color> = (0..HUE_STOPS).map { ColorMath.fromHsv(it * HUE_STEP, saturation, 1f) }

/** Keeps the HSV values over a rotation (hex alone would lose the hue of a grey colour). */
private val HsvSaver = listSaver<ColorMath.Hsv, Float>(
    save = { listOf(it.hue, it.saturation, it.value) },
    restore = { ColorMath.Hsv(it[0], it[1], it[2]) },
)

@Composable
private fun ColourSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    thumb: Color,
    track: List<Color>,
    onFinished: () -> Unit,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.widthIn(min = Sizes.SliderLabelWidth))
        Slider(
            value = value.coerceIn(range), onValueChange = onChange, onValueChangeFinished = onFinished, valueRange = range,
            modifier = Modifier.weight(1f).heightIn(min = Sizes.TouchTarget).semantics { contentDescription = label }
                .drawBehind {
                    // The coloured track the mockup shows: a thin bar behind the slider.
                    val y = size.height / 2
                    drawLine(Brush.horizontalGradient(track), Offset(0f, y), Offset(size.width, y), strokeWidth = Sizes.SliderTrackHeight.toPx())
                },
            colors = SliderDefaults.colors(thumbColor = thumb, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
        )
        Text(value.toInt().toString(), style = MaterialTheme.typography.bodySmall, color = AppColors.OnMuted, modifier = Modifier.widthIn(min = Sizes.SliderValueWidth))
    }
}

@Composable
private fun HexField(saved: String, pickerKey: Any, onApplyHex: (String) -> Boolean) {
    // Saveable: a half-typed colour and the error message survive a rotation.
    var text by rememberSaveable(pickerKey) { mutableStateOf(saved) }
    var focused by remember { mutableStateOf(false) }
    var showError by rememberSaveable(pickerKey) { mutableStateOf(false) }
    // Follow the sliders while the owner is not typing.
    LaunchedEffect(saved) { if (!focused) text = saved }
    val invalid = HexColor.parse(text) == null
    Column(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.take(MAX_HEX_LENGTH).uppercase(Locale.ENGLISH)
                // A valid colour is applied at once; a half-typed one only complains when the owner is done.
                if (onApplyHex(text)) showError = false
            },
            label = { Text("Hex colour") },
            singleLine = true,
            isError = showError && invalid,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { showError = invalid }),
            modifier = Modifier.fillMaxWidth().onFocusChanged {
                if (focused && !it.isFocused) showError = invalid
                focused = it.isFocused
            },
        )
        if (showError && invalid) {
            Text("Enter 6 hex digits, for example #3A7BFF", style = MaterialTheme.typography.bodySmall, color = AppColors.DangerText)
        }
    }
}

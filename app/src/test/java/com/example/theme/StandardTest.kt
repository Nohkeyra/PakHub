package com.example.theme

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ActionLabel
import com.example.core.designsystem.ActionStep
import com.example.core.designsystem.Button
import com.example.core.designsystem.DateBlock
import com.example.core.designsystem.ErrorNotice
import com.example.core.designsystem.GoldPanel
import com.example.core.designsystem.HeritageInk
import com.example.core.designsystem.LinkRow
import com.example.core.localization.LocalizedContent
import com.example.core.designsystem.SoftButton
import com.example.core.designsystem.StatusTone
import com.example.core.designsystem.StatusWord
import com.example.core.designsystem.StepsBar
import com.example.core.designsystem.WawasanChip
import com.example.core.designsystem.WawasanDropdown
import com.example.core.designsystem.WawasanField
import com.example.core.designsystem.WawasanMotion
import com.example.core.designsystem.WawasanSearch
import com.example.core.designsystem.WawasanSectionHeader
import com.example.core.designsystem.WawasanSegments
import com.example.core.designsystem.WawasanSurfaceCard
import com.example.core.designsystem.WawasanSwitch
import com.example.core.designsystem.WawasanTag
import com.example.core.designsystem.doneButtonColors
import com.example.core.localization.AppLanguage
import com.example.looks.assertReadable
import com.example.looks.keep
import com.example.ui.theme.*
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Keeps docs/STANDARD-REKA-BENTUK.md true, and draws every component in every state in both themes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "w412dp-h1540dp-xhdpi")
class StandardTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val sources = File("src/main/java/com/example").walk().filter { it.extension == "kt" }.toList()

    @Test
    fun `the document names every measure as it is in the code`() {
        val text = File("../docs/STANDARD-REKA-BENTUK.md").readText()
        val colours = mapOf(
            "Latar" to (WawasanDarkBackground to WawasanLightBackground),
            "Kad" to (WawasanDarkSurface to WawasanLightSurface),
            "Kotak isi" to (WawasanDarkSurfaceElevated to WawasanLightSurfaceElevated),
            "Garis" to (WawasanDarkBorder to WawasanLightBorder),
            "Tulisan" to (WawasanDarkText to WawasanLightText),
            "Tulisan malap" to (WawasanDarkTextMuted to WawasanLightTextMuted),
            "Isi jenama" to (WawasanDarkAccent to WawasanLightAccentFill),
            "Tulisan jenama" to (WawasanDarkAccent to WawasanLightAccent),
            "Siap" to (WawasanDarkSuccess to WawasanLightSuccess),
            "Belum siap" to (WawasanDarkWarning to WawasanLightWarning),
            "Bahaya" to (WawasanDarkError to WawasanLightError),
        ).map { (name, pair) -> "| $name | ${pair.first.hex} | ${pair.second.hex} |" }
        val type = with(WawasanTypography) {
            mapOf(
                "headlineLarge" to headlineLarge, "headlineMedium" to headlineMedium, "titleLarge" to titleLarge, "titleMedium" to titleMedium,
                "titleSmall" to titleSmall, "bodyLarge" to bodyLarge, "bodyMedium" to bodyMedium, "bodySmall" to bodySmall,
                "labelLarge" to labelLarge, "labelMedium" to labelMedium,
            )
        }.map { (name, style) -> "| `$name` | ${style.fontSize.value.toInt()} / ${style.lineHeight.value.toInt()} |" }
        val figures = FigureSize.entries.map { "| `${it.name}` | ${it.sp.value.toInt()} |" }
        val motion = with(WawasanMotion) {
            mapOf("INSTANT" to INSTANT, "QUICK" to QUICK, "STANDARD" to STANDARD, "LARGE" to LARGE, "GRAND" to GRAND, "LOOP" to LOOP, "AMBIENT" to AMBIENT)
        }.map { (name, millis) -> "| `$name` | $millis ms |" }
        assertEquals(emptyList<String>(), (colours + type + figures + motion).filterNot { it in text })
    }

    @Test
    fun `movement takes its time from the standard`() = assertNowhere(Regex("""tween\([\d_]+|spring\((dampingRatio|stiffness)"""), "Motion.kt")

    @Test
    fun `colours and corners come from the theme`() {
        // The golden panel, the light and the widget draw the brand's own materials.
        assertNowhere(Regex("""Color\(0x"""), "Color.kt", "Heritage.kt", "Light.kt", "OrderWidget.kt", "WidgetPicture.kt")
        assertNowhere(Regex("""RoundedCornerShape\("""), "Shape.kt")
    }

    @Test
    fun `fields, chips and switches are those of the app`() = assertNowhere(
        Regex("""import androidx\.compose\.material3\.(OutlinedTextField|TextField|FilterChip|AssistChip|InputChip|SegmentedButton|Card|ElevatedCard|OutlinedCard|OutlinedButton|ElevatedButton|FilledTonalButton|Button|Switch)$""", RegexOption.MULTILINE),
        "WawasanComponents.kt", "WawasanFields.kt", "WawasanButtons.kt",
    )

    @Test
    fun `whatever is busy turns the same way and has a name`() =
        assertNowhere(Regex("""CircularProgressIndicator\("""), "ActionLabel.kt", "OfficialPdfViewerScreen.kt")

    private fun assertNowhere(what: Regex, vararg owners: String) = assertEquals(
        emptyList<String>(),
        sources.filterNot { it.name in owners }.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line -> "${file.name}:${index + 1} ${line.trim()}".takeIf { what.containsMatchIn(line) } }
        },
    )

    @Test
    fun `every component in every state, dark`() = catalogue("standard-gelap", AppThemeMode.DARK)

    @Test
    fun `every component in every state, light`() = catalogue("standard-cerah", AppThemeMode.LIGHT)

    private fun catalogue(name: String, theme: AppThemeMode) {
        // A busy button never stops turning, so the clock stands still at one moment.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LocalizedContent(AppLanguage.BAHASA_MELAYU) { RestoranWawasanTheme(theme) { Surface(color = MaterialTheme.colorScheme.background) { Everything() } } }
        }
        compose.mainClock.advanceTimeBy(3_000)
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }.keep(name)
        }
        compose.assertReadable(name)
    }
}

private val Color.hex get() = "#%06X".format(toArgb() and 0xFFFFFF)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Everything() = Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    val type = MaterialTheme.typography
    val colors = WawasanTheme.colors
    Text("Tajuk halaman", style = type.headlineLarge)
    Text("Tajuk halaman dalam", style = type.headlineMedium)
    WawasanSectionHeader("Tajuk bahagian")
    Column {
        Text("Tajuk baris", style = type.titleMedium)
        Text("Teks badan", style = type.bodyMedium)
        Text("Teks kecil", style = type.bodySmall, color = colors.textMuted)
    }
    GoldPanel { Text("RM 4,186", style = figure(FigureSize.HERO), color = HeritageInk) }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(FigureSize.LARGE, FigureSize.MEDIUM, FigureSize.SMALL).forEach { Text("160", style = figure(it)) }
        Text("RW270001", style = type.bodyMedium.asCode())
        DateBlock("2027-01-06")
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val scheme = MaterialTheme.colorScheme
        listOf(scheme.background, scheme.surface, colors.surfaceElevated, colors.border, colors.textMuted, scheme.onSurface, colors.accentFill, scheme.primary, colors.statusSuccess, colors.statusWarning, scheme.error)
            .forEach { Box(Modifier.size(28.dp).background(it, MaterialTheme.shapes.extraSmall)) }
    }
    Actions("Utama") { step, enabled, content -> Button({}, enabled = enabled, colors = doneButtonColors(step)) { content() } }
    Actions("Lembut") { step, enabled, content -> SoftButton({}, enabled = enabled, colors = doneButtonColors(step, isSoft = true)) { content() } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WawasanChip("Dipilih", true, {})
        WawasanChip("Biasa", false, {})
        WawasanTag("Tag")
        WawasanTag("Ditanda", isMarked = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WawasanDropdown(listOf("Semua", "Menunggu"), "Semua", {}, "Tapis") { it }
        WawasanDropdown(listOf("Semua", "Menunggu"), "Menunggu", {}, "Tapis", isNarrowed = true) { it }
    }
    WawasanSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            WawasanSegments(listOf("Dipilih", "Biasa"), "Dipilih", {}) { it }
            WawasanField("", {}, Modifier.fillMaxWidth(), label = "Kosong")
            WawasanField("Contoh Sdn Bhd", {}, Modifier.fillMaxWidth(), label = "Berisi")
            WawasanField("abc", {}, Modifier.fillMaxWidth(), label = "Salah", problem = "Nombor telefon tidak lengkap")
            LinkRow("Baris pautan") {}
        }
    }
    WawasanSearch("", {}, "Cari")
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        listOf(true to true, false to true, true to false, false to false).forEach { (isOn, isEnabled) ->
            WawasanSwitch(isOn, {}, Modifier.semantics { contentDescription = "Suis" }, isEnabled)
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) { StatusTone.entries.forEach { StatusWord(it.name.lowercase(), it) } }
    StepsBar(5, 2)
    ErrorNotice("Tiada internet. Semak sambungan.", onRetry = {})
}

/** Ready, switched off, busy and done. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Actions(name: String, button: @Composable (ActionStep, Boolean, @Composable () -> Unit) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    button(ActionStep.READY, true) { Text(name) }
    button(ActionStep.READY, false) { Text("Mati") }
    ActionStep.entries.drop(1).forEach { step -> button(step, false) { ActionLabel(step, name, "Siap") } }
}
